package com.arafat.skytrace.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arafat.skytrace.data.model.AltitudeUnit
import com.arafat.skytrace.data.model.DistanceUnit
import com.arafat.skytrace.data.model.MapScope
import com.arafat.skytrace.data.model.RefreshInterval
import com.arafat.skytrace.data.model.SpeedUnit
import com.arafat.skytrace.data.model.ThemeMode
import com.arafat.skytrace.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "skytrace_preferences")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ALTITUDE_UNIT = stringPreferencesKey("altitude_unit")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh")
        val REFRESH_INTERVAL = stringPreferencesKey("refresh_interval")
        val DEFAULT_MAP_SCOPE = stringPreferencesKey("default_map_scope")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ALERT_FAV_STATUS = booleanPreferencesKey("alert_fav_status")
        val ALERT_OFFLINE = booleanPreferencesKey("alert_offline")
        val OPENSKY_CLIENT_ID = stringPreferencesKey("opensky_client_id")
        val OPENSKY_CLIENT_SECRET = stringPreferencesKey("opensky_client_secret")
        val LAST_RATE_LIMIT = intPreferencesKey("last_rate_limit")
        val LAST_SNAPSHOT_SCOPE = stringPreferencesKey("last_snapshot_scope")
        val LAST_SNAPSHOT_TIME_MS = longPreferencesKey("last_snapshot_time_ms")
        val LAST_SNAPSHOT_IS_GLOBAL = booleanPreferencesKey("last_snapshot_is_global")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            altitudeUnit = prefs[Keys.ALTITUDE_UNIT]?.let { runCatching { AltitudeUnit.valueOf(it) }.getOrNull() } ?: AltitudeUnit.FEET,
            speedUnit = prefs[Keys.SPEED_UNIT]?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() } ?: SpeedUnit.KNOTS,
            distanceUnit = prefs[Keys.DISTANCE_UNIT]?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() } ?: DistanceUnit.NAUTICAL_MILES,
            autoRefresh = prefs[Keys.AUTO_REFRESH] ?: true,
            refreshInterval = prefs[Keys.REFRESH_INTERVAL]?.let { runCatching { RefreshInterval.valueOf(it) }.getOrNull() } ?: RefreshInterval.SEC_60,
            defaultMapScope = prefs[Keys.DEFAULT_MAP_SCOPE]?.let { runCatching { MapScope.valueOf(it) }.getOrNull() } ?: MapScope.REGIONAL,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            alertFavouriteStatusChange = prefs[Keys.ALERT_FAV_STATUS] ?: true,
            alertDataOffline = prefs[Keys.ALERT_OFFLINE] ?: false,
            openSkyClientId = prefs[Keys.OPENSKY_CLIENT_ID] ?: "",
            openSkyClientSecret = prefs[Keys.OPENSKY_CLIENT_SECRET] ?: "",
            lastRateLimitRemaining = prefs[Keys.LAST_RATE_LIMIT],
            lastSnapshotScope = prefs[Keys.LAST_SNAPSHOT_SCOPE] ?: "No snapshot yet",
            lastSnapshotTimeMs = prefs[Keys.LAST_SNAPSHOT_TIME_MS],
            lastSnapshotIsGlobal = prefs[Keys.LAST_SNAPSHOT_IS_GLOBAL] ?: false
        )
    }

    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAltitudeUnit(unit: AltitudeUnit) {
        context.dataStore.edit { it[Keys.ALTITUDE_UNIT] = unit.name }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.dataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setDistanceUnit(unit: DistanceUnit) {
        context.dataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun setAutoRefresh(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun setRefreshInterval(interval: RefreshInterval) {
        context.dataStore.edit { it[Keys.REFRESH_INTERVAL] = interval.name }
    }

    suspend fun setDefaultMapScope(scope: MapScope) {
        context.dataStore.edit { it[Keys.DEFAULT_MAP_SCOPE] = scope.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setAlertFavouriteStatusChange(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALERT_FAV_STATUS] = enabled }
    }

    suspend fun setAlertDataOffline(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALERT_OFFLINE] = enabled }
    }

    suspend fun setOpenSkyCredentials(clientId: String, clientSecret: String) {
        context.dataStore.edit {
            it[Keys.OPENSKY_CLIENT_ID] = clientId.trim()
            it[Keys.OPENSKY_CLIENT_SECRET] = clientSecret.trim()
        }
    }

    suspend fun clearOpenSkyCredentials() {
        context.dataStore.edit {
            it.remove(Keys.OPENSKY_CLIENT_ID)
            it.remove(Keys.OPENSKY_CLIENT_SECRET)
        }
    }

    suspend fun updateSnapshotMetadata(
        scope: String,
        fetchedAtMs: Long,
        isGlobal: Boolean,
        rateLimitRemaining: Int?
    ) {
        context.dataStore.edit {
            it[Keys.LAST_SNAPSHOT_SCOPE] = scope
            it[Keys.LAST_SNAPSHOT_TIME_MS] = fetchedAtMs
            it[Keys.LAST_SNAPSHOT_IS_GLOBAL] = isGlobal
            if (rateLimitRemaining != null) {
                it[Keys.LAST_RATE_LIMIT] = rateLimitRemaining
            }
        }
    }

    suspend fun updateRateLimit(remaining: Int) {
        context.dataStore.edit { it[Keys.LAST_RATE_LIMIT] = remaining }
    }

    suspend fun clearSnapshotMetadata() {
        context.dataStore.edit {
            it.remove(Keys.LAST_SNAPSHOT_SCOPE)
            it.remove(Keys.LAST_SNAPSHOT_TIME_MS)
            it.remove(Keys.LAST_SNAPSHOT_IS_GLOBAL)
        }
    }
}
