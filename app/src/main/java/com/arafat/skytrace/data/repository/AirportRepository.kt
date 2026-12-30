package com.arafat.skytrace.data.repository

import android.content.Context
import com.arafat.skytrace.data.local.AirportDao
import com.arafat.skytrace.data.local.AirportEntity
import com.arafat.skytrace.data.local.RunwayEntity
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.data.model.AirportWithRunways
import com.arafat.skytrace.data.model.BoundingBox
import com.arafat.skytrace.data.model.GeoSearchResult
import com.arafat.skytrace.data.remote.NetworkModule
import com.arafat.skytrace.data.remote.NominatimApiService
import com.arafat.skytrace.data.remote.WikipediaApiService
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader

class AirportRepository(
    private val context: Context,
    private val airportDao: AirportDao,
    private val wikipediaApi: WikipediaApiService,
    private val nominatimApi: NominatimApiService
) {
    private val gson = Gson()

    val featuredIataCodes = listOf("DXB", "LHR", "DEL", "SXR", "SIN", "HND", "JFK", "CDG", "IST", "SYD")

    private data class SeedRunway(
        val leIdent: String,
        val heIdent: String,
        val lengthFt: Int?,
        val widthFt: Int?,
        val surface: String,
        val lighted: Boolean,
        val closed: Boolean,
        val leHeadingDeg: Double?,
        val heHeadingDeg: Double?
    )

    private data class SeedAirport(
        val icao: String,
        val iata: String,
        val name: String,
        val type: String,
        val city: String,
        val countryCode: String,
        val countryName: String,
        val continent: String,
        val latitude: Double,
        val longitude: Double,
        val elevationFt: Int?,
        val scheduledService: Boolean,
        val wikiTitle: String,
        val homeLink: String,
        val runways: List<SeedRunway>
    )

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (airportDao.count() > 0) return@withContext
        val json = context.assets.open("seed_airports.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val listType = object : TypeToken<List<SeedAirport>>() {}.type
        val seeds: List<SeedAirport> = gson.fromJson(json, listType) ?: return@withContext

        val airportEntities = ArrayList<AirportEntity>(seeds.size)
        val runwayEntities = ArrayList<RunwayEntity>(seeds.size * 2)
        for (a in seeds) {
            airportEntities.add(
                AirportEntity(
                    icao = a.icao,
                    iata = a.iata,
                    name = a.name,
                    type = a.type,
                    city = a.city,
                    countryCode = a.countryCode,
                    countryName = a.countryName,
                    continent = a.continent,
                    latitude = a.latitude,
                    longitude = a.longitude,
                    elevationFt = a.elevationFt,
                    scheduledService = a.scheduledService,
                    wikiTitle = a.wikiTitle,
                    homeLink = a.homeLink
                )
            )
            for (r in a.runways) {
                runwayEntities.add(
                    RunwayEntity(
                        airportIcao = a.icao,
                        leIdent = r.leIdent,
                        heIdent = r.heIdent,
                        lengthFt = r.lengthFt,
                        widthFt = r.widthFt,
                        surface = r.surface,
                        lighted = r.lighted,
                        closed = r.closed,
                        leHeadingDeg = r.leHeadingDeg,
                        heHeadingDeg = r.heHeadingDeg
                    )
                )
            }
        }
        airportDao.replaceAirportsAndRunways(airportEntities, runwayEntities)
    }

    fun observeAll(): Flow<List<Airport>> =
        airportDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getFeaturedAirports(): List<Airport> = withContext(Dispatchers.IO) {
        val found = airportDao.getByIataList(featuredIataCodes).map { it.toDomain() }
        featuredIataCodes.mapNotNull { code -> found.firstOrNull { it.iata == code } }
    }

    suspend fun searchAirports(query: String, continent: String? = null): List<Airport> =
        withContext(Dispatchers.IO) {
            airportDao.search(query.trim(), continent?.takeIf { it.isNotBlank() && it != "ALL" })
                .map { it.toDomain() }
        }

    suspend fun getRunwayCounts(): Map<String, Int> = withContext(Dispatchers.IO) {
        airportDao.getRunwayCounts().associate { it.airportIcao to it.runwayCount }
    }

    suspend fun getAirportDetail(icao: String): AirportWithRunways? = withContext(Dispatchers.IO) {
        val entity = airportDao.getByIcao(icao) ?: return@withContext null
        val runways = airportDao.getRunwaysForAirport(icao).map { it.toDomain() }
        AirportWithRunways(airport = entity.toDomain(), runways = runways)
    }

    suspend fun getAirportsInBounds(bounds: BoundingBox): List<Airport> = withContext(Dispatchers.IO) {
        airportDao.getInBounds(bounds.minLat, bounds.minLon, bounds.maxLat, bounds.maxLon)
            .map { it.toDomain() }
    }

    suspend fun fetchAndCacheAirportPhoto(airport: Airport): Pair<String?, String?> =
        withContext(Dispatchers.IO) {
            if (!airport.cachedImageUrl.isNullOrBlank()) {
                return@withContext airport.cachedImageUrl to airport.cachedSummary
            }
            val title = airport.wikiTitle.takeIf { it.isNotBlank() } ?: return@withContext null to null
            try {
                val res = wikipediaApi.getPageSummary(title)
                if (res.isSuccessful) {
                    val body = res.body()
                    val imageUrl = body?.originalImage?.source ?: body?.thumbnail?.source
                    val summary = body?.extract
                    airportDao.updateWikiCache(airport.icao, imageUrl, summary)
                    imageUrl to summary
                } else {
                    null to null
                }
            } catch (_: Exception) {
                null to null
            }
        }

    suspend fun searchLocations(query: String): List<GeoSearchResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val results = mutableListOf<GeoSearchResult>()

        // Instant local matches from OurAirports DB
        val localAirports = airportDao.search(q, null).take(4)
        for (a in localAirports) {
            results.add(
                GeoSearchResult(
                    title = "${a.iata} · ${a.name}",
                    subtitle = listOf(a.city, a.countryName).filter { it.isNotBlank() }.joinToString(", "),
                    latitude = a.latitude,
                    longitude = a.longitude,
                    zoomLevel = 9.5,
                    isAirport = true,
                    airportIcao = a.icao
                )
            )
        }

        // Remote OpenStreetMap Nominatim places
        try {
            val res = nominatimApi.searchPlaces(q, limit = 5)
            if (res.isSuccessful) {
                res.body().orEmpty().forEach { place ->
                    val lat = place.lat?.toDoubleOrNull() ?: return@forEach
                    val lon = place.lon?.toDoubleOrNull() ?: return@forEach
                    val name = place.displayName ?: return@forEach
                    val parts = name.split(",").map { it.trim() }
                    results.add(
                        GeoSearchResult(
                            title = parts.firstOrNull() ?: name,
                            subtitle = parts.drop(1).take(3).joinToString(", "),
                            latitude = lat,
                            longitude = lon,
                            zoomLevel = 7.5,
                            isAirport = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Keep local airport results gracefully if offline
        }
        results.distinctBy { "${"%.2f".format(it.latitude)},${"%.2f".format(it.longitude)}" }.take(8)
    }

    /**
     * Downloads fresh public-domain data directly from OurAirports GitHub mirror
     * and updates large airports + runways in Room while preserving cached wiki images.
     */
    suspend fun syncFromOurAirports(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val client = NetworkModule.okHttpClient

            // 1. Countries map
            val countries = mutableMapOf<String, String>()
            val cReq = Request.Builder().url("https://davidmegginson.github.io/ourairports-data/countries.csv").build()
            client.newCall(cReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Countries HTTP ${resp.code}"))
                BufferedReader(InputStreamReader(resp.body!!.byteStream())).useLines { lines ->
                    lines.drop(1).forEach { line ->
                        val cols = parseCsvLine(line)
                        if (cols.size >= 3) countries[cols[1]] = cols[2]
                    }
                }
            }

            // Preserve already cached Wikipedia images
            val existingCache = airportDao.search("", null).associateBy { it.icao }

            // 2. Airports CSV (large_airport + existing featured/notable hubs)
            val aReq = Request.Builder().url("https://davidmegginson.github.io/ourairports-data/airports.csv").build()
            val newAirports = mutableListOf<AirportEntity>()
            val keepIds = mutableSetOf<String>()
            client.newCall(aReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Airports HTTP ${resp.code}"))
                BufferedReader(InputStreamReader(resp.body!!.byteStream())).useLines { lines ->
                    lines.drop(1).forEach { line ->
                        val cols = parseCsvLine(line)
                        if (cols.size < 18) return@forEach
                        val ident = cols[1].trim().uppercase()
                        val type = cols[2].trim()
                        val iata = cols[13].trim().uppercase()
                        if (iata.length != 3) return@forEach
                        if (type != "large_airport" && !existingCache.containsKey(ident)) return@forEach
                        val lat = cols[4].toDoubleOrNull() ?: return@forEach
                        val lon = cols[5].toDoubleOrNull() ?: return@forEach
                        val cc = cols[8].trim().uppercase()
                        val wiki = cols[17].trim()
                        val wikiTitle = if (wiki.contains("wikipedia.org/wiki/")) {
                            wiki.substringAfter("wikipedia.org/wiki/").substringBefore("#")
                        } else ""
                        val prev = existingCache[ident]
                        newAirports.add(
                            AirportEntity(
                                icao = ident,
                                iata = iata,
                                name = cols[3].trim(),
                                type = type,
                                city = cols[10].trim(),
                                countryCode = cc,
                                countryName = countries[cc] ?: cc,
                                continent = cols[7].trim(),
                                latitude = lat,
                                longitude = lon,
                                elevationFt = cols[6].toDoubleOrNull()?.toInt(),
                                scheduledService = cols[11].trim() == "yes",
                                wikiTitle = wikiTitle,
                                homeLink = cols[16].trim(),
                                cachedImageUrl = prev?.cachedImageUrl,
                                cachedSummary = prev?.cachedSummary
                            )
                        )
                        keepIds.add(ident)
                    }
                }
            }

            // 3. Runways CSV
            val rReq = Request.Builder().url("https://davidmegginson.github.io/ourairports-data/runways.csv").build()
            val newRunways = mutableListOf<RunwayEntity>()
            client.newCall(rReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    BufferedReader(InputStreamReader(resp.body!!.byteStream())).useLines { lines ->
                        lines.drop(1).forEach { line ->
                            val cols = parseCsvLine(line)
                            if (cols.size < 19) return@forEach
                            val airportIdent = cols[2].trim().uppercase()
                            if (airportIdent !in keepIds) return@forEach
                            val le = cols[8].trim()
                            val he = cols[14].trim()
                            if (le.isEmpty() && he.isEmpty()) return@forEach
                            newRunways.add(
                                RunwayEntity(
                                    airportIcao = airportIdent,
                                    leIdent = le,
                                    heIdent = he,
                                    lengthFt = cols[3].toDoubleOrNull()?.toInt(),
                                    widthFt = cols[4].toDoubleOrNull()?.toInt(),
                                    surface = cols[5].trim(),
                                    lighted = cols[6].trim() == "1",
                                    closed = cols[7].trim() == "1",
                                    leHeadingDeg = cols[12].toDoubleOrNull(),
                                    heHeadingDeg = cols[18].toDoubleOrNull()
                                )
                            )
                        }
                    }
                }
            }

            if (newAirports.isNotEmpty()) {
                airportDao.replaceAirportsAndRunways(newAirports, newRunways)
            }
            Result.success(newAirports.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out.add(sb.toString())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }
}
