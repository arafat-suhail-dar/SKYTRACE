package com.arafat.skytrace.data.model

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AltitudeUnit(val label: String, val symbol: String) {
    FEET("Feet", "ft"),
    METERS("Meters", "m")
}

enum class SpeedUnit(val label: String, val symbol: String) {
    KNOTS("Knots", "kt"),
    KMH("Kilometers/h", "km/h"),
    MPH("Miles/h", "mph"),
    MS("Meters/s", "m/s")
}

enum class DistanceUnit(val label: String, val symbol: String) {
    NAUTICAL_MILES("Nautical miles", "nm"),
    KILOMETERS("Kilometers", "km"),
    MILES("Miles", "mi")
}

enum class RefreshInterval(val label: String, val seconds: Int) {
    MANUAL("Manual only", 0),
    SEC_30("Every 30 seconds", 30),
    SEC_60("Every 60 seconds", 60),
    MIN_2("Every 2 minutes", 120),
    MIN_5("Every 5 minutes", 300)
}

enum class MapScope(val label: String, val description: String) {
    REGIONAL("Regional viewport", "Saves OpenSky API credits (1–3 credits/request)"),
    GLOBAL("Global snapshot", "Fetches worldwide states (4 credits/request)")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val altitudeUnit: AltitudeUnit = AltitudeUnit.FEET,
    val speedUnit: SpeedUnit = SpeedUnit.KNOTS,
    val distanceUnit: DistanceUnit = DistanceUnit.NAUTICAL_MILES,
    val autoRefresh: Boolean = true,
    val refreshInterval: RefreshInterval = RefreshInterval.SEC_60,
    val defaultMapScope: MapScope = MapScope.REGIONAL,
    val notificationsEnabled: Boolean = false,
    val alertFavouriteStatusChange: Boolean = true,
    val alertDataOffline: Boolean = false,
    val openSkyClientId: String = "",
    val openSkyClientSecret: String = "",
    val lastRateLimitRemaining: Int? = null,
    val lastSnapshotScope: String = "No data yet",
    val lastSnapshotTimeMs: Long? = null,
    val lastSnapshotIsGlobal: Boolean = false
) {
    val hasOpenSkyCredentials: Boolean
        get() = openSkyClientId.isNotBlank() && openSkyClientSecret.isNotBlank()
}
