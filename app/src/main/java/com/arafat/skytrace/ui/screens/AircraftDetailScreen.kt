package com.arafat.skytrace.ui.screens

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
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MyLocation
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    val favList by viewModel.favouriteAircraft.collectAsStateWithLifecycle()
    val favRecord = remember(favList, icao24) {
        favList.firstOrNull { it.icao24.equals(icao24, ignoreCase = true) }
    }

    var aircraft by remember { mutableStateOf<AircraftState?>(null) }
    var trackPoints by remember { mutableStateOf<List<AircraftTrackPoint>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingTrack by remember { mutableStateOf(false) }
    var trackNote by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var miniMapRef by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(icao24) {
        aircraft = viewModel.container.aircraftRepository.getCachedByIcao24(icao24)
        isRefreshing = true
        val res = viewModel.container.aircraftRepository.fetchSingleAircraft(icao24)
        res.onSuccess { live ->
            if (live != null) {
                aircraft = live
                statusMessage = "Updated directly from OpenSky Network."
            } else if (aircraft == null) {
                statusMessage = "No active transponder report for ${icao24.uppercase()}."
            }
        }.onFailure {
            statusMessage = "Showing last cached data (live lookup unavailable)."
        }
        isRefreshing = false
    }

    DisposableEffect(Unit) {
        onDispose { miniMapRef?.onDetach() }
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
                        Text(
                            text = "ICAO24: ${icao24.uppercase()}",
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Status Banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (ac.onGround) DelayedAmber.copy(alpha = 0.2f) else LiveEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = if (ac.onGround) "ON GROUND" else "AIRBORNE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (ac.onGround) DelayedAmber else LiveEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = ac.displayCallsign,
                                style = MaterialTheme.typography.displaySmall,
                                color = PureWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = ac.originCountry,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyBlueLight
                            )
                            VerticalRateBadge(ac.verticalRateMs, prefs.altitudeUnit)
                        }
                        AircraftCompassDial(headingDeg = ac.trueTrackDeg)
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Mini-map preview (if aircraft has coordinates)
            if (ac.hasPosition) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                MapView(ctx).apply {
                                    setTileSource(MapTileSources.forLayer(MapLayer.DARK_RADAR))
                                    setMultiTouchControls(true)
                                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                                    controller.setZoom(7.2)
                                    controller.setCenter(GeoPoint(ac.latitude!!, ac.longitude!!))
                                    val currentTrack = trackPoints
                                    val overlay = AircraftMapOverlay(
                                        density = density,
                                        onAircraftClick = {},
                                        onClusterClick = { _, _ -> },
                                        onAirportClick = {}
                                    ).apply {
                                        this.aircraft = listOf(ac)
                                        this.selectedIcao24 = ac.icao24
                                        this.showAirports = false
                                        this.enableClustering = false
                                        this.trackPoints = currentTrack
                                    }
                                    overlays.add(overlay)
                                    miniMapRef = this
                                }
                            },
                            update = { map ->
                                val ov = map.overlays.filterIsInstance<AircraftMapOverlay>().firstOrNull()
                                ov?.aircraft = listOf(ac)
                                ov?.trackPoints = trackPoints
                                map.controller.setCenter(GeoPoint(ac.latitude!!, ac.longitude!!))
                                map.invalidate()
                            }
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Text(trackNote!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }

            // Primary Telemetry Grid
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryCell(
                        label = "Barometric Alt",
                        value = UnitFormatter.formatAltitude(ac.baroAltitudeM, prefs.altitudeUnit),
                        subValue = UnitFormatter.formatFlightLevel(ac.baroAltitudeM),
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

            // Coordinates & Source Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Position & Transponder Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        DetailKeyValueRow("Origin Country", ac.originCountry)
                        DetailKeyValueRow("ICAO24 Address", ac.icao24.uppercase())
                        DetailKeyValueRow("Callsign", ac.callsign ?: "Unavailable")
                        DetailKeyValueRow("Position Source", ac.positionSourceLabel)
                        DetailKeyValueRow("Aircraft Category", ac.categoryLabel)
                        DetailKeyValueRow("Last Position", ac.timePosition?.let { UnitFormatter.formatUtcTime(it * 1000L) } ?: "Unavailable")
                        DetailKeyValueRow("Last Contact", if (ac.lastContact > 0) UnitFormatter.formatUtcTime(ac.lastContact * 1000L) else "Unavailable")
                    }
                }
            }

            // Notification alert toggle when saved as favourite
            if (favRecord != null) {
                item {
                    Card(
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
