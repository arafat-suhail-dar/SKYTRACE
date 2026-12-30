package com.arafat.skytrace.ui.screens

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arafat.skytrace.data.model.Airport
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.AirportPhotoThumbnail
import com.arafat.skytrace.ui.components.AviationEmptyState
import com.arafat.skytrace.ui.theme.DeepNavy
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.SkyBlueLight
import com.arafat.skytrace.util.UnitFormatter
import kotlinx.coroutines.launch

private val CONTINENT_FILTERS = listOf(
    "ALL" to "All",
    "AS" to "Asia",
    "EU" to "Europe",
    "NA" to "N. America",
    "SA" to "S. America",
    "AF" to "Africa",
    "OC" to "Oceania"
)

@Composable
fun AirportsScreen(
    viewModel: MainViewModel,
    onOpenAirportDetail: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val favAirports by viewModel.favouriteAirports.collectAsStateWithLifecycle()
    val favIcaoSet = remember(favAirports) { favAirports.map { it.icao }.toSet() }

    var query by rememberSaveable { mutableStateOf("") }
    var selectedContinent by rememberSaveable { mutableStateOf("ALL") }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }

    var airports by remember { mutableStateOf<List<Airport>>(emptyList()) }
    var runwayCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var photoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, selectedContinent, favouritesOnly, favIcaoSet) {
        val loaded = viewModel.container.airportRepository.searchAirports(query, selectedContinent)
        airports = if (favouritesOnly) loaded.filter { it.icao in favIcaoSet } else loaded
        if (runwayCounts.isEmpty()) {
            runwayCounts = viewModel.container.airportRepository.getRunwayCounts()
        }
    }

    // Lazily fetch real Wikipedia photos for visible top airports
    LaunchedEffect(airports) {
        airports.take(16).forEach { ap ->
            if (!ap.cachedImageUrl.isNullOrBlank()) {
                photoUrls = photoUrls + (ap.icao to ap.cachedImageUrl)
            } else if (!photoUrls.containsKey(ap.icao)) {
                launch {
                    val (url, _) = viewModel.container.airportRepository.fetchAndCacheAirportPhoto(ap)
                    if (!url.isNullOrBlank()) {
                        photoUrls = photoUrls + (ap.icao to url)
                    }
                }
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
                .padding(top = 42.dp, start = 18.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Airports", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "OurAirports public-domain directory · ${airports.size} shown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    enabled = !isSyncing,
                    onClick = {
                        scope.launch {
                            isSyncing = true
                            syncStatus = "Syncing latest OurAirports dataset..."
                            val res = viewModel.container.airportRepository.syncFromOurAirports()
                            res.onSuccess { count ->
                                syncStatus = "Synced $count airports from OurAirports."
                                airports = viewModel.container.airportRepository.searchAirports(query, selectedContinent)
                                runwayCounts = viewModel.container.airportRepository.getRunwayCounts()
                            }.onFailure { err ->
                                syncStatus = "Sync failed: ${err.message}"
                            }
                            isSyncing = false
                        }
                    }
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.CloudSync, contentDescription = "Sync OurAirports")
                    }
                }
            }

            if (!syncStatus.isNullOrBlank()) {
                Text(
                    text = syncStatus!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, city, country, IATA or ICAO...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = favouritesOnly,
                        onClick = { favouritesOnly = !favouritesOnly },
                        label = { Text("Saved") },
                        leadingIcon = {
                            Icon(
                                if (favouritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                items(CONTINENT_FILTERS) { (code, label) ->
                    FilterChip(
                        selected = selectedContinent == code,
                        onClick = { selectedContinent = code },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (airports.isEmpty()) {
            AviationEmptyState(
                icon = Icons.Rounded.LocalAirport,
                title = if (favouritesOnly) "No Saved Airports" else "No Airports Found",
                description = if (favouritesOnly) {
                    "Tap the heart icon on any airport to save it for quick access."
                } else {
                    "Try searching a different city, country, IATA, or ICAO code."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(airports, key = { it.icao }) { airport ->
                    val isFav = airport.icao in favIcaoSet
                    val rwyCount = runwayCounts[airport.icao] ?: 0
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAirportDetail(airport.icao) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                AirportPhotoThumbnail(
                                    airport = airport,
                                    imageUrl = photoUrls[airport.icao] ?: airport.cachedImageUrl,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(4.dp),
                                    color = DeepNavy.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = airport.iata,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyBlueLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = airport.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = airport.displayLocation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = airport.icao,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "$rwyCount ${if (rwyCount == 1) "runway" else "runways"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = UnitFormatter.formatElevation(airport.elevationFt, prefs.altitudeUnit),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(onClick = { viewModel.toggleFavouriteAirport(airport) }) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Save airport",
                                    tint = if (isFav) OfflineCoral else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
