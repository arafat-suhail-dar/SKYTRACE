package com.arafat.skytrace.data.model

enum class DataStatus(val label: String) {
    LIVE("LIVE"),
    DELAYED("DELAYED"),
    OFFLINE("OFFLINE")
}

data class BoundingBox(
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double
) {
    val areaSqDeg: Double
        get() = ((maxLat - minLat).coerceAtLeast(0.0)) * ((maxLon - minLon).coerceAtLeast(0.0))

    val estimatedCreditCost: Int
        get() = when {
            areaSqDeg <= 25.0 -> 1
            areaSqDeg <= 100.0 -> 2
            areaSqDeg <= 400.0 -> 3
            else -> 4
        }

    fun contains(lat: Double, lon: Double): Boolean =
        lat in minLat..maxLat && lon in minLon..maxLon

    fun toLabel(): String =
        "${"%.1f".format(minLat)}°–${"%.1f".format(maxLat)}°N, ${"%.1f".format(minLon)}°–${"%.1f".format(maxLon)}°E"

    companion object {
        fun around(lat: Double, lon: Double, halfLatDeg: Double = 6.0, halfLonDeg: Double = 8.0): BoundingBox =
            BoundingBox(
                minLat = (lat - halfLatDeg).coerceIn(-85.0, 85.0),
                minLon = (lon - halfLonDeg).coerceIn(-180.0, 180.0),
                maxLat = (lat + halfLatDeg).coerceIn(-85.0, 85.0),
                maxLon = (lon + halfLonDeg).coerceIn(-180.0, 180.0)
            )
    }
}

data class AircraftState(
    val icao24: String,
    val callsign: String?,
    val originCountry: String,
    val timePosition: Long?,
    val lastContact: Long,
    val longitude: Double?,
    val latitude: Double?,
    val baroAltitudeM: Double?,
    val onGround: Boolean,
    val velocityMs: Double?,
    val trueTrackDeg: Double?,
    val verticalRateMs: Double?,
    val geoAltitudeM: Double?,
    val squawk: String?,
    val spi: Boolean,
    val positionSource: Int?,
    val category: Int?
) {
    val displayCallsign: String
        get() = callsign?.trim()?.takeIf { it.isNotEmpty() } ?: icao24.uppercase()

    val effectiveAltitudeM: Double?
        get() = baroAltitudeM ?: geoAltitudeM

    val hasPosition: Boolean
        get() = latitude != null && longitude != null

    val positionSourceLabel: String
        get() = when (positionSource) {
            0 -> "ADS-B"
            1 -> "ASTERIX"
            2 -> "MLAT"
            3 -> "FLARM"
            else -> "Unavailable"
        }

    val categoryLabel: String
        get() = when (category) {
            1 -> "No ADS-B Category"
            2 -> "Light (< 15,500 lbs)"
            3 -> "Small (15.5k–75k lbs)"
            4 -> "Large (75k–300k lbs)"
            5 -> "High Vortex Large"
            6 -> "Heavy (> 300,000 lbs)"
            7 -> "High Performance"
            8 -> "Rotorcraft"
            9 -> "Glider / Sailplane"
            10 -> "Lighter-than-air"
            11 -> "Parachutist / Skydiver"
            12 -> "Ultralight / Hang-glider"
            14 -> "UAV / Drone"
            15 -> "Space / Trans-atmospheric"
            16 -> "Emergency Surface Vehicle"
            17 -> "Service Surface Vehicle"
            else -> "Unavailable"
        }
}

data class AircraftTrackPoint(
    val timestampSec: Long,
    val latitude: Double,
    val longitude: Double,
    val baroAltitudeM: Double?,
    val trueTrackDeg: Double?,
    val onGround: Boolean
)

