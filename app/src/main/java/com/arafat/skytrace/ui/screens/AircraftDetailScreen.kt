package com.arafat.skytrace.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arafat.skytrace.data.model.AircraftCategory
import com.arafat.skytrace.data.model.AircraftClassifier
import com.arafat.skytrace.data.model.AircraftMetadata
import com.arafat.skytrace.data.model.AircraftRouteInfo
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.arafat.skytrace.data.model.MapLayer
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.AircraftCompassDial
import com.arafat.skytrace.ui.components.AviationEmptyState
import com.arafat.skytrace.ui.components.TelemetryCell
import com.arafat.skytrace.ui.components.VerticalRateBadge
import com.arafat.skytrace.ui.map.AircraftMapOverlay
import com.arafat.skytrace.ui.map.MapTileSources
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.NavyElevated
import com.arafat.skytrace.ui.theme.NavyPrimary
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.PureWhite
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.UnitFormatter
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AircraftDetailScreen(
    icao24: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onShowOnLiveMap: (Double, Double, String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val metadataMap by viewModel.metadataMap.collectAsStateWithLifecycle()
    val favList by viewModel.favouriteAircraft.collectAsStateWithLifecycle()
    val favRecord = remember(favList, icao24) {
        favList.firstOrNull { it.icao24.equals(icao24, ignoreCase = true) }
    }

    var aircraft by remember { mutableStateOf<AircraftState?>(null) }
    var metadata by remember { mutableStateOf<AircraftMetadata?>(null) }
    var routeInfo by remember { mutableStateOf<AircraftRouteInfo?>(null) }
    var trackPoints by remember { mutableStateOf<List<AircraftTrackPoint>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingTrack by remember { mutableStateOf(false) }
    var trackNote by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var miniMapRef by remember { mutableStateOf<MapView?>(null) }

    // Sync local metadata whenever Room emits update
    LaunchedEffect(metadataMap, icao24) {
        metadataMap[icao24.lowercase()]?.let { metadata = it }
    }

    LaunchedEffect(icao24) {
        val cachedAc = viewModel.container.aircraftRepository.getCachedByIcao24(icao24)
        aircraft = cachedAc
        metadata = viewModel.container.aircraftMetadataRepository.getCached(icao24)

        // Fetch fresh aircraft metadata & photo in parallel with OpenSky state
        launch {
            val meta = viewModel.container.aircraftMetadataRepository.fetchMetadata(
                icao24 = icao24,
                openSkyCategory = cachedAc?.category,
                includePhoto = true
            )
            if (meta != null) metadata = meta
        }

        cachedAc?.callsign?.let { cs ->
            launch { routeInfo = viewModel.fetchRoute(cs) }
        }

        isRefreshing = true
        val res = viewModel.container.aircraftRepository.fetchSingleAircraft(icao24)
        res.onSuccess { live ->
            if (live != null) {
                aircraft = live
                statusMessage = "Live telemetry · OpenSky Network"
                if (routeInfo == null && !live.callsign.isNullOrBlank()) {
                    launch { routeInfo = viewModel.fetchRoute(live.callsign) }
                }
            } else if (aircraft == null) {
                statusMessage = "No active transponder report for ${icao24.uppercase()}."
            }
        }.onFailure {
            statusMessage = "Showing last cached data (live lookup unavailable)."
        }
        isRefreshing = false
    }

    DisposableEffect(Unit) {
        onDispose {
            miniMapRef?.onPause()
            miniMapRef?.onDetach()
            miniMapRef = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = aircraft?.displayCallsign ?: icao24.uppercase(),
                            fontWeight = FontWeight.Bold
                        )
                        val sub = listOfNotNull(
                            metadata?.icaoTypeCode,
                            metadata?.registration,
                            icao24.uppercase()
                        ).joinToString(" · ")
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        enabled = !isRefreshing,
                        onClick = {
                            scope.launch {
                                isRefreshing = true
                                val res = viewModel.container.aircraftRepository.fetchSingleAircraft(icao24)
                                res.onSuccess { live ->
                                    if (live != null) {
                                        aircraft = live
                                        statusMessage = "Refreshed just now."
                                    } else {
                                        statusMessage = "No current signal reported."
                                    }
                                }.onFailure { err ->
                                    statusMessage = err.message ?: "Refresh failed."
                                }
                                isRefreshing = false
                            }
                        }
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh aircraft")
                        }
                    }
                    aircraft?.let { ac ->
                        IconButton(onClick = { viewModel.toggleFavouriteAircraft(ac) }) {
                            Icon(
                                imageVector = if (favRecord != null) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Save favourite",
                                tint = if (favRecord != null) OfflineCoral else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        val ac = aircraft
        if (ac == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator()
                } else {
                    AviationEmptyState(
                        icon = Icons.Rounded.AirplanemodeActive,
                        title = "Aircraft Unavailable",
                        description = statusMessage ?: "No OpenSky telemetry is currently available for ICAO24 ${icao24.uppercase()}.",
                        actionLabel = "Go Back",
                        onAction = onBack
                    )
                }
            }
            return@Scaffold
        }

        val meta = metadata
        val effectiveCat = meta?.category?.takeIf { it != AircraftCategory.OTHER }
            ?: AircraftClassifier.classify(meta?.icaoTypeCode, meta?.model, meta?.operatorName, ac.category)
        val route = routeInfo

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Full-bleed Real Aircraft Photo Hero (Planespotters.net)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .background(
                            Brush.linearGradient(listOf(DeepNavy, NavyElevated))
                        )
                        .clickable(enabled = !meta?.photoPageUrl.isNullOrBlank()) {
                            meta?.photoPageUrl?.let { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        }
                ) {
                    // Subtle aircraft watermark while photo loads / if unavailable
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = null,
                        tint = SkyBlueLight.copy(alpha = 0.16f),
                        modifier = Modifier
                            .size(92.dp)
                            .align(Alignment.Center)
                            .rotate(45f)
                    )
                    if (!meta?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = meta.photoUrl,
                            contentDescription = meta.displayModel ?: ac.displayCallsign,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        DeepNavy.copy(alpha = 0.35f),
                                        DeepNavy.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )

                    // Status & category pills top-left
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (ac.onGround) DelayedAmber.copy(alpha = 0.90f) else LiveEmerald.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (ac.onGround) "ON GROUND" else "AIRBORNE",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepNavy,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        if (effectiveCat != AircraftCategory.OTHER) {
                            Surface(
                                color = DeepNavy.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, SkyBlueLight.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = effectiveCat.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyBlueLight,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Photographer attribution chip top-right
                    if (!meta?.photoCredit.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp),
                            color = DeepNavy.copy(alpha = 0.70f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "© ${meta!!.photoCredit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Main identity bottom-left
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = meta?.displayModel ?: ac.displayCallsign,
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = listOfNotNull(
                            meta?.operatorName ?: route?.airlineName,
                            meta?.registration?.let { "Reg $it" },
                            meta?.icaoTypeCode?.let { "Type $it" }
                        ).joinToString("  ·  ")
                        Text(
                            text = if (metaLine.isNotBlank()) metaLine else "${ac.originCountry} · ${ac.icao24.uppercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyBlueLight,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Route Card (Origin ━━✈━━ Destination) when available
            if (route != null && route.hasEndpoints) {
                item {
                    Card(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = listOfNotNull(route.airlineName, route.callsignIata).joinToString(" · "),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = route.callsign,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = route.originIata!!,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = route.originCity ?: route.originName.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HorizontalDivider(modifier = Modifier.width(26.dp), color = SkyBlue)
                                    Icon(
                                        imageVector = Icons.Rounded.AirplanemodeActive,
                                        contentDescription = null,
                                        tint = SkyBlue,
                                        modifier = Modifier.size(20.dp).rotate(90f)
                                    )
                                    HorizontalDivider(modifier = Modifier.width(26.dp), color = SkyBlue)
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = route.destinationIata!!,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = route.destinationCity ?: route.destinationName.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Flight Instruments & High-Contrast Compass Dial
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "FLIGHT TELEMETRY",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBlueLight,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (ac.onGround) "On Ground" else UnitFormatter.formatAltitude(ac.effectiveAltitudeM, prefs.altitudeUnit),
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${UnitFormatter.formatSpeed(ac.velocityMs, prefs.speedUnit)}  ·  ${UnitFormatter.formatHeading(ac.trueTrackDeg)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite.copy(alpha = 0.85f),
                                fontFamily = FontFamily.Monospace
                            )
                            VerticalRateBadge(ac.verticalRateMs, prefs.altitudeUnit)
                        }
                        AircraftCompassDial(
                            headingDeg = ac.trueTrackDeg,
                            iconRes = com.arafat.skytrace.ui.components.AircraftIcons.drawableFor(
                                category = effectiveCat,
                                icaoTypeCode = meta?.icaoTypeCode,
                                openSkyCategory = ac.category
                            )
                        )
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Embedded Live Mini-Map (with dark navy loading background & no tile reset bug!)
            if (ac.hasPosition) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(210.dp)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                MapView(ctx).apply {
                                    setUseDataConnection(true)
                                    isTilesScaledToDpi = true
                                    setTileSource(MapTileSources.forLayer(MapLayer.SATELLITE))
                                    overlayManager.tilesOverlay.loadingBackgroundColor = AndroidColor.parseColor("#0A1628")
                                    overlayManager.tilesOverlay.loadingLineColor = AndroidColor.parseColor("#132642")
                                    setMultiTouchControls(true)
                                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                                    controller.setZoom(if (route?.hasCoordinates == true) 4.6 else 7.4)
                                    controller.setCenter(GeoPoint(ac.latitude!!, ac.longitude!!))
                                    overlays.add(
                                        org.osmdroid.views.overlay.TilesOverlay(
                                            org.osmdroid.tileprovider.MapTileProviderBasic(ctx, MapTileSources.ESRI_LABELS_OVERLAY),
                                            ctx
                                        ).apply {
                                            loadingBackgroundColor = AndroidColor.TRANSPARENT
                                            loadingLineColor = AndroidColor.TRANSPARENT
                                        }
                                    )
                                    val currentTrack = trackPoints
                                    val currentRoute = route
                                    val overlay = AircraftMapOverlay(
                                        density = density,
                                        onAircraftClick = {},
                                        onClusterClick = { _, _ -> },
                                        onAirportClick = {}
                                    ).apply {
                                        this.aircraft = listOf(ac)
                                        this.metadataMap = metadataMap
                                        this.selectedIcao24 = ac.icao24
                                        this.showAirports = false
                                        this.enableClustering = false
                                        this.trackPoints = currentTrack
                                        this.activeRoute = currentRoute
                                        this.isDarkBase = true
                                    }
                                    overlays.add(overlay)
                                    onResume()
                                    miniMapRef = this
                                }
                            },
                            update = { map ->
                                val ov = map.overlays.filterIsInstance<AircraftMapOverlay>().firstOrNull()
                                ov?.aircraft = listOf(ac)
                                ov?.metadataMap = metadataMap
                                ov?.trackPoints = trackPoints
                                ov?.activeRoute = route
                                map.controller.setCenter(GeoPoint(ac.latitude!!, ac.longitude!!))
                                map.invalidate()
                            }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isLoadingTrack = true
                                    trackNote = null
                                    val res = viewModel.container.aircraftRepository.fetchTrack(ac.icao24)
                                    res.onSuccess { pts ->
                                        trackPoints = pts
                                        trackNote = if (pts.isEmpty()) "No track waypoints available." else "Loaded ${pts.size} track waypoints."
                                    }.onFailure { err ->
                                        trackNote = err.message ?: "Live track unavailable."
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
                                Text("Load Track")
                            }
                        }
                        Button(
                            onClick = { onShowOnLiveMap(ac.latitude!!, ac.longitude!!, ac.icao24) },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = PureWhite),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open on Map")
                        }
                    }
                }
            }

            if (!trackNote.isNullOrBlank()) {
                item {
                    Text(
                        trackNote!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Primary Telemetry Cells
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCell(
                        label = "Barometric Alt",
                        value = UnitFormatter.formatAltitude(ac.baroAltitudeM, prefs.altitudeUnit),
                        subValue = UnitFormatter.formatFlightLevel(ac.baroAltitudeM) ?: "Standard QNH",
                        icon = Icons.Rounded.Terrain,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = "Geometric Alt",
                        value = UnitFormatter.formatAltitude(ac.geoAltitudeM, prefs.altitudeUnit),
                        subValue = "GNSS height",
                        icon = Icons.Rounded.Terrain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCell(
                        label = "Ground Speed",
                        value = UnitFormatter.formatSpeed(ac.velocityMs, prefs.speedUnit),
                        subValue = "True track ${UnitFormatter.formatHeading(ac.trueTrackDeg)}",
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = "Squawk Code",
                        value = ac.squawk ?: "Unavailable",
                        subValue = if (ac.spi) "Special Purpose Active" else "Standard transponder",
                        icon = Icons.Rounded.Sensors,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Airframe Specification Card (Airbus A320, Boeing 777F, etc.)
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text("Aircraft Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DetailKeyValueRow("Model", meta?.displayModel ?: "Unavailable")
                        DetailKeyValueRow("Manufacturer", meta?.manufacturer ?: "Unavailable")
                        DetailKeyValueRow("ICAO Type Code", meta?.icaoTypeCode ?: "Unavailable")
                        DetailKeyValueRow("Category", effectiveCat.label)
                        DetailKeyValueRow("Registration", meta?.registration ?: "Unavailable")
                        DetailKeyValueRow("Operator / Airline", meta?.operatorName ?: route?.airlineName ?: "Unavailable")
                        DetailKeyValueRow("Origin Country", ac.originCountry)
                        if (!meta?.source.isNullOrBlank()) {
                            Text(
                                text = "Airframe metadata via ${meta!!.source} · Photos via Planespotters.net",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Transponder & Position Card
            item {
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text("Position & Transponder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DetailKeyValueRow(
                            label = "Coordinates",
                            value = UnitFormatter.formatCoordinates(ac.latitude, ac.longitude),
                            trailing = if (ac.hasPosition) {
                                {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy coordinates",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                clipboard.setText(AnnotatedString("${ac.latitude}, ${ac.longitude}"))
                                                Toast.makeText(context, "Coordinates copied", Toast.LENGTH_SHORT).show()
                                            }
                                    )
                                }
                            } else null
                        )
                        DetailKeyValueRow("ICAO24 Address", ac.icao24.uppercase())
                        DetailKeyValueRow("Callsign", ac.callsign ?: "Unavailable")
                        DetailKeyValueRow("Position Source", ac.positionSourceLabel)
                        DetailKeyValueRow("ADS-B Class", ac.categoryLabel)
                        DetailKeyValueRow("Last Position", ac.timePosition?.let { UnitFormatter.formatUtcTime(it * 1000L) } ?: "Unavailable")
                        DetailKeyValueRow("Last Contact", if (ac.lastContact > 0) UnitFormatter.formatUtcTime(ac.lastContact * 1000L) else "Unavailable")
                    }
                }
            }

            // Notification alert toggle when saved as favourite
            if (favRecord != null) {
                item {
                    Card(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setFavouriteAircraftNotify(ac.icao24, !favRecord.notifyOnUpdate)
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (favRecord.notifyOnUpdate) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (favRecord.notifyOnUpdate) SkyBlue else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Status change alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (favRecord.notifyOnUpdate) "Alerts enabled for airborne / ground transitions" else "Alerts muted for this aircraft",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            trailing?.invoke()
        }
    }
}
