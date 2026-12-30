package com.arafat.skytrace.data.model

data class Airport(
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
    val cachedImageUrl: String? = null,
    val cachedSummary: String? = null
) {
    val displayLocation: String
        get() = listOf(city, countryName).filter { it.isNotBlank() }.joinToString(", ")

    val typeLabel: String
        get() = when (type) {
            "large_airport" -> "Large International"
            "medium_airport" -> "Medium Regional"
            "small_airport" -> "Small Airfield"
            else -> type.replace("_", " ").replaceFirstChar { it.uppercase() }
        }
}

data class Runway(
    val id: Long = 0,
    val airportIcao: String,
    val leIdent: String,
    val heIdent: String,
    val lengthFt: Int?,
    val widthFt: Int?,
    val surface: String,
    val lighted: Boolean,
    val closed: Boolean,
    val leHeadingDeg: Double?,
    val heHeadingDeg: Double?
) {
    val designatorPair: String
        get() = listOf(leIdent, heIdent).filter { it.isNotBlank() }.joinToString(" / ")

    val surfaceLabel: String
        get() = surface.takeIf { it.isNotBlank() }?.let { raw ->
            when (raw.uppercase()) {
                "ASP" -> "Asphalt"
                "CON" -> "Concrete"
                "ASPH-CON", "ASP/CON" -> "Asphalt / Concrete"
                "GRS", "TURF" -> "Grass / Turf"
                "GRV" -> "Gravel"
                "BIT" -> "Bitumen"
                else -> raw
            }
        } ?: "Unavailable"
}

data class AirportWithRunways(
    val airport: Airport,
    val runways: List<Runway>
)

data class AviationInfoCard(
    val id: String,
    val badge: String,
    val title: String,
    val summary: String,
    val detail: String
)

object AviationKnowledge {
    val cards: List<AviationInfoCard> = listOf(
        AviationInfoCard(
            id = "adsb",
            badge = "SURVEILLANCE",
            title = "How ADS-B Works",
            summary = "Aircraft broadcast GNSS position, altitude, velocity, and ICAO24 identity on 1090 MHz.",
            detail = "Automatic Dependent Surveillance–Broadcast (ADS-B) transmits unencrypted digital messages roughly twice per second. Ground receivers operated by the OpenSky Network community capture and aggregate these frames in real time."
        ),
        AviationInfoCard(
            id = "icao24",
            badge = "IDENTIFIERS",
            title = "ICAO24 vs Callsign",
            summary = "ICAO24 is a permanent 6-hex airframe address; callsigns change per flight leg.",
            detail = "Every transponder-equipped aircraft carries a unique 24-bit hexadecimal ICAO address assigned by its national civil aviation authority. Callsigns (like AIC101 or BAW117) identify the active flight or registration."
        ),
        AviationInfoCard(
            id = "squawk",
            badge = "TRANSPONDER",
            title = "Notable Squawk Codes",
            summary = "7500 Hijack · 7600 Radio Failure · 7700 General Emergency · 1200/7000 VFR.",
            detail = "Air traffic control assigns a 4-digit octal transponder code (squawk) from 0000 to 7777 to correlate radar targets with flight plans. Reserved emergency codes alert controllers immediately."
        ),
        AviationInfoCard(
            id = "altitude",
            badge = "ALTITUDE",
            title = "Baro vs Geometric Altitude",
            summary = "Barometric altitude references standard pressure; geometric altitude uses GNSS height.",
            detail = "Above the transition altitude, pilots fly Flight Levels referenced to 1013.25 hPa (29.92 inHg) so all aircraft share a common separation datum regardless of local weather pressure."
        ),
        AviationInfoCard(
            id = "runways",
            badge = "AIRPORTS",
            title = "Reading Runway Numbers",
            summary = "Runway designators reflect magnetic heading rounded to the nearest 10 degrees.",
            detail = "Runway 09 faces approximately 090° (east); its opposite end is Runway 27 (270° west). Parallel runways add L (Left), C (Center), or R (Right)."
        )
    )
}