data class AircraftSnapshot(
    val aircraft: List<AircraftState>,
    val status: DataStatus,
    val serverTimeSec: Long?,
    val fetchedAtMs: Long,
    val scopeDescription: String,
    val isGlobalScope: Boolean,
    val rateLimitRemaining: Int?,
    val retryAfterSeconds: Int?,
    val errorMessage: String? = null
)

data class AviationStats(
    val totalVisible: Int,
    val airborneCount: Int,
    val groundCount: Int,
    val countriesCount: Int,
    val withCallsignCount: Int,
    val averageAltitudeM: Double?,
    val maxAltitudeM: Double?,
    val maxSpeedMs: Double?,
    val topCountries: List<Pair<String, Int>>,
    val altitudeBands: List<Pair<String, Int>>,
    val scopeDescription: String,
    val snapshotTimeMs: Long?,
    val dataStatus: DataStatus
)

data class AircraftFilter(
    val airborneOnly: Boolean = false,
    val groundOnly: Boolean = false,
    val minAltitudeM: Double? = null,
    val maxAltitudeM: Double? = null,
    val originCountry: String? = null,
    val category: AircraftCategory = AircraftCategory.ALL,
    val queryText: String = "",
    val showAirportsLayer: Boolean = true,
    val enableClustering: Boolean = true
) {
    val activeCount: Int
        get() = listOfNotNull(
            if (airborneOnly) 1 else null,
            if (groundOnly) 1 else null,
            if (minAltitudeM != null || maxAltitudeM != null) 1 else null,
            if (!originCountry.isNullOrBlank()) 1 else null,
            if (category != AircraftCategory.ALL) 1 else null,
            if (queryText.isNotBlank()) 1 else null
        ).size

    fun matches(aircraft: AircraftState, metadata: AircraftMetadata? = null): Boolean {
        if (airborneOnly && aircraft.onGround) return false
        if (groundOnly && !aircraft.onGround) return false
        val alt = aircraft.effectiveAltitudeM
        if (minAltitudeM != null && (alt == null || alt < minAltitudeM)) return false
        if (maxAltitudeM != null && (alt == null || alt > maxAltitudeM)) return false
        if (!originCountry.isNullOrBlank() && !aircraft.originCountry.equals(originCountry, ignoreCase = true)) {
            return false
        }
        if (category != AircraftCategory.ALL) {
            val effectiveCat = metadata?.category?.takeIf { it != AircraftCategory.OTHER }
                ?: AircraftClassifier.classify(null, null, null, aircraft.category)
            if (effectiveCat != category) return false
        }
        if (queryText.isNotBlank()) {
            val q = queryText.trim().lowercase()
            val matchCallsign = aircraft.callsign?.lowercase()?.contains(q) == true
            val matchIcao = aircraft.icao24.lowercase().contains(q)
            val matchCountry = aircraft.originCountry.lowercase().contains(q)
            val matchModel = metadata?.displayModel?.lowercase()?.contains(q) == true
            val matchType = metadata?.icaoTypeCode?.lowercase()?.contains(q) == true
            val matchReg = metadata?.registration?.lowercase()?.contains(q) == true
            val matchOp = metadata?.operatorName?.lowercase()?.contains(q) == true
            if (!matchCallsign && !matchIcao && !matchCountry && !matchModel && !matchType && !matchReg && !matchOp) {
                return false
            }
        }
        return true
    }
}

enum class MapLayer(val label: String, val subtitle: String) {
    DARK_RADAR("Dark Radar", "Esri dark aviation canvas"),
    NIGHT_OSM("Night Chart", "Detailed OpenStreetMap in night mode"),
    LIGHT_CANVAS("Light Canvas", "Clean Esri light minimal map"),
    STANDARD_OSM("Standard", "OpenStreetMap streets & geography"),
    TERRAIN("Terrain", "Topographic elevation contours"),
    SATELLITE("Satellite", "Esri World Imagery aerial view")
}

data class GeoSearchResult(
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val zoomLevel: Double = 8.5,
    val isAirport: Boolean = false,
    val airportIcao: String? = null
)
