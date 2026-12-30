package com.arafat.skytrace.data.repository

import com.arafat.skytrace.data.local.AircraftMetadataDao
import com.arafat.skytrace.data.local.AircraftMetadataEntity
import com.arafat.skytrace.data.model.AircraftClassifier
import com.arafat.skytrace.data.model.AircraftMetadata
import com.arafat.skytrace.data.model.AircraftRouteInfo
import com.arafat.skytrace.data.remote.AdsbDbApiService
import com.arafat.skytrace.data.remote.HexDbApiService
import com.arafat.skytrace.data.remote.PlanespottersApiService
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class AircraftMetadataRepository(
    private val metadataDao: AircraftMetadataDao,
    private val adsbDbApi: AdsbDbApiService,
    private val hexDbApi: HexDbApiService,
    private val planespottersApi: PlanespottersApiService
) {
    private val inFlightHex = ConcurrentHashMap.newKeySet<String>()
    private val attemptedMisses = ConcurrentHashMap<String, Long>()
    private val routeCache = ConcurrentHashMap<String, AircraftRouteInfo>()
    private val batchSemaphore = Semaphore(3)

    val allMetadata: Flow<Map<String, AircraftMetadata>> = metadataDao.observeAll().map { list ->
        list.associate { it.icao24.lowercase() to it.toDomain() }
    }

    suspend fun getCached(icao24: String): AircraftMetadata? = withContext(Dispatchers.IO) {
        metadataDao.getByIcao24(icao24.lowercase())?.toDomain()
    }

    /**
     * Fetches genuine airframe details (manufacturer, model like Airbus A320 / Boeing 777F,
     * registration, operator/airline, category) and real aircraft photo from public aviation APIs.
     * Results are persisted locally in Room to avoid repeat requests.
     */
    suspend fun fetchMetadata(
        icao24: String,
        openSkyCategory: Int? = null,
        includePhoto: Boolean = true,
        forceRefresh: Boolean = false
    ): AircraftMetadata? = withContext(Dispatchers.IO) {
        val hex = icao24.trim().lowercase()
        if (hex.length != 6) return@withContext null

        val cached = metadataDao.getByIcao24(hex)?.toDomain()
        val now = System.currentTimeMillis()
        val isFresh = cached != null && (now - cached.fetchedAtMs) < 7L * 24 * 60 * 60 * 1000L
        if (!forceRefresh && isFresh) {
            if (includePhoto && cached!!.photoUrl.isNullOrBlank() && cached.isKnownAirframe) {
                val photo = fetchPhoto(hex)
                if (photo != null) {
                    val updated = cached.copy(
                        photoUrl = photo.first,
                        photoThumbUrl = photo.second,
                        photoCredit = photo.third,
                        photoPageUrl = photo.fourth
                    )
                    metadataDao.upsert(AircraftMetadataEntity.fromDomain(updated))
                    return@withContext updated
                }
            }
            return@withContext cached
        }

        val lastMiss = attemptedMisses[hex]
        if (!forceRefresh && lastMiss != null && (now - lastMiss) < 15 * 60 * 1000L) {
            return@withContext cached
        }

        if (!inFlightHex.add(hex)) {
            return@withContext cached
        }

        try {
            batchSemaphore.withPermit {
                var registration: String? = cached?.registration
                var manufacturer: String? = cached?.manufacturer
                var model: String? = cached?.model
                var icaoType: String? = cached?.icaoTypeCode
                var operatorName: String? = cached?.operatorName
                var operatorCode: String? = cached?.operatorCode
                var photoUrl: String? = cached?.photoUrl
                var photoThumb: String? = cached?.photoThumbUrl
                var photoCredit: String? = cached?.photoCredit
                var photoPage: String? = cached?.photoPageUrl
                var source: String? = cached?.source

                // 1. Primary: ADSBdb
                runCatching {
                    val res = adsbDbApi.getAircraft(hex)
                    if (res.isSuccessful) {
                        val obj = res.body()?.response?.takeIf { it.isJsonObject }?.asJsonObject
                        val ac = obj?.get("aircraft")?.takeIf { it.isJsonObject }?.asJsonObject
                        if (ac != null) {
                            registration = ac.str("registration") ?: registration
                            manufacturer = ac.str("manufacturer") ?: manufacturer
                            model = ac.str("type") ?: model
                            icaoType = ac.str("icao_type") ?: icaoType
                            operatorName = ac.str("registered_owner") ?: operatorName
                            operatorCode = ac.str("registered_owner_operator_flag_code") ?: operatorCode
                            photoUrl = ac.str("url_photo") ?: photoUrl
                            photoThumb = ac.str("url_photo_thumbnail") ?: photoThumb
                            source = "ADSBdb"
                        }
                    }
                }

                // 2. Fallback: HexDB
                if (model.isNullOrBlank() && icaoType.isNullOrBlank()) {
                    runCatching {
                        val res = hexDbApi.getAircraft(hex)
                        if (res.isSuccessful) {
                            val b = res.body()
                            if (b != null) {
                                registration = b.registration?.takeIf { it.isNotBlank() } ?: registration
                                manufacturer = b.manufacturer?.takeIf { it.isNotBlank() } ?: manufacturer
                                model = b.type?.takeIf { it.isNotBlank() } ?: model
                                icaoType = b.icaoTypeCode?.takeIf { it.isNotBlank() } ?: icaoType
                                operatorName = b.registeredOwners?.takeIf { it.isNotBlank() } ?: operatorName
                                operatorCode = b.operatorFlagCode?.takeIf { it.isNotBlank() } ?: operatorCode
                                source = "HexDB"
                            }
                        }
                    }
                }

                // 3. Real aircraft photograph from Planespotters.net
                if (includePhoto && photoUrl.isNullOrBlank()) {
                    val photo = fetchPhoto(hex)
                    if (photo != null) {
                        photoUrl = photo.first
                        photoThumb = photo.second
                        photoCredit = photo.third
                        photoPage = photo.fourth
                    }
                }

                val category = AircraftClassifier.classify(
                    icaoTypeCode = icaoType,
                    model = model,
                    operatorName = operatorName,
                    openSkyCategory = openSkyCategory
                )

                val result = AircraftMetadata(
                    icao24 = hex,
                    registration = registration,
                    manufacturer = manufacturer,
                    model = model,
                    icaoTypeCode = icaoType,
                    operatorName = operatorName,
                    operatorCode = operatorCode,
                    category = category,
                    photoUrl = photoUrl,
                    photoThumbUrl = photoThumb,
                    photoCredit = photoCredit,
                    photoPageUrl = photoPage,
                    fetchedAtMs = now,
                    source = source
                )

                if (result.isKnownAirframe || !result.photoUrl.isNullOrBlank()) {
                    metadataDao.upsert(AircraftMetadataEntity.fromDomain(result))
                } else {
                    attemptedMisses[hex] = now
                }
                result
            }
        } finally {
            inFlightHex.remove(hex)
        }
    }

    suspend fun fetchRoute(callsign: String?): AircraftRouteInfo? = withContext(Dispatchers.IO) {
        val clean = callsign?.trim()?.uppercase()?.takeIf { it.length >= 3 } ?: return@withContext null
        routeCache[clean]?.let { return@withContext it }

        try {
            val res = adsbDbApi.getCallsignRoute(clean)
            if (!res.isSuccessful) return@withContext null
            val obj = res.body()?.response?.takeIf { it.isJsonObject }?.asJsonObject ?: return@withContext null
            val fr = obj.get("flightroute")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@withContext null
            val airline = fr.get("airline")?.takeIf { it.isJsonObject }?.asJsonObject
            val origin = fr.get("origin")?.takeIf { it.isJsonObject }?.asJsonObject
            val dest = fr.get("destination")?.takeIf { it.isJsonObject }?.asJsonObject

            val route = AircraftRouteInfo(
                callsign = clean,
                callsignIata = fr.str("callsign_iata"),
                airlineName = airline?.str("name"),
                airlineIcao = airline?.str("icao"),
                airlineIata = airline?.str("iata"),
                originIata = origin?.str("iata_code"),
                originIcao = origin?.str("icao_code"),
                originName = origin?.str("name"),
                originCity = origin?.str("municipality"),
                originCountry = origin?.str("country_name"),
                originLat = origin?.double("latitude"),
                originLon = origin?.double("longitude"),
                destinationIata = dest?.str("iata_code"),
                destinationIcao = dest?.str("icao_code"),
                destinationName = dest?.str("name"),
                destinationCity = dest?.str("municipality"),
                destinationCountry = dest?.str("country_name"),
                destinationLat = dest?.double("latitude"),
                destinationLon = dest?.double("longitude")
            )
            if (route.hasEndpoints) {
                routeCache[clean] = route
            }
            route
        } catch (_: Exception) {
            null
        }
    }

    private data class Quad(val first: String?, val second: String?, val third: String?, val fourth: String?)

    private suspend fun fetchPhoto(hex: String): Quad? {
        return try {
            val res = planespottersApi.getPhotosByHex(hex)
            if (!res.isSuccessful) return null
            val first = res.body()?.photos?.firstOrNull() ?: return null
            val large = first.thumbnailLarge?.src
            val small = first.thumbnail?.src
            if (large.isNullOrBlank() && small.isNullOrBlank()) return null
            Quad(large ?: small, small ?: large, first.photographer, first.link)
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.str(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return el.asString.trim().takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.double(key: String): Double? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asDouble }.getOrNull()?.takeIf { it.isFinite() }
    }
}
