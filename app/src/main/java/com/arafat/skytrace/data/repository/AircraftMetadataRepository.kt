package com.arafat.skytrace.data.repository

import com.arafat.skytrace.data.local.AircraftMetadataDao
import com.arafat.skytrace.data.local.AircraftMetadataEntity
import com.arafat.skytrace.data.model.AircraftClassifier
import com.arafat.skytrace.data.model.AircraftMetadata
import com.arafat.skytrace.data.model.AircraftRouteInfo
import com.arafat.skytrace.data.remote.AdsbDbApiService
import com.arafat.skytrace.data.remote.HexDbApiService
import com.arafat.skytrace.data.remote.PlanespottersApiService
import com.arafat.skytrace.data.remote.WikipediaApiService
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
    private val planespottersApi: PlanespottersApiService,
    private val wikipediaApi: WikipediaApiService
) {
    private val inFlightHex = ConcurrentHashMap.newKeySet<String>()
    private val attemptedMisses = ConcurrentHashMap<String, Long>()
    private val photoMisses = ConcurrentHashMap<String, Long>()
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
     * registration, operator/airline, category) and real aircraft photo:
     *  1. Planespotters.net by ICAO24 hex (exact airframe photo)
     *  2. Planespotters.net by registration (exact airframe photo)
     *  3. Wikipedia REST API by aircraft model (clearly labeled representative photo)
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
            val needsPhoto = includePhoto && cached!!.photoUrl.isNullOrBlank() &&
                ((photoMisses[hex] ?: 0L) < now - 10 * 60 * 1000L)
            if (!needsPhoto) {
                return@withContext cached
            }
            val photo = fetchBestPhoto(
                hex = hex,
                registration = cached.registration,
                icaoTypeCode = cached.icaoTypeCode,
                model = cached.displayModel
            )
            if (photo != null) {
                val updated = cached.copy(
                    photoUrl = photo.first,
                    photoThumbUrl = photo.second,
                    photoCredit = photo.third,
                    photoPageUrl = photo.fourth
                )
                metadataDao.upsert(AircraftMetadataEntity.fromDomain(updated))
                return@withContext updated
            } else {
                photoMisses[hex] = now
                return@withContext cached
            }
        }

        val lastMiss = attemptedMisses[hex]
        if (!forceRefresh && lastMiss != null && (now - lastMiss) < 10 * 60 * 1000L && !includePhoto) {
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

                val displayModel = when {
                    !manufacturer.isNullOrBlank() && !model.isNullOrBlank() ->
                        if (model!!.startsWith(manufacturer!!, true)) model else "$manufacturer $model"
                    !model.isNullOrBlank() -> model
                    !icaoType.isNullOrBlank() -> icaoType
                    else -> null
                }

                // 3. Best available photo (exact hex -> exact reg -> representative Wikipedia model photo)
                if (includePhoto && photoUrl.isNullOrBlank()) {
                    val photo = fetchBestPhoto(
                        hex = hex,
                        registration = registration,
                        icaoTypeCode = icaoType,
                        model = displayModel
                    )
                    if (photo != null) {
                        photoUrl = photo.first
                        photoThumb = photo.second
                        photoCredit = photo.third
                        photoPage = photo.fourth
                    } else {
                        photoMisses[hex] = now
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

    private data class PhotoResult(
        val first: String?,
        val second: String?,
        val third: String?,
        val fourth: String?
    )

    private suspend fun fetchBestPhoto(
        hex: String,
        registration: String?,
        icaoTypeCode: String?,
        model: String?
    ): PhotoResult? {
        // 1. Exact airframe photo by ICAO24 hex
        fetchPlanespottersHex(hex)?.let { return it }

        // 2. Exact airframe photo by registration
        if (!registration.isNullOrBlank()) {
            fetchPlanespottersReg(registration)?.let { return it }
        }

        // 3. Representative aircraft model photo from Wikipedia (clearly labeled!)
        val wikiTitle = wikiTitleForModel(icaoTypeCode, model)
        if (!wikiTitle.isNullOrBlank()) {
            fetchWikiModelPhoto(wikiTitle, model ?: icaoTypeCode ?: wikiTitle)?.let { return it }
        }
        return null
    }

    private suspend fun fetchPlanespottersHex(hex: String): PhotoResult? {
        return try {
            val res = planespottersApi.getPhotosByHex(hex)
            if (!res.isSuccessful) return null
            val first = res.body()?.photos?.firstOrNull() ?: return null
            val large = first.thumbnailLarge?.src
            val small = first.thumbnail?.src
            if (large.isNullOrBlank() && small.isNullOrBlank()) return null
            PhotoResult(large ?: small, small ?: large, first.photographer, first.link)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchPlanespottersReg(reg: String): PhotoResult? {
        return try {
            val res = planespottersApi.getPhotosByReg(reg.trim().uppercase())
            if (!res.isSuccessful) return null
            val first = res.body()?.photos?.firstOrNull() ?: return null
            val large = first.thumbnailLarge?.src
            val small = first.thumbnail?.src
            if (large.isNullOrBlank() && small.isNullOrBlank()) return null
            PhotoResult(large ?: small, small ?: large, first.photographer, first.link)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchWikiModelPhoto(title: String, label: String): PhotoResult? {
        return try {
            val res = wikipediaApi.getPageSummary(title)
            if (!res.isSuccessful) return null
            val body = res.body() ?: return null
            val img = body.originalImage?.source ?: body.thumbnail?.source ?: return null
            val thumb = body.thumbnail?.source ?: img
            PhotoResult(
                img,
                thumb,
                "Representative $label · Wikipedia",
                "https://en.wikipedia.org/wiki/$title"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun wikiTitleForModel(icaoTypeCode: String?, model: String?): String? {
        val code = icaoTypeCode?.trim()?.uppercase().orEmpty()
        val m = model?.trim()?.uppercase().orEmpty()
        return when {
            code in setOf("A20N", "A21N", "A19N") || m.contains("A320NEO") || m.contains("A321NEO") -> "Airbus_A320neo_family"
            code in setOf("A318", "A319", "A320", "A321") || m.contains("A320") || m.contains("A321") -> "Airbus_A320_family"
            code in setOf("A332", "A333", "A338", "A339") || m.contains("A330") -> "Airbus_A330"
            code in setOf("A342", "A343", "A345", "A346") || m.contains("A340") -> "Airbus_A340"
            code in setOf("A359", "A35K") || m.contains("A350") -> "Airbus_A350"
            code == "A388" || m.contains("A380") -> "Airbus_A380"
            code in setOf("BCS1", "BCS3") || m.contains("A220") -> "Airbus_A220"
            code in setOf("B37M", "B38M", "B39M", "B3XM") || m.contains("737 MAX") -> "Boeing_737_MAX"
            code.startsWith("B73") || m.contains("737") -> "Boeing_737"
            code.startsWith("B74") || m.contains("747") -> "Boeing_747"
            code.startsWith("B75") || m.contains("757") -> "Boeing_757"
            code.startsWith("B76") || m.contains("767") -> "Boeing_767"
            code.startsWith("B77") || m.contains("777") -> "Boeing_777"
            code.startsWith("B78") || m.contains("787") -> "Boeing_787_Dreamliner"
            code.startsWith("AT7") || m.contains("ATR 72") -> "ATR_72"
            code.startsWith("AT4") || m.contains("ATR 42") -> "ATR_42"
            code == "DH8D" || m.contains("Q400") || m.contains("DASH 8") -> "De_Havilland_Canada_Dash_8"
            code in setOf("E170", "E175", "E190", "E195", "E290", "E295", "E75L") -> "Embraer_E-Jet_family"
            code.startsWith("CRJ") -> "Bombardier_CRJ"
            code in setOf("GLF5", "GLF6", "G650") -> "Gulfstream_G650"
            code in setOf("GLEX", "GL5T", "GL7T") -> "Bombardier_Global_Express"
            code == "C172" || m.contains("172") -> "Cessna_172"
            code == "PC12" -> "Pilatus_PC-12"
            code == "C208" -> "Cessna_208_Caravan"
            code in setOf("H145", "EC45") -> "Eurocopter_EC145"
            code == "A139" || code == "AW139" -> "AgustaWestland_AW139"
            code == "R44" -> "Robinson_R44"
            else -> null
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
