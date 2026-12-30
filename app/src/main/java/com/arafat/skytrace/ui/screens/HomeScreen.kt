package com.arafat.skytrace.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arafat.skytrace.data.model.AviationInfoCard
import com.arafat.skytrace.data.model.AviationKnowledge
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.AircraftRowCard
import com.arafat.skytrace.ui.components.AirportPhotoThumbnail
import com.arafat.skytrace.ui.components.LiveStatusPill
import com.arafat.skytrace.ui.components.RadarWorldMapPreview
import com.arafat.skytrace.ui.components.SectionHeader
import com.arafat.skytrace.ui.components.SkytraceLogoMark
import com.arafat.skytrace.ui.components.StatMetricCard
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.NavyElevated
import com.arafat.skytrace.ui.theme.PureWhite
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.LocationHelper
import com.arafat.skytrace.util.UnitFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenLiveMap: () -> Unit,
    onOpenExplore: (Int) -> Unit,
    onOpenAirports: () -> Unit,
    onOpenAircraftDetail: (String) -> Unit,
    onOpenAirportDetail: (String) -> Unit
) {
    val context = LocalContext.current
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val metadataMap by viewModel.metadataMap.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val featuredAirports by viewModel.featuredAirports.collectAsStateWithLifecycle()
    val featuredPhotos by viewModel.featuredPhotos.collectAsStateWithLifecycle()
    val favAircraft by viewModel.favouriteAircraft.collectAsStateWithLifecycle()
    val favAirports by viewModel.favouriteAirports.collectAsStateWithLifecycle()
    val deviceLoc by viewModel.deviceLocation.collectAsStateWithLifecycle()

    var selectedKnowledgeCard by remember { mutableStateOf<AviationInfoCard?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            viewModel.updateDeviceLocation()
        }
    }

    val favIcaoSet = remember(favAircraft) { favAircraft.map { it.icao24.lowercase() }.toSet() }
    val nearbyAircraft = remember(snapshot.aircraft, deviceLoc) {
        viewModel.getNearbyAircraft(limit = 6)
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshAircraft() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Premium Aviation Hero Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(DeepNavy, NavyElevated)
                            )
                        )
                        .padding(start = 18.dp, end = 18.dp, top = 44.dp, bottom = 22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SkytraceLogoMark(size = 42.dp)
                                Column {
                                    Text(
                                        text = "SKYTRACE",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = PureWhite,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "The World Above, Live.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkyBlueLight
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiveStatusPill(status = snapshot.status, compact = true)
                                IconButton(
                                    onClick = { viewModel.refreshAircraft() },
                                    enabled = !isRefreshing
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = SkyBlueLight
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh live data",
                                            tint = PureWhite
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Welcome to Global Airspace",
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (snapshot.fetchedAtMs > 0) {
                                    "Dataset: ${snapshot.scopeDescription} · Updated ${UnitFormatter.formatRelativeTime(snapshot.fetchedAtMs)}"
                                } else {
                                    "Connecting to OpenSky Network ADS-B feed..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.72f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Error banner if rate-limited or offline
                        if (!snapshot.errorMessage.isNullOrBlank()) {
                            Surface(
                                color = DelayedAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DelayedAmber.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = snapshot.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Interactive World Map Preview
            item {
                RadarWorldMapPreview(
                    aircraft = snapshot.aircraft,
                    status = snapshot.status,
                    scopeLabel = snapshot.scopeDescription,
                    isLoading = isRefreshing,
                    onClick = onOpenLiveMap,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Quick Access Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile("Live Map", Icons.Rounded.Public, SkyBlue, onOpenLiveMap, Modifier.weight(1f))
                    QuickActionTile("Search", Icons.Rounded.Search, LiveEmerald, { onOpenExplore(0) }, Modifier.weight(1f))
                    QuickActionTile("Airports", Icons.Rounded.LocalAirport, DelayedAmber, onOpenAirports, Modifier.weight(1f))
                    QuickActionTile("Stats", Icons.Rounded.BarChart, SkyBlueLight, { onOpenExplore(1) }, Modifier.weight(1f))
                }
            }

            // Global / Dataset Aircraft Statistics Grid
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = "Airspace Snapshot",
                        subtitle = if (snapshot.isGlobalScope) "Global OpenSky dataset" else "Active regional scope",
                        actionLabel = "Full Stats",
                        onActionClick = { onOpenExplore(1) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = "Visible Aircraft",
                            value = stats.totalVisible.toString(),
                            icon = Icons.Rounded.AirplanemodeActive,
                            accent = SkyBlue,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Airborne",
                            value = stats.airborneCount.toString(),
                            icon = Icons.Rounded.FlightTakeoff,
                            accent = LiveEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = "On Ground",
                            value = stats.groundCount.toString(),
                            icon = Icons.Rounded.FlightLand,
                            accent = DelayedAmber,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Countries",
                            value = stats.countriesCount.toString(),
                            icon = Icons.Rounded.Language,
                            accent = SkyBlueLight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (snapshot.rateLimitRemaining != null) {
                                "OpenSky credits remaining: ${snapshot.rateLimitRemaining}"
                            } else {
                                "Source: OpenSky Network REST API"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            modifier = Modifier.clickable { viewModel.refreshGlobalSnapshot() },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Fetch Global",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Nearby Aircraft
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = if (deviceLoc != null) "Nearby Aircraft" else "Active Airborne Traffic",
                        subtitle = if (deviceLoc != null) {
                            "Sorted by distance from your device"
                        } else {
                            "Enable location to sort by distance"
                        },
                        actionLabel = if (deviceLoc == null && !LocationHelper.hasLocationPermission(context)) "Locate" else "Map",
                        onActionClick = {
                            if (deviceLoc == null && !LocationHelper.hasLocationPermission(context)) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                onOpenLiveMap()
                            }
                        }
                    )
                    if (nearbyAircraft.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = if (isRefreshing) "Retrieving genuine ADS-B positions from OpenSky..."
                                    else "No aircraft positions loaded yet. Pull down to refresh.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        nearbyAircraft.forEach { (ac, distKm) ->
                            AircraftRowCard(
                                aircraft = ac,
                                altitudeUnit = prefs.altitudeUnit,
                                speedUnit = prefs.speedUnit,
                                metadata = metadataMap[ac.icao24.lowercase()],
                                distanceKm = distKm,
                                distanceUnit = prefs.distanceUnit,
                                isFavourite = ac.icao24.lowercase() in favIcaoSet,
                                onToggleFavourite = { viewModel.toggleFavouriteAircraft(ac) },
                                onClick = { onOpenAircraftDetail(ac.icao24) }
                            )
                        }
                    }
                }
            }

            // Browse by Aircraft Category (Widebody, Narrowbody, Cargo, Regional, Bizjet, Helicopter)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Aircraft Categories",
                        subtitle = "Filter live traffic by airframe class",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val cats = com.arafat.skytrace.data.model.AircraftCategory.entries.filter {
                            it != com.arafat.skytrace.data.model.AircraftCategory.ALL &&
                                it != com.arafat.skytrace.data.model.AircraftCategory.OTHER
                        }
                        items(cats, key = { it.name }) { cat ->
                            val count = snapshot.aircraft.count { ac ->
                                val m = metadataMap[ac.icao24.lowercase()]
                                val eff = m?.category?.takeIf { it != com.arafat.skytrace.data.model.AircraftCategory.OTHER }
                                    ?: com.arafat.skytrace.data.model.AircraftClassifier.classify(m?.icaoTypeCode, m?.model, m?.operatorName, ac.category)
                                eff == cat
                            }
                            val accent = com.arafat.skytrace.ui.components.AircraftIcons.accentFor(cat)
                            val iconRes = com.arafat.skytrace.ui.components.AircraftIcons.drawableFor(cat)
                            Card(
                                modifier = Modifier
                                    .width(164.dp)
                                    .clickable {
                                        viewModel.updateFilter { it.copy(category = cat) }
                                        onOpenLiveMap()
                                    },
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
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accent.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = androidx.compose.ui.res.painterResource(id = iconRes),
                                                contentDescription = cat.label,
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = cat.shortLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = cat.examples,
                                            style = MaterialTheme.typography.labelSmall,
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
            }

            // Featured Airports Carousel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Featured Airports",
                        subtitle = "Verified OurAirports hubs with live photos",
                        actionLabel = "Explore All",
                        onActionClick = onOpenAirports,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featuredAirports, key = { it.icao }) { airport ->
                            Card(
                                modifier = Modifier
                                    .width(210.dp)
                                    .clickable { onOpenAirportDetail(airport.icao) },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp)
                                    ) {
                                        AirportPhotoThumbnail(
                                            airport = airport,
                                            imageUrl = featuredPhotos[airport.icao] ?: airport.cachedImageUrl,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, DeepNavy.copy(alpha = 0.72f))
                                                    )
                                                )
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp),
                                            color = DeepNavy.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = airport.iata,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SkyBlueLight,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = airport.icao,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PureWhite.copy(alpha = 0.9f),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(8.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = airport.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = airport.displayLocation,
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
            }

            // Recent Aviation Activity
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Recent Activity",
                        subtitle = "Your saved items & latest feed status",
                        actionLabel = "Favourites",
                        onActionClick = { onOpenExplore(2) }
                    )
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ActivityRow(
                                icon = Icons.Rounded.Public,
                                tint = SkyBlue,
                                title = "Last OpenSky sync (${snapshot.status.label})",
                                subtitle = if (snapshot.fetchedAtMs > 0) {
                                    "${snapshot.aircraft.size} vectors · ${UnitFormatter.formatUtcTime(snapshot.fetchedAtMs)}"
                                } else {
                                    "Waiting for first OpenSky response"
                                }
                            )
                            ActivityRow(
                                icon = Icons.Rounded.Favorite,
                                tint = DelayedAmber,
                                title = "${favAircraft.size} tracked aircraft · ${favAirports.size} saved airports",
                                subtitle = if (favAircraft.isNotEmpty()) {
                                    "Latest saved: ${favAircraft.first().lastCallsign ?: favAircraft.first().icao24.uppercase()}"
                                } else {
                                    "Tap the heart icon on any aircraft or airport to track it"
                                }
                            )
                        }
                    }
                }
            }

            // Aviation Knowledge Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Aviation Briefing",
                        subtitle = "Essential radar & flight telemetry guides",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(AviationKnowledge.cards, key = { it.id }) { card ->
                            Card(
                                modifier = Modifier
                                    .width(248.dp)
                                    .clickable { selectedKnowledgeCard = card },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.MenuBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = card.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = card.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedKnowledgeCard?.let { card ->
        AlertDialog(
            onDismissRequest = { selectedKnowledgeCard = null },
            title = {
                Column {
                    Text(
                        text = card.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = card.title, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(card.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(card.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedKnowledgeCard = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActivityRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
