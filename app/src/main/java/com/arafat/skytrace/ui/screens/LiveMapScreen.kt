package com.arafat.skytrace.ui.screens

import android.Manifest
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arafat.skytrace.data.model.AircraftCategory
import com.arafat.skytrace.data.model.AircraftClassifier
import com.arafat.skytrace.data.model.AircraftRouteInfo
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.data.model.BoundingBox
import com.arafat.skytrace.data.model.GeoSearchResult
import com.arafat.skytrace.data.model.MapLayer
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.LiveStatusPill
import com.arafat.skytrace.ui.components.TelemetryCell
import com.arafat.skytrace.ui.components.VerticalRateBadge
import com.arafat.skytrace.ui.map.AircraftMapOverlay
import com.arafat.skytrace.ui.map.MapTileSources
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.NavyPrimary
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.PureWhite
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.LocationHelper
import com.arafat.skytrace.util.UnitFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveMapScreen(
    viewModel: MainViewModel,
    onOpenAircraftDetail: (String) -> Unit,
    onOpenAirportDetail: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val metadataMap by viewModel.metadataMap.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val mapLayer by viewModel.mapLayer.collectAsStateWithLifecycle()
    val filter by viewModel.aircraftFilter.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val favAircraft by viewModel.favouriteAircraft.collectAsStateWithLifecycle()
    val focusTarget by viewModel.mapFocusTarget.collectAsStateWithLifecycle()
    val deviceLoc by viewModel.deviceLocation.collectAsStateWithLifecycle()

    val favIcaoSet = remember(favAircraft) { favAircraft.map { it.icao24.lowercase() }.toSet() }
    val filteredAircraft = remember(snapshot.aircraft, metadataMap, filter) {
        snapshot.aircraft.filter { ac ->
            ac.hasPosition && filter.matches(ac, metadataMap[ac.icao24.lowercase()])
        }
    }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var visibleAirports by remember { mutableStateOf<List<Airport>>(emptyList()) }
    var selectedAircraft by remember { mutableStateOf<AircraftState?>(null) }
    var selectedRoute by remember { mutableStateOf<AircraftRouteInfo?>(null) }
    var selectedTrack by remember { mutableStateOf<List<AircraftTrackPoint>>(emptyList()) }
    var trackStatusMessage by remember { mutableStateOf<String?>(null) }
    var isLoadingTrack by remember { mutableStateOf(false) }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showFiltersSheet by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<GeoSearchResult>>(emptyList()) }
    var isSearchingGeo by remember { mutableStateOf(false) }

    val isDarkLayer = MapTileSources.isDarkBase(mapLayer)
    val hudBg = if (isDarkLayer) Color(0xE80A1728) else Color(0xF5FFFFFF)
    val hudFg = if (isDarkLayer) PureWhite else NavyPrimary
    val hudMuted = if (isDarkLayer) PureWhite.copy(alpha = 0.65f) else Color(0xFF64748B)
    val hudBorder = if (isDarkLayer) PureWhite.copy(alpha = 0.12f) else Color(0x1A0B1F3A)

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                val loc = LocationHelper.getCurrentLocation(context)
                viewModel.updateDeviceLocation()
                if (loc != null) {
                    mapViewRef?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude), 8.0, 750L)
                    viewModel.refreshAircraft(
                        boundingBox = BoundingBox.around(loc.latitude, loc.longitude, 7.0, 9.0),
                        scopeLabel = "Around you (${"%.1f".format(loc.latitude)}°, ${"%.1f".format(loc.longitude)}°)"
                    )
                }
            }
        }
    }

    var isFetchingPhoto by remember { mutableStateOf(false) }
    var fullScreenPhotoUrl by remember { mutableStateOf<String?>(null) }

    // Fetch real aircraft model, registration, photo, and flight route when user selects an aircraft
    LaunchedEffect(selectedAircraft?.icao24) {
        val ac = selectedAircraft ?: return@LaunchedEffect
        isFetchingPhoto = true
        launch {
            viewModel.container.aircraftMetadataRepository.fetchMetadata(
                icao24 = ac.icao24,
                openSkyCategory = ac.category,
                includePhoto = true
            )
            isFetchingPhoto = false
        }
        selectedRoute = viewModel.fetchRoute(ac.callsign)
    }

    // Keep selectedAircraft telemetry fresh when snapshot updates
    LaunchedEffect(snapshot.aircraft) {
        val sel = selectedAircraft ?: return@LaunchedEffect
        val updated = snapshot.aircraft.firstOrNull { it.icao24.equals(sel.icao24, ignoreCase = true) }
        if (updated != null) {
            selectedAircraft = updated
        }
    }

    // Debounced geographic search
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        isSearchingGeo = true
        searchResults = viewModel.searchGeoLocations(q)
        isSearchingGeo = false
    }

    // Overlay instance
    val aircraftOverlay = remember {
        AircraftMapOverlay(
            density = density,
            onAircraftClick = { ac ->
                selectedAircraft = ac
                selectedTrack = emptyList()
                selectedRoute = null
                trackStatusMessage = null
            },
            onClusterClick = { center, targetZoom ->
                mapViewRef?.controller?.animateTo(center, targetZoom, 500L)
            },
            onAirportClick = { ap ->
                onOpenAirportDetail(ap.icao)
            }
        )
    }

    // Handle external focus targets (from AircraftDetail / AirportDetail / Search)
    LaunchedEffect(focusTarget, mapViewRef) {
        val target = focusTarget ?: return@LaunchedEffect
        val map = mapViewRef ?: return@LaunchedEffect
        map.controller.animateTo(GeoPoint(target.latitude, target.longitude), target.zoom, 700L)
        if (!target.selectedIcao24.isNullOrBlank()) {
            selectedAircraft = snapshot.aircraft.firstOrNull {
                it.icao24.equals(target.selectedIcao24, ignoreCase = true)
            }
        }
        viewModel.clearMapFocusTarget()
    }

    // Transparent borders & place labels overlaid cleanly on Satellite imagery
    val satLabelsOverlay = remember {
        org.osmdroid.views.overlay.TilesOverlay(
            org.osmdroid.tileprovider.MapTileProviderBasic(context, MapTileSources.ESRI_LABELS_OVERLAY),
            context
        ).apply {
            loadingBackgroundColor = AndroidColor.TRANSPARENT
            loadingLineColor = AndroidColor.TRANSPARENT
        }
    }

    // Switch tile source ONLY when mapLayer genuinely changes — prevents wiping active tile downloads!
    LaunchedEffect(mapLayer, mapViewRef) {
        val map = mapViewRef ?: return@LaunchedEffect
        val desiredSource = MapTileSources.forLayer(mapLayer)
        if (map.tileProvider.tileSource.name() != desiredSource.name()) {
            map.setTileSource(desiredSource)
        }
        val filterMatrix = MapTileSources.colorFilterFor(mapLayer)
        map.overlayManager.tilesOverlay.setColorFilter(filterMatrix)
        map.overlayManager.tilesOverlay.loadingBackgroundColor = if (isDarkLayer) {
            AndroidColor.parseColor("#0A1628")
        } else {
            AndroidColor.parseColor("#E9EEF5")
        }
        map.overlayManager.tilesOverlay.loadingLineColor = if (isDarkLayer) {
            AndroidColor.parseColor("#132642")
        } else {
            AndroidColor.parseColor("#D8E1EC")
        }
        val hasLabels = map.overlays.contains(satLabelsOverlay)
        if (mapLayer == MapLayer.SATELLITE && !hasLabels) {
            val idx = map.overlays.indexOf(aircraftOverlay).coerceAtLeast(0)
            map.overlays.add(idx, satLabelsOverlay)
        } else if (mapLayer != MapLayer.SATELLITE && hasLabels) {
            map.overlays.remove(satLabelsOverlay)
        }
        map.invalidate()
    }

    // Lifecycle resume/pause cleanly (detach ONLY on dispose of screen)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewRef?.onPause()
            mapViewRef?.onDetach()
            mapViewRef = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setUseDataConnection(true)
                    isTilesScaledToDpi = true
                    setTileSource(MapTileSources.forLayer(mapLayer))
                    overlayManager.tilesOverlay.setColorFilter(MapTileSources.colorFilterFor(mapLayer))
                    overlayManager.tilesOverlay.loadingBackgroundColor = AndroidColor.parseColor("#0A1628")
                    overlayManager.tilesOverlay.loadingLineColor = AndroidColor.parseColor("#132642")

                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    minZoomLevel = 2.5
                    maxZoomLevel = 16.0
                    isHorizontalMapRepetitionEnabled = true
                    isVerticalMapRepetitionEnabled = false

                    val initLat = deviceLoc?.latitude ?: 26.5
                    val initLon = deviceLoc?.longitude ?: 72.0
                    controller.setZoom(if (deviceLoc != null) 6.5 else 4.6)
                    controller.setCenter(GeoPoint(initLat, initLon))

                    if (mapLayer == MapLayer.SATELLITE) {
                        overlays.add(satLabelsOverlay)
                    }
                    aircraftOverlay.aircraft = filteredAircraft
                    aircraftOverlay.metadataMap = metadataMap
                    aircraftOverlay.isDarkBase = isDarkLayer
                    overlays.add(aircraftOverlay)

                    val reportBounds = {
                        val bb = boundingBox
                        if (bb.latNorth > bb.latSouth && bb.lonEast != bb.lonWest) {
                            val safeBox = BoundingBox(
                                minLat = bb.latSouth.coerceIn(-85.0, 85.0),
                                minLon = bb.lonWest.coerceIn(-180.0, 180.0),
                                maxLat = bb.latNorth.coerceIn(-85.0, 85.0),
                                maxLon = bb.lonEast.coerceIn(-180.0, 180.0)
                            )
                            viewModel.onMapBoundsChanged(safeBox)
                            scope.launch {
                                visibleAirports = viewModel.getAirportsInBounds(safeBox)
                            }
                        }
                    }

                    addMapListener(object : MapListener {
                        override fun onScroll(event: ScrollEvent?): Boolean {
                            reportBounds()
                            return false
                        }

                        override fun onZoom(event: ZoomEvent?): Boolean {
                            reportBounds()
                            return false
                        }
                    })

                    onResume()
                    post {
                        reportBounds()
                        invalidate()
                    }
                    mapViewRef = this
                }
            },
            update = { map ->
                aircraftOverlay.aircraft = filteredAircraft
                aircraftOverlay.metadataMap = metadataMap
                aircraftOverlay.airports = visibleAirports
                aircraftOverlay.trackPoints = selectedTrack
                aircraftOverlay.activeRoute = selectedRoute
                aircraftOverlay.selectedIcao24 = selectedAircraft?.icao24
                aircraftOverlay.showAirports = filter.showAirportsLayer
                aircraftOverlay.enableClustering = filter.enableClustering
                aircraftOverlay.isDarkBase = isDarkLayer
                map.invalidate()
            }
        )

        // Top Search & Category Filter Rail
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hudBg,
                border = BorderStroke(1.dp, hudBorder),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SkyBlue,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search city, airport (DEL, DXB, LHR)...",
                                color = hudMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = hudFg,
                            unfocusedTextColor = hudFg,
                            cursorColor = SkyBlue
                        )
                    )
                    if (isSearchingGeo) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp,
                            color = SkyBlue
                        )
                    } else if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            searchResults = emptyList()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = hudMuted)
                        }
                    }
                }
            }

            // Geo Search Dropdown
            AnimatedVisibility(visible = searchResults.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = hudBg,
                    border = BorderStroke(1.dp, hudBorder),
                    shadowElevation = 8.dp
                ) {
                    LazyColumn(modifier = Modifier.height((searchResults.size * 58).coerceAtMost(236).dp)) {
                        items(searchResults) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mapViewRef?.controller?.animateTo(
                                            GeoPoint(item.latitude, item.longitude),
                                            item.zoomLevel,
                                            700L
                                        )
                                        val bbox = BoundingBox.around(item.latitude, item.longitude, 5.5, 7.5)
                                        viewModel.refreshAircraft(bbox, "Around ${item.title}")
                                        searchQuery = ""
                                        searchResults = emptyList()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isAirport) Icons.Rounded.LocalAirport else Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = if (item.isAirport) DelayedAmber else SkyBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = hudFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = hudMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = hudBorder)
                        }
                    }
                }
            }

            // One-thumb Aircraft Category Filter Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                items(AircraftCategory.entries) { cat ->
                    val active = filter.category == cat
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                viewModel.updateFilter { it.copy(category = cat) }
                            },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) SkyBlue else hudBg,
                        border = BorderStroke(1.dp, if (active) SkyBlue else hudBorder),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (cat != AircraftCategory.ALL && cat != AircraftCategory.OTHER) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(
                                        id = com.arafat.skytrace.ui.components.AircraftIcons.drawableFor(cat)
                                    ),
                                    contentDescription = null,
                                    tint = if (active) DeepNavy else com.arafat.skytrace.ui.components.AircraftIcons.accentFor(cat),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = cat.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) DeepNavy else hudFg,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Right-side Grouped Aviation Tool Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hudBg,
                border = BorderStroke(1.dp, hudBorder),
                shadowElevation = 6.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DockIconButton(
                        icon = Icons.Rounded.Layers,
                        contentDescription = "Map layers",
                        tint = hudFg,
                        onClick = { showLayersSheet = true }
                    )
                    HorizontalDivider(modifier = Modifier.width(28.dp), color = hudBorder)
                    DockIconButton(
                        icon = Icons.Rounded.FilterList,
                        contentDescription = "Filters",
                        tint = if (filter.activeCount > 0) SkyBlue else hudFg,
                        badgeCount = filter.activeCount,
                        onClick = { showFiltersSheet = true }
                    )
                    HorizontalDivider(modifier = Modifier.width(28.dp), color = hudBorder)
                    DockIconButton(
                        icon = Icons.Rounded.MyLocation,
                        contentDescription = "Current location",
                        tint = hudFg,
                        onClick = {
                            if (!LocationHelper.hasLocationPermission(context)) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                scope.launch {
                                    val loc = LocationHelper.getCurrentLocation(context)
                                    if (loc != null) {
                                        mapViewRef?.controller?.animateTo(
                                            GeoPoint(loc.latitude, loc.longitude),
                                            8.0,
                                            700L
                                        )
                                        viewModel.refreshAircraft(
                                            BoundingBox.around(loc.latitude, loc.longitude, 7.0, 9.0),
                                            "Around you"
                                        )
                                    }
                                }
                            }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.width(28.dp), color = hudBorder)
                    DockIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Refresh viewport",
                        tint = hudFg,
                        isLoading = isRefreshing,
                        onClick = {
                            val map = mapViewRef
                            if (map != null) {
                                val bb = map.boundingBox
                                val safe = BoundingBox(
                                    bb.latSouth.coerceIn(-85.0, 85.0),
                                    bb.lonWest.coerceIn(-180.0, 180.0),
                                    bb.latNorth.coerceIn(-85.0, 85.0),
                                    bb.lonEast.coerceIn(-180.0, 180.0)
                                )
                                if (safe.areaSqDeg > 9000.0) {
                                    viewModel.refreshGlobalSnapshot()
                                } else {
                                    viewModel.refreshAircraft(safe, "Current map area")
                                }
                            } else {
                                viewModel.refreshAircraft()
                            }
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hudBg,
                border = BorderStroke(1.dp, hudBorder),
                shadowElevation = 6.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DockIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Zoom in",
                        tint = hudFg,
                        onClick = { mapViewRef?.controller?.zoomIn() }
                    )
                    HorizontalDivider(modifier = Modifier.width(28.dp), color = hudBorder)
                    DockIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Zoom out",
                        tint = hudFg,
                        onClick = { mapViewRef?.controller?.zoomOut() }
                    )
                }
            }
        }

        // Unified Bottom-Left Live Telemetry Status Pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 16.dp)
                .clickable { viewModel.refreshGlobalSnapshot() },
            shape = RoundedCornerShape(16.dp),
            color = hudBg,
            border = BorderStroke(1.dp, hudBorder),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiveStatusPill(status = snapshot.status, compact = true)
                    Text(
                        text = "${filteredAircraft.size} visible",
                        style = MaterialTheme.typography.labelLarge,
                        color = hudFg,
                        fontWeight = FontWeight.Bold
                    )
                    if (snapshot.rateLimitRemaining != null) {
                        Text(
                            text = "· ${snapshot.rateLimitRemaining} cr",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = "${if (snapshot.isGlobalScope) "Global" else "Regional (tap for global)"} · ${
                        if (snapshot.fetchedAtMs > 0) UnitFormatter.formatShortTime(snapshot.fetchedAtMs) else "Loading..."
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = hudMuted
                )
            }
        }
    }

    // Selected Aircraft Rich Preview Bottom Sheet
    selectedAircraft?.let { ac ->
        val isFav = ac.icao24.lowercase() in favIcaoSet
        val meta = metadataMap[ac.icao24.lowercase()]
        val effectiveCat = meta?.category?.takeIf { it != AircraftCategory.OTHER }
            ?: AircraftClassifier.classify(meta?.icaoTypeCode, meta?.model, meta?.operatorName, ac.category)
        val route = selectedRoute

        ModalBottomSheet(
            onDismissRequest = {
                selectedAircraft = null
                selectedTrack = emptyList()
                selectedRoute = null
                trackStatusMessage = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Full-width Hero Photo of the clicked aircraft
                val heroImg = meta?.photoUrl ?: meta?.photoThumbUrl
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(DeepNavy, NavyPrimary)))
                        .clickable(enabled = !heroImg.isNullOrBlank()) {
                            fullScreenPhotoUrl = heroImg
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (heroImg.isNullOrBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isFetchingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = SkyBlueLight
                                )
                                Text(
                                    text = "Fetching aircraft photo...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite.copy(alpha = 0.72f)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AirplanemodeActive,
                                    contentDescription = null,
                                    tint = SkyBlueLight.copy(alpha = 0.45f),
                                    modifier = Modifier.size(48.dp).rotate(45f)
                                )
                                Text(
                                    text = "No photo available for ${ac.icao24.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite.copy(alpha = 0.65f)
                                )
                            }
                        }
                    } else {
                        AsyncImage(
                            model = heroImg,
                            contentDescription = meta?.displayModel ?: ac.displayCallsign,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bottom gradient scrim for crisp overlays
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        DeepNavy.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    )

                    // Top-left status & category pills
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (ac.onGround) DelayedAmber.copy(alpha = 0.92f) else LiveEmerald.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (ac.onGround) "ON GROUND" else "AIRBORNE",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavy,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (effectiveCat != AircraftCategory.OTHER) {
                            Surface(
                                color = DeepNavy.copy(alpha = 0.82f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, SkyBlueLight.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = effectiveCat.shortLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyBlueLight,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Bottom-right photo credit badge
                    if (!meta?.photoCredit.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            color = DeepNavy.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (meta!!.photoCredit!!.contains("Wikipedia", true)) {
                                    meta.photoCredit!!
                                } else {
                                    "© ${meta.photoCredit}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Bottom-left callsign & model overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 12.dp, bottom = 10.dp, end = 120.dp)
                    ) {
                        Text(
                            text = ac.displayCallsign,
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = meta?.displayModel
                                ?: if (isFetchingPhoto) "Identifying airframe..."
                                else if (effectiveCat != AircraftCategory.OTHER) effectiveCat.label
                                else ac.originCountry,
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyBlueLight,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Identity & Favourite row below photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val subline = listOfNotNull(
                        meta?.operatorName ?: route?.airlineName,
                        meta?.registration,
                        meta?.icaoTypeCode,
                        ac.icao24.uppercase()
                    ).joinToString(" · ")
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.toggleFavouriteAircraft(ac) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Save favourite",
                            tint = if (isFav) OfflineCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Category badge & route pill if known
                if (route != null && route.hasEndpoints) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(route.originIata!!, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                Text(route.originCity ?: route.originCountry.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.width(34.dp), color = SkyBlue)
                                Icon(Icons.Rounded.AirplanemodeActive, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp).rotate(90f))
                                HorizontalDivider(modifier = Modifier.width(34.dp), color = SkyBlue)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(route.destinationIata!!, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                Text(route.destinationCity ?: route.destinationCountry.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryCell(
                        label = "Altitude",
                        value = if (ac.onGround) "On Ground" else UnitFormatter.formatAltitude(ac.effectiveAltitudeM, prefs.altitudeUnit),
                        subValue = UnitFormatter.formatFlightLevel(ac.effectiveAltitudeM) ?: effectiveCat.shortLabel,
                        icon = Icons.Rounded.Terrain,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = "Ground Speed",
                        value = UnitFormatter.formatSpeed(ac.velocityMs, prefs.speedUnit),
                        subValue = UnitFormatter.formatHeading(ac.trueTrackDeg),
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerticalRateBadge(ac.verticalRateMs, prefs.altitudeUnit)
                    Text(
                        text = "Contact: ${UnitFormatter.formatRelativeTime(ac.lastContact * 1000L)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!trackStatusMessage.isNullOrBlank()) {
                    Text(
                        text = trackStatusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isLoadingTrack = true
                                trackStatusMessage = null
                                val res = viewModel.container.aircraftRepository.fetchTrack(ac.icao24)
                                res.onSuccess { pts ->
                                    selectedTrack = pts
                                    trackStatusMessage = if (pts.isEmpty()) "No track waypoints returned." else "Showing ${pts.size} track waypoints."
                                }.onFailure { err ->
                                    trackStatusMessage = err.message ?: "Live track unavailable."
                                }
                                isLoadingTrack = false
                            }
                        },
                        enabled = !isLoadingTrack,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isLoadingTrack) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Track")
                        }
                    }
                    Button(
                        onClick = {
                            val id = ac.icao24
                            selectedAircraft = null
                            onOpenAircraftDetail(id)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = PureWhite),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Rounded.AirplanemodeActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Full Details")
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Map Layers Sheet
    if (showLayersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLayersSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Map Layers", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                MapLayer.entries.forEach { layer ->
                    val selected = layer == mapLayer
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setMapLayer(layer)
                                showLayersSheet = false
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SkyBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(layer.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(layer.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(SkyBlue)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Aircraft Filters Sheet
    if (showFiltersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aircraft Filters", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { viewModel.resetFilters() }) {
                        Text("Reset All")
                    }
                }

                Text("Aircraft Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AircraftCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = filter.category == cat,
                            onClick = { viewModel.updateFilter { it.copy(category = cat) } },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }

                Text("Flight Status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !filter.airborneOnly && !filter.groundOnly,
                        onClick = { viewModel.updateFilter { it.copy(airborneOnly = false, groundOnly = false) } },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = filter.airborneOnly,
                        onClick = { viewModel.updateFilter { it.copy(airborneOnly = !it.airborneOnly, groundOnly = false) } },
                        label = { Text("Airborne Only") }
                    )
                    FilterChip(
                        selected = filter.groundOnly,
                        onClick = { viewModel.updateFilter { it.copy(groundOnly = !it.groundOnly, airborneOnly = false) } },
                        label = { Text("On Ground Only") }
                    )
                }

                Text("Altitude Band", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter.minAltitudeM == null && filter.maxAltitudeM == null,
                        onClick = { viewModel.updateFilter { it.copy(minAltitudeM = null, maxAltitudeM = null) } },
                        label = { Text("Any") }
                    )
                    FilterChip(
                        selected = filter.maxAltitudeM == 3048.0,
                        onClick = { viewModel.updateFilter { it.copy(minAltitudeM = 0.0, maxAltitudeM = 3048.0) } },
                        label = { Text("< 10k ft") }
                    )
                    FilterChip(
                        selected = filter.minAltitudeM == 3048.0 && filter.maxAltitudeM == 9144.0,
                        onClick = { viewModel.updateFilter { it.copy(minAltitudeM = 3048.0, maxAltitudeM = 9144.0) } },
                        label = { Text("10k–30k ft") }
                    )
                    FilterChip(
                        selected = filter.minAltitudeM == 9144.0,
                        onClick = { viewModel.updateFilter { it.copy(minAltitudeM = 9144.0, maxAltitudeM = null) } },
                        label = { Text("30k+ ft") }
                    )
                }

                OutlinedTextField(
                    value = filter.queryText,
                    onValueChange = { v -> viewModel.updateFilter { it.copy(queryText = v) } },
                    label = { Text("Callsign, Model (A320/B777), Reg, Airline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cluster markers when zoomed out", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = filter.enableClustering,
                        onCheckedChange = { c -> viewModel.updateFilter { it.copy(enableClustering = c) } }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show OurAirports beacons", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = filter.showAirportsLayer,
                        onCheckedChange = { c -> viewModel.updateFilter { it.copy(showAirportsLayer = c) } }
                    )
                }

                Button(
                    onClick = { showFiltersSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply (${filteredAircraft.size} visible)")
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Fullscreen aircraft photo viewer
    fullScreenPhotoUrl?.let { photoUrl ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { fullScreenPhotoUrl = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullScreenPhotoUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Aircraft photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                )
                IconButton(
                    onClick = { fullScreenPhotoUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 36.dp, end = 16.dp)
                        .background(DeepNavy.copy(alpha = 0.7f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close photo", tint = PureWhite)
                }
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    badgeCount: Int = 0,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = SkyBlue
            )
        } else {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
        }
        if (badgeCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                shape = CircleShape,
                color = SkyBlue
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = DeepNavy,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}
