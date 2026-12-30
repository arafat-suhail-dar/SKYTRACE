package com.arafat.skytrace.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Straighten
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arafat.skytrace.data.model.AirportWithRunways
import com.arafat.skytrace.data.model.MapLayer
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.AirportPhotoThumbnail
import com.arafat.skytrace.ui.components.AviationEmptyState
import com.arafat.skytrace.ui.components.TelemetryCell
import com.arafat.skytrace.ui.map.AircraftMapOverlay
import com.arafat.skytrace.ui.map.MapTileSources
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.NavyPrimary
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.PureWhite
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.UnitFormatter
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirportDetailScreen(
    icao: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onShowTrafficOnMap: (Double, Double, String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val favAirports by viewModel.favouriteAirports.collectAsStateWithLifecycle()
    val isFav = remember(favAirports, icao) { favAirports.any { it.icao.equals(icao, ignoreCase = true) } }

    var detail by remember { mutableStateOf<AirportWithRunways?>(null) }
    var imageUrl by remember { mutableStateOf<String?>(null) }
    var summary by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var miniMapRef by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(icao) {
        isLoading = true
        val loaded = viewModel.container.airportRepository.getAirportDetail(icao)
        detail = loaded
        imageUrl = loaded?.airport?.cachedImageUrl
        summary = loaded?.airport?.cachedSummary
        isLoading = false
        if (loaded != null && imageUrl.isNullOrBlank()) {
            val (fetchedUrl, fetchedSummary) = viewModel.container.airportRepository.fetchAndCacheAirportPhoto(loaded.airport)
            if (!fetchedUrl.isNullOrBlank()) imageUrl = fetchedUrl
            if (!fetchedSummary.isNullOrBlank()) summary = fetchedSummary
        }
    }

    DisposableEffect(Unit) {
        onDispose { miniMapRef?.onDetach() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val ap = detail?.airport
                    Column {
                        Text(ap?.iata ?: icao, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ICAO: $icao",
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
                    detail?.airport?.let { ap ->
                        IconButton(onClick = { viewModel.toggleFavouriteAirport(ap) }) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Save airport",
                                tint = if (isFav) OfflineCoral else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        val loaded = detail
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        if (loaded == null) {
            AviationEmptyState(
                icon = Icons.Rounded.LocalAirport,
                title = "Airport Not Found",
                description = "No record for ICAO code $icao was found in the local OurAirports database.",
                actionLabel = "Go Back",
                onAction = onBack,
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }
        val ap = loaded.airport
        val runways = loaded.runways

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Photo Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    AirportPhotoThumbnail(
                        airport = ap,
                        imageUrl = imageUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, DeepNavy.copy(alpha = 0.88f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = SkyBlueLight, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = ap.iata,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(color = DeepNavy.copy(alpha = 0.8f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = ap.icao,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = ap.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ap.displayLocation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            // Key Metrics
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCell(
                        label = "Elevation",
                        value = UnitFormatter.formatElevation(ap.elevationFt, prefs.altitudeUnit),
                        subValue = ap.typeLabel,
                        icon = Icons.Rounded.Height,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCell(
                        label = "Runways",
                        value = runways.size.toString(),
                        subValue = if (ap.scheduledService) "Scheduled service" else "General / cargo",
                        icon = Icons.Rounded.Straighten,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Action Buttons
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onShowTrafficOnMap(ap.latitude, ap.longitude, ap.name) },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = PureWhite),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Live Traffic")
                    }
                    val externalUrl = ap.homeLink.takeIf { it.startsWith("http") }
                        ?: ap.wikiTitle.takeIf { it.isNotBlank() }?.let { "https://en.wikipedia.org/wiki/$it" }
                    if (externalUrl != null) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (ap.homeLink.startsWith("http")) "Website" else "Wikipedia")
                        }
                    }
                }
            }

            // Wikipedia summary (if available)
            if (!summary.isNullOrBlank()) {
                item {
                    Card(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(summary!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Source: Wikipedia · Photo via Wikimedia Commons", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            // Coordinates + Mini Map
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text(
                            text = UnitFormatter.formatCoordinates(ap.latitude, ap.longitude),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                MapView(ctx).apply {
                                    setUseDataConnection(true)
                                    isTilesScaledToDpi = true
                                    setTileSource(MapTileSources.forLayer(MapLayer.SATELLITE))
                                    overlayManager.tilesOverlay.loadingBackgroundColor = android.graphics.Color.parseColor("#0A1628")
                                    overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.parseColor("#132642")
                                    setMultiTouchControls(true)
                                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                                    controller.setZoom(13.2)
                                    controller.setCenter(GeoPoint(ap.latitude, ap.longitude))
                                    overlays.add(
                                        org.osmdroid.views.overlay.TilesOverlay(
                                            org.osmdroid.tileprovider.MapTileProviderBasic(ctx, MapTileSources.ESRI_LABELS_OVERLAY),
                                            ctx
                                        ).apply {
                                            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
                                            loadingLineColor = android.graphics.Color.TRANSPARENT
                                        }
                                    )
                                    overlays.add(
                                        AircraftMapOverlay(
                                            density = density,
                                            onAircraftClick = {},
                                            onClusterClick = { _, _ -> },
                                            onAirportClick = {}
                                        ).apply {
                                            airports = listOf(ap)
                                            showAirports = true
                                        }
                                    )
                                    onResume()
                                    miniMapRef = this
                                }
                            }
                        )
                    }
                }
            }

            // Runways Section
            item {
                Text(
                    text = "Runways (${runways.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            if (runways.isEmpty()) {
                item {
                    Text(
                        text = "Runway data is unavailable for this airport.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(runways, key = { "${it.airportIcao}_${it.designatorPair}_${it.id}" }) { rwy ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RWY ${rwy.designatorPair}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (rwy.lighted) {
                                        Surface(color = LiveEmerald.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(12.dp))
                                                Text("LIGHTED", style = MaterialTheme.typography.labelSmall, color = LiveEmerald, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    if (rwy.closed) {
                                        Surface(color = OfflineCoral.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "CLOSED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OfflineCoral,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Length: ${UnitFormatter.formatRunwayLength(rwy.lengthFt, prefs.altitudeUnit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Width: ${UnitFormatter.formatRunwayLength(rwy.widthFt, prefs.altitudeUnit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Surface: ${rwy.surfaceLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val hdgText = listOfNotNull(
                                    rwy.leHeadingDeg?.let { "${it.toInt()}°" },
                                    rwy.heHeadingDeg?.let { "${it.toInt()}°" }
                                ).joinToString(" / ")
                                if (hdgText.isNotBlank()) {
                                    Text(
                                        text = "HDG: $hdgText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
