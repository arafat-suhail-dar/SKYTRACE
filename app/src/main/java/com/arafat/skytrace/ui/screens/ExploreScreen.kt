package com.arafat.skytrace.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.AirborneGroundSplitBar
import com.arafat.skytrace.ui.components.AircraftRowCard
import com.arafat.skytrace.ui.components.AviationEmptyState
import com.arafat.skytrace.ui.components.LiveStatusPill
import com.arafat.skytrace.ui.components.StatMetricCard
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.DelayedAmber
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.UnitFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: MainViewModel,
    initialTab: Int = 0,
    onOpenAircraftDetail: (String) -> Unit,
    onOpenAirportDetail: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }

    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val metadataMap by viewModel.metadataMap.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val favAircraft by viewModel.favouriteAircraft.collectAsStateWithLifecycle()
    val favAirports by viewModel.favouriteAirports.collectAsStateWithLifecycle()
    val history by viewModel.aircraftSearchHistory.collectAsStateWithLifecycle()
    val favIcaoSet = remember(favAircraft) { favAircraft.map { it.icao24.lowercase() }.toSet() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(com.arafat.skytrace.data.model.AircraftCategory.ALL) }
    var searchResults by remember { mutableStateOf<List<AircraftState>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchNotice by remember { mutableStateOf<String?>(null) }

    fun filterAircraftLocal(qRaw: String, cat: com.arafat.skytrace.data.model.AircraftCategory): List<AircraftState> {
        val q = qRaw.trim().lowercase()
        val f = com.arafat.skytrace.data.model.AircraftFilter(
            category = cat,
            queryText = q
        )
        return snapshot.aircraft.filter { ac ->
            f.matches(ac, metadataMap[ac.icao24.lowercase()])
        }.take(150)
    }

    fun runSearch(rawQuery: String, recordHistory: Boolean = true) {
        val q = rawQuery.trim()
        searchQuery = q
        searchNotice = null
        if (q.isEmpty() && selectedCategory == com.arafat.skytrace.data.model.AircraftCategory.ALL) {
            searchResults = emptyList()
            return
        }
        scope.launch {
            isSearching = true
            if (recordHistory && q.isNotEmpty()) {
                viewModel.container.favouritesRepository.addSearchHistory(q, "AIRCRAFT")
            }
            val local = filterAircraftLocal(q, selectedCategory)
            val isHexIcao = q.matches(Regex("^[a-fA-F0-9]{6}$"))
            if (isHexIcao) {
                val remote = viewModel.container.aircraftRepository.fetchSingleAircraft(q)
                remote.onSuccess { found ->
                    if (found != null) {
                        viewModel.enrichAircraft(found, includePhoto = true)
                        searchResults = (listOf(found) + local).distinctBy { it.icao24.lowercase() }
                        searchNotice = "Matched live OpenSky state for ICAO24 ${q.uppercase()}."
                    } else {
                        searchResults = local
                        if (local.isEmpty()) {
                            searchNotice = "No live signal currently reported for ICAO24 ${q.uppercase()}."
                        }
                    }
                }.onFailure {
                    searchResults = local
                    searchNotice = "OpenSky live lookup unavailable — showing cached matches."
                }
            } else {
                searchResults = local
                if (local.isNotEmpty()) {
                    viewModel.enrichVisibleBatch(local, limit = 12)
                }
            }
            isSearching = false
        }
    }

    // Live filter as user types or selects category
    LaunchedEffect(searchQuery, selectedCategory, snapshot.aircraft, metadataMap) {
        if (searchQuery.isBlank() && selectedCategory == com.arafat.skytrace.data.model.AircraftCategory.ALL) {
            searchResults = emptyList()
        } else {
            val q = searchQuery.trim()
            if (searchResults.isEmpty() || !q.matches(Regex("^[a-fA-F0-9]{6}$"))) {
                searchResults = filterAircraftLocal(q, selectedCategory)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 42.dp, start = 18.dp, end = 18.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                LiveStatusPill(status = snapshot.status, compact = true)
            }
            Text(
                text = "Search aircraft, inspect real statistics & manage favourites",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Search") },
                icon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Statistics") },
                icon = { Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Favourites") },
                icon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (selectedTab) {
            // TAB 0: AIRCRAFT SEARCH
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Callsign, A320, B777, Airline, Reg or ICAO24") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (isSearching) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = {
                                        searchQuery = ""
                                        searchNotice = null
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch(searchQuery) }),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.arafat.skytrace.data.model.AircraftCategory.entries.forEach { cat ->
                                androidx.compose.material3.FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat.shortLabel) },
                                    leadingIcon = if (cat != com.arafat.skytrace.data.model.AircraftCategory.ALL &&
                                        cat != com.arafat.skytrace.data.model.AircraftCategory.OTHER
                                    ) {
                                        {
                                            Icon(
                                                painter = androidx.compose.ui.res.painterResource(
                                                    id = com.arafat.skytrace.ui.components.AircraftIcons.drawableFor(cat)
                                                ),
                                                contentDescription = null,
                                                tint = com.arafat.skytrace.ui.components.AircraftIcons.accentFor(cat),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }
                    }

                    if (!searchNotice.isNullOrBlank()) {
                        item {
                            Text(
                                text = searchNotice!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (searchQuery.isBlank() && selectedCategory == com.arafat.skytrace.data.model.AircraftCategory.ALL && history.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Recent Searches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            viewModel.container.favouritesRepository.clearSearchHistory("AIRCRAFT")
                                        }
                                    }) {
                                        Text("Clear")
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    history.forEach { entry ->
                                        Surface(
                                            modifier = Modifier.clickable { runSearch(entry.query, recordHistory = true) },
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = entry.query,
                                                style = MaterialTheme.typography.labelLarge,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (searchQuery.isBlank() && selectedCategory == com.arafat.skytrace.data.model.AircraftCategory.ALL) {
                        item {
                            AviationEmptyState(
                                icon = Icons.Rounded.AirplanemodeActive,
                                title = "Search Live Airspace",
                                description = "Search by callsign, aircraft type (Airbus A320, Boeing 777), registration, airline, or tap any category chip above."
                            )
                        }
                    } else if (searchResults.isEmpty() && !isSearching) {
                        item {
                            AviationEmptyState(
                                icon = Icons.Rounded.Search,
                                title = "No Matching Aircraft",
                                description = "Try clearing the category filter, searching an exact 6-hex ICAO24 address, or fetching a Global snapshot.",
                                actionLabel = "Fetch Global",
                                onAction = { viewModel.refreshGlobalSnapshot() }
                            )
                        }
                    } else {
                        items(searchResults, key = { it.icao24 }) { ac ->
                            AircraftRowCard(
                                aircraft = ac,
                                altitudeUnit = prefs.altitudeUnit,
                                speedUnit = prefs.speedUnit,
                                metadata = metadataMap[ac.icao24.lowercase()],
                                isFavourite = ac.icao24.lowercase() in favIcaoSet,
                                onToggleFavourite = { viewModel.toggleFavouriteAircraft(ac) },
                                onClick = {
                                    scope.launch {
                                        if (searchQuery.isNotBlank()) {
                                            viewModel.container.favouritesRepository.addSearchHistory(searchQuery, "AIRCRAFT")
                                        }
                                    }
                                    onOpenAircraftDetail(ac.icao24)
                                }
                            )
                        }
                    }
                }
            }

            // TAB 1: REAL AVIATION STATISTICS
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dataset Scope", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    LiveStatusPill(status = stats.dataStatus, compact = true)
                                }
                                Text(
                                    text = stats.scopeDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Timestamp: ${UnitFormatter.formatUtcTime(stats.snapshotTimeMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "All metrics below are computed directly from retrieved OpenSky state vectors.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    if (stats.totalVisible == 0) {
                        item {
                            AviationEmptyState(
                                icon = Icons.Rounded.BarChart,
                                title = "No Dataset Loaded",
                                description = "Refresh live OpenSky data to view real aircraft counts, country breakdown, and altitude distribution.",
                                actionLabel = "Load Global Snapshot",
                                onAction = { viewModel.refreshGlobalSnapshot() }
                            )
                        }
                    } else {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricCard(
                                    label = "Total Visible",
                                    value = stats.totalVisible.toString(),
                                    icon = Icons.Rounded.AirplanemodeActive,
                                    accent = SkyBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                StatMetricCard(
                                    label = "Countries",
                                    value = stats.countriesCount.toString(),
                                    icon = Icons.Rounded.LocalAirport,
                                    accent = LiveEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatMetricCard(
                                    label = "Avg Altitude",
                                    value = UnitFormatter.formatAltitude(stats.averageAltitudeM, prefs.altitudeUnit),
                                    icon = Icons.Rounded.Terrain,
                                    accent = SkyBlueLight,
                                    modifier = Modifier.weight(1f)
                                )
                                StatMetricCard(
                                    label = "Peak Speed",
                                    value = UnitFormatter.formatSpeed(stats.maxSpeedMs, prefs.speedUnit),
                                    icon = Icons.Rounded.Speed,
                                    accent = DelayedAmber,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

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
                                    Text("Airborne vs On Ground", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    AirborneGroundSplitBar(airborne = stats.airborneCount, ground = stats.groundCount)
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Altitude Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val maxVal = stats.altitudeBands.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                                    stats.altitudeBands.forEach { (label, count) ->
                                        HorizontalMetricBar(label = label, value = count, max = maxVal, barColor = SkyBlue)
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Top Origin Countries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val maxVal = stats.topCountries.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                                    stats.topCountries.forEach { (country, count) ->
                                        HorizontalMetricBar(label = country, value = count, max = maxVal, barColor = LiveEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: FAVOURITES
            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Saved Aircraft (${favAircraft.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (favAircraft.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "No saved aircraft yet. Tap the heart icon on any flight to track it here and enable status alerts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(favAircraft, key = { "ac_${it.icao24}" }) { fav ->
                            val live = snapshot.aircraft.firstOrNull { it.icao24.equals(fav.icao24, true) }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAircraftDetail(fav.icao24) },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = live?.displayCallsign ?: fav.lastCallsign ?: fav.icao24.uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${fav.icao24.uppercase()} · ${fav.originCountry}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (live != null) {
                                                if (live.onGround) "Live: On ground" else "Live: ${UnitFormatter.formatAltitude(live.effectiveAltitudeM, prefs.altitudeUnit)}"
                                            } else {
                                                "Not in current viewport"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (live != null) LiveEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.setFavouriteAircraftNotify(fav.icao24, !fav.notifyOnUpdate) }) {
                                        Icon(
                                            imageVector = if (fav.notifyOnUpdate) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                            contentDescription = "Toggle alert",
                                            tint = if (fav.notifyOnUpdate) SkyBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeFavouriteAircraft(fav.icao24) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OfflineCoral)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Saved Airports (${favAirports.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (favAirports.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "No saved airports yet. Visit the Airports tab to bookmark hubs and access runway data quickly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(favAirports, key = { "ap_${it.icao}" }) { fav ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAirportDetail(fav.icao) },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = DeepNavy,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = fav.iata,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SkyBlueLight,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fav.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${fav.icao} · ${listOf(fav.city, fav.countryName).filter { it.isNotBlank() }.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeFavouriteAirport(fav.icao) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = OfflineCoral)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalMetricBar(
    label: String,
    value: Int,
    max: Int,
    barColor: androidx.compose.ui.graphics.Color
) {
    val fraction = (value.toFloat() / max.coerceAtLeast(1).toFloat()).coerceIn(0.02f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }
    }
}
