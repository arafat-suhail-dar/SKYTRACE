package com.arafat.skytrace.ui

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arafat.skytrace.SkytraceApp
import com.arafat.skytrace.data.local.FavouriteAircraftEntity
import com.arafat.skytrace.data.local.FavouriteAirportEntity
import com.arafat.skytrace.data.local.SearchHistoryEntity
import com.arafat.skytrace.data.model.AircraftFilter
import com.arafat.skytrace.data.model.AircraftSnapshot
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.data.model.AltitudeUnit
import com.arafat.skytrace.data.model.AviationStats
import com.arafat.skytrace.data.model.BoundingBox
import com.arafat.skytrace.data.model.DistanceUnit
import com.arafat.skytrace.data.model.GeoSearchResult
import com.arafat.skytrace.data.model.MapLayer
import com.arafat.skytrace.data.model.MapScope
import com.arafat.skytrace.data.model.RefreshInterval
import com.arafat.skytrace.data.model.SpeedUnit
import com.arafat.skytrace.data.model.ThemeMode
import com.arafat.skytrace.data.model.UserPreferences
import com.arafat.skytrace.notifications.FlightAlertWorker
import com.arafat.skytrace.util.LocationHelper
import com.arafat.skytrace.util.UnitFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MapFocusTarget(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val selectedIcao24: String? = null,
    val token: Long = System.nanoTime()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SkytraceApp
    val container = app.container

    val preferences: StateFlow<UserPreferences> = container.preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val snapshot: StateFlow<AircraftSnapshot> = container.aircraftRepository.snapshot

    val metadataMap: StateFlow<Map<String, com.arafat.skytrace.data.model.AircraftMetadata>> =
        container.aircraftMetadataRepository.allMetadata
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val stats: StateFlow<AviationStats> = snapshot
        .map { container.aircraftRepository.computeStats(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            container.aircraftRepository.computeStats()
        )

    val favouriteAircraft: StateFlow<List<FavouriteAircraftEntity>> =
        container.favouritesRepository.favouriteAircraft
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteAirports: StateFlow<List<FavouriteAirportEntity>> =
        container.favouritesRepository.favouriteAirports
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aircraftSearchHistory: StateFlow<List<SearchHistoryEntity>> =
        container.favouritesRepository.observeSearchHistory("AIRCRAFT")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val airportSearchHistory: StateFlow<List<SearchHistoryEntity>> =
        container.favouritesRepository.observeSearchHistory("AIRPORT")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _featuredAirports = MutableStateFlow<List<Airport>>(emptyList())
    val featuredAirports: StateFlow<List<Airport>> = _featuredAirports.asStateFlow()

    private val _featuredPhotos = MutableStateFlow<Map<String, String>>(emptyMap())
    val featuredPhotos: StateFlow<Map<String, String>> = _featuredPhotos.asStateFlow()

    private val _deviceLocation = MutableStateFlow<Location?>(null)
    val deviceLocation: StateFlow<Location?> = _deviceLocation.asStateFlow()

    private val _mapLayer = MutableStateFlow(MapLayer.DARK_RADAR)
    val mapLayer: StateFlow<MapLayer> = _mapLayer.asStateFlow()

    private val _aircraftFilter = MutableStateFlow(AircraftFilter())
    val aircraftFilter: StateFlow<AircraftFilter> = _aircraftFilter.asStateFlow()

    private val _mapFocusTarget = MutableStateFlow<MapFocusTarget?>(null)
    val mapFocusTarget: StateFlow<MapFocusTarget?> = _mapFocusTarget.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lastMapBounds = MutableStateFlow<BoundingBox?>(null)

    private var autoRefreshJob: Job? = null

    init {
        viewModelScope.launch {
            container.airportRepository.ensureSeeded()
            container.aircraftRepository.loadCachedSnapshot()
            loadFeaturedAirports()
            updateDeviceLocation()

            // Initial fetch respecting user preference & credit economy
            val prefs = container.preferencesManager.current()
            val loc = _deviceLocation.value
            val initialBox = if (prefs.defaultMapScope == MapScope.REGIONAL && loc != null) {
                BoundingBox.around(loc.latitude, loc.longitude, 7.0, 9.0)
            } else if (prefs.defaultMapScope == MapScope.REGIONAL) {
                // Default regional corridor (South Asia / Middle East / Europe) to conserve OpenSky credits
                BoundingBox(minLat = 15.0, minLon = 50.0, maxLat = 40.0, maxLon = 88.0)
            } else {
                null
            }
            val label = when {
                initialBox == null -> "Global OpenSky snapshot"
                loc != null -> "Nearby region (${"%.1f".format(loc.latitude)}°, ${"%.1f".format(loc.longitude)}°)"
                else -> "Regional airspace (15°–40°N, 50°–88°E)"
            }
            refreshAircraft(boundingBox = initialBox, scopeLabel = label)
            startAutoRefreshLoop()
        }
    }

    private suspend fun loadFeaturedAirports() {
        val list = container.airportRepository.getFeaturedAirports()
        _featuredAirports.value = list
        list.forEach { airport ->
            viewModelScope.launch {
                val (url, _) = container.airportRepository.fetchAndCacheAirportPhoto(airport)
                if (!url.isNullOrBlank()) {
                    _featuredPhotos.value = _featuredPhotos.value + (airport.icao to url)
                }
            }
        }
    }

    fun updateDeviceLocation() {
        viewModelScope.launch {
            _deviceLocation.value = LocationHelper.getCurrentLocation(app)
        }
    }

    fun onMapBoundsChanged(bounds: BoundingBox) {
        _lastMapBounds.value = bounds
    }

    fun enrichAircraft(aircraft: AircraftState, includePhoto: Boolean = true) {
        viewModelScope.launch {
            container.aircraftMetadataRepository.fetchMetadata(
                icao24 = aircraft.icao24,
                openSkyCategory = aircraft.category,
                includePhoto = includePhoto
            )
        }
    }

    fun enrichVisibleBatch(list: List<AircraftState>, limit: Int = 18) {
        viewModelScope.launch {
            val cached = metadataMap.value
            val targets = list.filter { ac ->
                val m = cached[ac.icao24.lowercase()]
                m == null || !m.isKnownAirframe
            }.take(limit)
            for (ac in targets) {
                launch {
                    container.aircraftMetadataRepository.fetchMetadata(
                        icao24 = ac.icao24,
                        openSkyCategory = ac.category,
                        includePhoto = false
                    )
                }
            }
        }
    }

    suspend fun fetchRoute(callsign: String?): com.arafat.skytrace.data.model.AircraftRouteInfo? =
        container.aircraftMetadataRepository.fetchRoute(callsign)

    fun refreshAircraft(
        boundingBox: BoundingBox? = null,
        scopeLabel: String? = null,
        useCurrentMapBounds: Boolean = false
    ) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val prefs = container.preferencesManager.current()
            val targetBox = when {
                boundingBox != null -> boundingBox
                useCurrentMapBounds -> _lastMapBounds.value
                prefs.defaultMapScope == MapScope.GLOBAL -> null
                _lastMapBounds.value != null -> _lastMapBounds.value
                _deviceLocation.value != null -> {
                    val l = _deviceLocation.value!!
                    BoundingBox.around(l.latitude, l.longitude, 7.0, 9.0)
                }
                else -> BoundingBox(15.0, 50.0, 40.0, 88.0)
            }
            val effectiveLabel = scopeLabel ?: when {
                targetBox == null -> "Global OpenSky snapshot"
                targetBox.areaSqDeg > 10000 -> "Global OpenSky snapshot"
                else -> "Viewport ${targetBox.toLabel()}"
            }
            val effectiveBox = if (targetBox != null && targetBox.areaSqDeg > 10000) null else targetBox
            val res = container.aircraftRepository.fetchStates(effectiveBox, effectiveLabel)
            res.onFailure { err ->
                _statusBanner.value = err.message
            }.onSuccess { snap ->
                _statusBanner.value = null
                enrichVisibleBatch(snap.aircraft.filter { it.hasPosition }, limit = 24)
            }
            _isRefreshing.value = false
        }
    }

    fun refreshGlobalSnapshot() {
        refreshAircraft(boundingBox = null, scopeLabel = "Global OpenSky snapshot")
    }

    private fun startAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (true) {
                val prefs = container.preferencesManager.current()
                val sec = prefs.refreshInterval.seconds
                if (!prefs.autoRefresh || sec <= 0) {
                    delay(10_000L)
                    continue
                }
                delay(sec * 1000L)
                val latestPrefs = container.preferencesManager.current()
                if (latestPrefs.autoRefresh && latestPrefs.refreshInterval.seconds > 0) {
                    refreshAircraft(useCurrentMapBounds = true)
                }
            }
        }
    }

    fun setMapLayer(layer: MapLayer) {
        _mapLayer.value = layer
    }

    fun updateFilter(transform: (AircraftFilter) -> AircraftFilter) {
        _aircraftFilter.value = transform(_aircraftFilter.value)
    }

    fun resetFilters() {
        _aircraftFilter.value = AircraftFilter()
    }

    fun focusMapOn(latitude: Double, longitude: Double, zoom: Double = 8.5, icao24: String? = null) {
        _mapFocusTarget.value = MapFocusTarget(latitude, longitude, zoom, icao24)
    }

    fun clearMapFocusTarget() {
        _mapFocusTarget.value = null
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun toggleFavouriteAircraft(aircraft: AircraftState) {
        viewModelScope.launch {
            container.favouritesRepository.toggleFavouriteAircraft(aircraft)
        }
    }

    fun removeFavouriteAircraft(icao24: String) {
        viewModelScope.launch {
            container.favouritesRepository.removeFavouriteAircraft(icao24)
        }
    }

    fun setFavouriteAircraftNotify(icao24: String, enabled: Boolean) {
        viewModelScope.launch {
            container.favouritesRepository.setAircraftNotify(icao24, enabled)
        }
    }

    fun toggleFavouriteAirport(airport: Airport) {
        viewModelScope.launch {
            container.favouritesRepository.toggleFavouriteAirport(airport)
        }
    }

    fun removeFavouriteAirport(icao: String) {
        viewModelScope.launch {
            container.favouritesRepository.removeFavouriteAirport(icao)
        }
    }

    fun getNearbyAircraft(limit: Int = 8): List<Pair<AircraftState, Double?>> {
        val loc = _deviceLocation.value
        val list = snapshot.value.aircraft.filter { it.hasPosition }
        return if (loc != null) {
            list.map { ac ->
                ac to UnitFormatter.haversineKm(loc.latitude, loc.longitude, ac.latitude!!, ac.longitude!!)
            }.sortedBy { it.second }.take(limit)
        } else {
            list.sortedByDescending { it.effectiveAltitudeM ?: -1.0 }.take(limit).map { it to null }
        }
    }

    suspend fun searchGeoLocations(query: String): List<GeoSearchResult> =
        container.airportRepository.searchLocations(query)

    suspend fun getAirportsInBounds(bounds: BoundingBox): List<Airport> =
        container.airportRepository.getAirportsInBounds(bounds)

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        container.preferencesManager.setThemeMode(mode)
    }

    fun setAltitudeUnit(unit: AltitudeUnit) = viewModelScope.launch {
        container.preferencesManager.setAltitudeUnit(unit)
    }

    fun setSpeedUnit(unit: SpeedUnit) = viewModelScope.launch {
        container.preferencesManager.setSpeedUnit(unit)
    }

    fun setDistanceUnit(unit: DistanceUnit) = viewModelScope.launch {
        container.preferencesManager.setDistanceUnit(unit)
    }

    fun setAutoRefresh(enabled: Boolean) = viewModelScope.launch {
        container.preferencesManager.setAutoRefresh(enabled)
    }

    fun setRefreshInterval(interval: RefreshInterval) = viewModelScope.launch {
        container.preferencesManager.setRefreshInterval(interval)
    }

    fun setDefaultMapScope(scope: MapScope) = viewModelScope.launch {
        container.preferencesManager.setDefaultMapScope(scope)
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        container.preferencesManager.setNotificationsEnabled(enabled)
        FlightAlertWorker.schedule(app, enabled)
    }

    fun setAlertFavouriteStatusChange(enabled: Boolean) = viewModelScope.launch {
        container.preferencesManager.setAlertFavouriteStatusChange(enabled)
    }

    fun setAlertDataOffline(enabled: Boolean) = viewModelScope.launch {
        container.preferencesManager.setAlertDataOffline(enabled)
    }

    fun saveOpenSkyCredentials(clientId: String, clientSecret: String) = viewModelScope.launch {
        container.preferencesManager.setOpenSkyCredentials(clientId, clientSecret)
        refreshAircraft(useCurrentMapBounds = true)
    }

    fun clearOpenSkyCredentials() = viewModelScope.launch {
        container.preferencesManager.clearOpenSkyCredentials()
    }

    fun clearAircraftCache() = viewModelScope.launch {
        container.aircraftRepository.clearCache()
    }
}
