package com.arafat.skytrace.data.repository

import com.arafat.skytrace.data.local.AircraftDao
import com.arafat.skytrace.data.local.CachedAircraftEntity
import com.arafat.skytrace.data.local.PreferencesManager
import com.arafat.skytrace.data.model.AircraftSnapshot
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.arafat.skytrace.data.model.AviationStats
import com.arafat.skytrace.data.model.BoundingBox
import com.arafat.skytrace.data.model.DataStatus
import com.arafat.skytrace.data.remote.OpenSkyApiService
import com.arafat.skytrace.data.remote.OpenSkyStateParser
import com.arafat.skytrace.data.remote.OpenSkyTokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException

class AircraftRepository(
    private val api: OpenSkyApiService,
    private val tokenManager: OpenSkyTokenManager,
    private val aircraftDao: AircraftDao,
    private val preferencesManager: PreferencesManager
) {
    private val _snapshot = MutableStateFlow(
        AircraftSnapshot(
            aircraft = emptyList(),
            status = DataStatus.OFFLINE,
            serverTimeSec = null,
            fetchedAtMs = 0L,
            scopeDescription = "Not loaded yet",
            isGlobalScope = false,
            rateLimitRemaining = null,
            retryAfterSeconds = null
        )
    )
    val snapshot: StateFlow<AircraftSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var retryAfterUntilMs: Long = 0L

    suspend fun loadCachedSnapshot() = withContext(Dispatchers.IO) {
        val cached = aircraftDao.getAll().map { it.toDomain() }
        val prefs = preferencesManager.current()
        if (cached.isNotEmpty()) {
            val fetchedAt = prefs.lastSnapshotTimeMs ?: 0L
            val ageMs = System.currentTimeMillis() - fetchedAt
            _snapshot.value = AircraftSnapshot(
                aircraft = cached,
                status = if (fetchedAt > 0 && ageMs <= 120_000L) DataStatus.LIVE else DataStatus.DELAYED,
                serverTimeSec = if (fetchedAt > 0) fetchedAt / 1000L else null,
                fetchedAtMs = fetchedAt,
                scopeDescription = prefs.lastSnapshotScope,
                isGlobalScope = prefs.lastSnapshotIsGlobal,
                rateLimitRemaining = prefs.lastRateLimitRemaining,
                retryAfterSeconds = null
            )
        }
    }

    suspend fun fetchStates(
        boundingBox: BoundingBox? = null,
        scopeLabel: String? = null,
        forceBypassCooldown: Boolean = false
    ): Result<AircraftSnapshot> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceBypassCooldown && now < retryAfterUntilMs) {
            val waitSec = ((retryAfterUntilMs - now) / 1000L).toInt().coerceAtLeast(1)
            val current = _snapshot.value
            val delayed = current.copy(
                status = if (current.aircraft.isNotEmpty()) DataStatus.DELAYED else DataStatus.OFFLINE,
                retryAfterSeconds = waitSec,
                errorMessage = "OpenSky rate limit active. Retry in ${waitSec}s."
            )
            _snapshot.value = delayed
            return@withContext Result.failure(IllegalStateException(delayed.errorMessage))
        }

        val isGlobal = boundingBox == null
        val effectiveScope = scopeLabel ?: if (isGlobal) "Global snapshot" else "Region ${boundingBox!!.toLabel()}"

        try {
            var authHeader = tokenManager.getAuthorizationHeader()
            var response = api.getAllStates(
                authHeader = authHeader,
                laMin = boundingBox?.minLat,
                loMin = boundingBox?.minLon,
                laMax = boundingBox?.maxLat,
                loMax = boundingBox?.maxLon,
                extended = 1
            )

            // Retry once if Bearer token expired
            if (response.code() == 401 && authHeader != null) {
                tokenManager.invalidate()
                authHeader = tokenManager.getAuthorizationHeader(forceRefresh = true)
                if (authHeader != null) {
                    response = api.getAllStates(
                        authHeader = authHeader,
                        laMin = boundingBox?.minLat,
                        loMin = boundingBox?.minLon,
                        laMax = boundingBox?.maxLat,
                        loMax = boundingBox?.maxLon,
                        extended = 1
                    )
                }
            }

            val remaining = response.headers()["X-Rate-Limit-Remaining"]?.toIntOrNull()
            val retryAfter = response.headers()["X-Rate-Limit-Retry-After-Seconds"]?.toIntOrNull()
            if (remaining != null) {
                preferencesManager.updateRateLimit(remaining)
            }

            if (response.code() == 429) {
                val wait = (retryAfter ?: 60).coerceIn(5, 3600)
                retryAfterUntilMs = System.currentTimeMillis() + wait * 1000L
                val cur = _snapshot.value
                val next = cur.copy(
                    status = if (cur.aircraft.isNotEmpty()) DataStatus.DELAYED else DataStatus.OFFLINE,
                    rateLimitRemaining = remaining ?: 0,
                    retryAfterSeconds = wait,
                    errorMessage = "OpenSky rate limit reached (HTTP 429). Retry in ${wait}s."
                )
                _snapshot.value = next
                return@withContext Result.failure(IllegalStateException(next.errorMessage))
            }

            if (!response.isSuccessful) {
                val msg = "OpenSky API returned HTTP ${response.code()}"
                val cur = _snapshot.value
                val next = cur.copy(
                    status = if (cur.aircraft.isNotEmpty()) DataStatus.DELAYED else DataStatus.OFFLINE,
                    rateLimitRemaining = remaining ?: cur.rateLimitRemaining,
                    errorMessage = msg
                )
                _snapshot.value = next
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val body = response.body() ?: return@withContext Result.failure(
                IllegalStateException("Empty response from OpenSky")
            )
            val parsed = OpenSkyStateParser.parseStates(body)
            val fetchedAt = System.currentTimeMillis()

            // Persist genuine snapshot into Room
            val entities = parsed.map { CachedAircraftEntity.fromDomain(it, fetchedAt) }
            if (isGlobal || entities.size > 0) {
                if (isGlobal) {
                    aircraftDao.replaceSnapshot(entities)
                } else {
                    // For regional bbox refreshes, replace snapshot so stats strictly reflect the active scope
                    aircraftDao.replaceSnapshot(entities)
                }
            }
            preferencesManager.updateSnapshotMetadata(
                scope = effectiveScope,
                fetchedAtMs = fetchedAt,
                isGlobal = isGlobal,
                rateLimitRemaining = remaining
            )

            val snap = AircraftSnapshot(
                aircraft = parsed,
                status = DataStatus.LIVE,
                serverTimeSec = body.time,
                fetchedAtMs = fetchedAt,
                scopeDescription = effectiveScope,
                isGlobalScope = isGlobal,
                rateLimitRemaining = remaining ?: preferencesManager.current().lastRateLimitRemaining,
                retryAfterSeconds = null,
                errorMessage = null
            )
            _snapshot.value = snap
            Result.success(snap)
        } catch (e: IOException) {
            val cur = _snapshot.value
            val msg = "Unable to reach OpenSky Network. Showing cached data."
            val fallback = cur.copy(
                status = DataStatus.OFFLINE,
                errorMessage = if (cur.aircraft.isNotEmpty()) msg else "Offline — connect to the internet to load live aircraft."
            )
            _snapshot.value = fallback
            Result.failure(e)
        } catch (e: Exception) {
            val cur = _snapshot.value
            val fallback = cur.copy(
                status = if (cur.aircraft.isNotEmpty()) DataStatus.DELAYED else DataStatus.OFFLINE,
                errorMessage = e.message ?: "Unexpected error fetching live aircraft."
            )
            _snapshot.value = fallback
            Result.failure(e)
        }
    }

    suspend fun fetchSingleAircraft(icao24: String): Result<AircraftState?> = withContext(Dispatchers.IO) {
        val clean = icao24.trim().lowercase()
        try {
            val authHeader = tokenManager.getAuthorizationHeader()
            val response = api.getAllStates(
                authHeader = authHeader,
                icao24 = listOf(clean),
                extended = 1
            )
            response.headers()["X-Rate-Limit-Remaining"]?.toIntOrNull()?.let {
                preferencesManager.updateRateLimit(it)
            }
            if (!response.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("HTTP ${response.code()}"))
            }
            val body = response.body() ?: return@withContext Result.success(null)
            val state = OpenSkyStateParser.parseStates(body).firstOrNull()
            if (state != null) {
                aircraftDao.upsertAll(listOf(CachedAircraftEntity.fromDomain(state, System.currentTimeMillis())))
            }
            Result.success(state)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchMultipleAircraft(icao24List: List<String>): Result<List<AircraftState>> =
        withContext(Dispatchers.IO) {
            if (icao24List.isEmpty()) return@withContext Result.success(emptyList())
            try {
                val authHeader = tokenManager.getAuthorizationHeader()
                val response = api.getAllStates(
                    authHeader = authHeader,
                    icao24 = icao24List.map { it.trim().lowercase() }.distinct().take(20),
                    extended = 1
                )
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code()}"))
                }
                val parsed = response.body()?.let { OpenSkyStateParser.parseStates(it) }.orEmpty()
                Result.success(parsed)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchTrack(icao24: String): Result<List<AircraftTrackPoint>> = withContext(Dispatchers.IO) {
        try {
            val authHeader = tokenManager.getAuthorizationHeader()
            val response = api.getTrack(
                authHeader = authHeader,
                icao24 = icao24.trim().lowercase(),
                time = 0L
            )
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException(
                        if (response.code() == 404) "No live track available for this aircraft."
                        else "Track unavailable (HTTP ${response.code()})."
                    )
                )
            }
            val pts = response.body()?.let { OpenSkyStateParser.parseTrack(it) }.orEmpty()
            Result.success(pts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCachedByIcao24(icao24: String): AircraftState? = withContext(Dispatchers.IO) {
        _snapshot.value.aircraft.firstOrNull { it.icao24.equals(icao24, ignoreCase = true) }
            ?: aircraftDao.getByIcao24(icao24)?.toDomain()
    }

    suspend fun searchLocal(query: String): List<AircraftState> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        aircraftDao.search(q).map { it.toDomain() }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        aircraftDao.clearAll()
        preferencesManager.clearSnapshotMetadata()
        _snapshot.value = AircraftSnapshot(
            aircraft = emptyList(),
            status = DataStatus.OFFLINE,
            serverTimeSec = null,
            fetchedAtMs = 0L,
            scopeDescription = "Cache cleared",
            isGlobalScope = false,
            rateLimitRemaining = preferencesManager.current().lastRateLimitRemaining,
            retryAfterSeconds = null
        )
    }

    fun computeStats(snap: AircraftSnapshot = _snapshot.value): AviationStats {
        val list = snap.aircraft
        val airborne = list.count { !it.onGround }
        val ground = list.count { it.onGround }
        val countries = list.map { it.originCountry }.filter { it != "Unavailable" }.distinct().size
        val withCallsign = list.count { !it.callsign.isNullOrBlank() }

        val alts = list.filter { !it.onGround }.mapNotNull { it.effectiveAltitudeM }
        val avgAlt = if (alts.isNotEmpty()) alts.average() else null
        val maxAlt = alts.maxOrNull()
        val maxSpeed = list.mapNotNull { it.velocityMs }.maxOrNull()

        val topCountries = list
            .groupingBy { it.originCountry }
            .eachCount()
            .entries
            .filter { it.key != "Unavailable" }
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }

        val low = list.count { !it.onGround && (it.effectiveAltitudeM ?: -1.0) in 0.0..3048.0 }
        val mid = list.count { !it.onGround && (it.effectiveAltitudeM ?: -1.0) in 3048.01..9144.0 }
        val high = list.count { !it.onGround && (it.effectiveAltitudeM ?: -1.0) > 9144.0 }
        val altBands = listOf(
            "Surface / Taxi" to ground,
            "Low (0–10k ft)" to low,
            "Mid (10k–30k ft)" to mid,
            "Cruise (30k+ ft)" to high
        )

        return AviationStats(
            totalVisible = list.size,
            airborneCount = airborne,
            groundCount = ground,
            countriesCount = countries,
            withCallsignCount = withCallsign,
            averageAltitudeM = avgAlt,
            maxAltitudeM = maxAlt,
            maxSpeedMs = maxSpeed,
            topCountries = topCountries,
            altitudeBands = altBands,
            scopeDescription = snap.scopeDescription,
            snapshotTimeMs = snap.fetchedAtMs.takeIf { it > 0L },
            dataStatus = snap.status
        )
    }
}
