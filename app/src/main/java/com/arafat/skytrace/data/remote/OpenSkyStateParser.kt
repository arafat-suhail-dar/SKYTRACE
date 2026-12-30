package com.arafat.skytrace.data.remote

import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.google.gson.JsonElement

/**
 * Parses OpenSky Network /api/states/all and /api/tracks/all array payloads
 * strictly following the OpenSky REST API 1.4.0 specification.
 */
object OpenSkyStateParser {

    fun parseStates(response: OpenSkyStatesResponse): List<AircraftState> {
        val rows = response.states ?: return emptyList()
        val result = ArrayList<AircraftState>(rows.size)
        for (row in rows) {
            if (row.size < 12) continue
            val icao24 = row.str(0)?.lowercase()?.takeIf { it.isNotBlank() } ?: continue
            val callsign = row.str(1)?.trim()?.takeIf { it.isNotEmpty() }
            val originCountry = row.str(2)?.takeIf { it.isNotBlank() } ?: "Unavailable"
            val timePosition = row.long(3)
            val lastContact = row.long(4) ?: timePosition ?: 0L
            val longitude = row.double(5)
            val latitude = row.double(6)
            val baroAltitude = row.double(7)
            val onGround = row.bool(8) ?: false
            val velocity = row.double(9)
            val trueTrack = row.double(10)
            val verticalRate = row.double(11)
            // index 12 is sensors int[] (null unless filtered by sensor)
            val geoAltitude = if (row.size > 13) row.double(13) else null
            val squawk = if (row.size > 14) row.str(14)?.takeIf { it.isNotBlank() } else null
            val spi = if (row.size > 15) row.bool(15) ?: false else false
            val positionSource = if (row.size > 16) row.int(16) else null
            val category = if (row.size > 17) row.int(17) else null

            result.add(
                AircraftState(
                    icao24 = icao24,
                    callsign = callsign,
                    originCountry = originCountry,
                    timePosition = timePosition,
                    lastContact = lastContact,
                    longitude = longitude,
                    latitude = latitude,
                    baroAltitudeM = baroAltitude,
                    onGround = onGround,
                    velocityMs = velocity,
                    trueTrackDeg = trueTrack,
                    verticalRateMs = verticalRate,
                    geoAltitudeM = geoAltitude,
                    squawk = squawk,
                    spi = spi,
                    positionSource = positionSource,
                    category = category
                )
            )
        }
        return result
    }

    fun parseTrack(response: OpenSkyTrackResponse): List<AircraftTrackPoint> {
        val path = response.path ?: return emptyList()
        val points = ArrayList<AircraftTrackPoint>(path.size)
        for (wp in path) {
            if (wp.size < 6) continue
            val ts = wp.long(0) ?: continue
            val lat = wp.double(1) ?: continue
            val lon = wp.double(2) ?: continue
            val baroAlt = wp.double(3)
            val track = wp.double(4)
            val onGround = wp.bool(5) ?: false
            points.add(
                AircraftTrackPoint(
                    timestampSec = ts,
                    latitude = lat,
                    longitude = lon,
                    baroAltitudeM = baroAlt,
                    trueTrackDeg = track,
                    onGround = onGround
                )
            )
        }
        return points
    }

    private fun List<JsonElement?>.valid(index: Int): JsonElement? {
        if (index >= size) return null
        val el = this[index] ?: return null
        return if (el.isJsonNull) null else el
    }

    private fun List<JsonElement?>.str(index: Int): String? =
        valid(index)?.takeIf { it.isJsonPrimitive }?.asString

    private fun List<JsonElement?>.double(index: Int): Double? =
        valid(index)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() }
            ?.takeIf { it.isFinite() }

    private fun List<JsonElement?>.long(index: Int): Long? =
        valid(index)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asLong }.getOrNull() }

    private fun List<JsonElement?>.int(index: Int): Int? =
        valid(index)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }

    private fun List<JsonElement?>.bool(index: Int): Boolean? =
        valid(index)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asBoolean }.getOrNull() }
}
