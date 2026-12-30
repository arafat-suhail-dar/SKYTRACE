package com.arafat.skytrace.util

import com.arafat.skytrace.data.model.AltitudeUnit
import com.arafat.skytrace.data.model.DistanceUnit
import com.arafat.skytrace.data.model.SpeedUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object UnitFormatter {

    fun formatAltitude(meters: Double?, unit: AltitudeUnit): String {
        if (meters == null || !meters.isFinite()) return "Unavailable"
        return when (unit) {
            AltitudeUnit.FEET -> {
                val ft = (meters * 3.28084).roundToInt()
                "%,d ft".format(Locale.US, ft)
            }
            AltitudeUnit.METERS -> {
                "%,d m".format(Locale.US, meters.roundToInt())
            }
        }
    }

    fun formatFlightLevel(meters: Double?): String? {
        if (meters == null || !meters.isFinite()) return null
        val ft = meters * 3.28084
        if (ft < 10_000) return null
        val fl = (ft / 100.0).roundToInt()
        return "FL%03d".format(Locale.US, fl)
    }

    fun formatSpeed(metersPerSec: Double?, unit: SpeedUnit): String {
        if (metersPerSec == null || !metersPerSec.isFinite()) return "Unavailable"
        return when (unit) {
            SpeedUnit.KNOTS -> "${(metersPerSec * 1.94384).roundToInt()} kt"
            SpeedUnit.KMH -> "${(metersPerSec * 3.6).roundToInt()} km/h"
            SpeedUnit.MPH -> "${(metersPerSec * 2.23694).roundToInt()} mph"
            SpeedUnit.MS -> "${"%.1f".format(Locale.US, metersPerSec)} m/s"
        }
    }

    fun formatVerticalRate(metersPerSec: Double?, unit: AltitudeUnit): String {
        if (metersPerSec == null || !metersPerSec.isFinite()) return "Unavailable"
        val sign = if (metersPerSec > 0.1) "+" else ""
        return when (unit) {
            AltitudeUnit.FEET -> {
                val fpm = (metersPerSec * 196.8504).roundToInt()
                "$sign%,d fpm".format(Locale.US, fpm)
            }
            AltitudeUnit.METERS -> {
                "$sign${"%.1f".format(Locale.US, metersPerSec)} m/s"
            }
        }
    }

    fun formatHeading(degrees: Double?): String {
        if (degrees == null || !degrees.isFinite()) return "Unavailable"
        val norm = ((degrees % 360.0) + 360.0) % 360.0
        val cardinal = when {
            norm < 22.5 || norm >= 337.5 -> "N"
            norm < 67.5 -> "NE"
            norm < 112.5 -> "E"
            norm < 157.5 -> "SE"
            norm < 202.5 -> "S"
            norm < 247.5 -> "SW"
            norm < 292.5 -> "W"
            else -> "NW"
        }
        return "${norm.roundToInt()}° $cardinal"
    }

    fun formatDistance(km: Double, unit: DistanceUnit): String = when (unit) {
        DistanceUnit.NAUTICAL_MILES -> "${"%.1f".format(Locale.US, km * 0.539957)} nm"
        DistanceUnit.KILOMETERS -> "${"%.1f".format(Locale.US, km)} km"
        DistanceUnit.MILES -> "${"%.1f".format(Locale.US, km * 0.621371)} mi"
    }

    fun formatCoordinates(lat: Double?, lon: Double?): String {
        if (lat == null || lon == null || !lat.isFinite() || !lon.isFinite()) return "Unavailable"
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return "${"%.4f".format(Locale.US, abs(lat))}° $latDir, ${"%.4f".format(Locale.US, abs(lon))}° $lonDir"
    }

    fun formatRunwayLength(lengthFt: Int?, unit: AltitudeUnit): String {
        if (lengthFt == null) return "Unavailable"
        return when (unit) {
            AltitudeUnit.FEET -> "%,d ft".format(Locale.US, lengthFt)
            AltitudeUnit.METERS -> "%,d m".format(Locale.US, (lengthFt * 0.3048).roundToInt())
        }
    }

    fun formatElevation(elevFt: Int?, unit: AltitudeUnit): String {
        if (elevFt == null) return "Unavailable"
        return when (unit) {
            AltitudeUnit.FEET -> "%,d ft".format(Locale.US, elevFt)
            AltitudeUnit.METERS -> "%,d m".format(Locale.US, (elevFt * 0.3048).roundToInt())
        }
    }

    fun formatRelativeTime(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "Never"
        val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 5 -> "Just now"
            diffSec < 60 -> "${diffSec}s ago"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86400}d ago"
        }
    }

    fun formatUtcTime(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "Unavailable"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm:ss 'UTC'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(timestampMs))
    }

    fun formatShortTime(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "—"
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestampMs))
    }

    /** Great-circle Haversine distance in kilometers. */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
