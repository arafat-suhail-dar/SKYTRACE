package com.arafat.skytrace.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arafat.skytrace.BuildConfig
import com.arafat.skytrace.data.model.AltitudeUnit
import com.arafat.skytrace.data.model.DistanceUnit
import com.arafat.skytrace.data.model.MapScope
import com.arafat.skytrace.data.model.RefreshInterval
import com.arafat.skytrace.data.model.SpeedUnit
import com.arafat.skytrace.data.model.ThemeMode
import com.arafat.skytrace.notifications.FlightNotificationHelper
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.components.SkytraceLogoMark
import com.arafat.skytrace.ui.theme.LiveEmerald
import com.arafat.skytrace.ui.theme.OfflineCoral
import com.arafat.skytrace.ui.theme.SkyBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()

    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setNotificationsEnabled(true)
            feedbackMessage = "Notifications enabled."
        } else {
            viewModel.setNotificationsEnabled(false)
            feedbackMessage = "Notification permission denied."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 42.dp, start = 18.dp, end = 18.dp, bottom = 14.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(
                text = "Appearance, aviation units, refresh & OpenSky preferences",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!feedbackMessage.isNullOrBlank()) {
                item {
                    Text(
                        text = feedbackMessage!!,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Appearance
            item {
                SettingsSectionCard(title = "Appearance", icon = Icons.Rounded.Palette) {
                    Text("Theme mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            // Units
            item {
                SettingsSectionCard(title = "Aviation Units", icon = Icons.Rounded.Speed) {
                    Text("Altitude", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AltitudeUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = prefs.altitudeUnit == unit,
                                onClick = { viewModel.setAltitudeUnit(unit) },
                                label = { Text("${unit.label} (${unit.symbol})") }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Speed", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeedUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = prefs.speedUnit == unit,
                                onClick = { viewModel.setSpeedUnit(unit) },
                                label = { Text(unit.symbol) }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Distance", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DistanceUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = prefs.distanceUnit == unit,
                                onClick = { viewModel.setDistanceUnit(unit) },
                                label = { Text("${unit.label} (${unit.symbol})") }
                            )
                        }
                    }
                }
            }

            // Refresh Preferences
            item {
                SettingsSectionCard(title = "Refresh & Data Scope", icon = Icons.Rounded.Refresh) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-refresh live traffic", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Respects OpenSky rate-limit backoff", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.autoRefresh, onCheckedChange = { viewModel.setAutoRefresh(it) })
                    }
                    Text("Refresh interval", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RefreshInterval.entries.forEach { interval ->
                            FilterChip(
                                selected = prefs.refreshInterval == interval,
                                onClick = { viewModel.setRefreshInterval(interval) },
                                label = { Text(interval.label) }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Default scope", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MapScope.entries.forEach { scopeMode ->
                            FilterChip(
                                selected = prefs.defaultMapScope == scopeMode,
                                onClick = { viewModel.setDefaultMapScope(scopeMode) },
                                label = { Text(scopeMode.label) }
                            )
                        }
                    }
                    Text(
                        text = prefs.defaultMapScope.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Notifications
            item {
                SettingsSectionCard(title = "Notifications", icon = Icons.Rounded.Notifications) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Flight & aircraft alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Background checks every 15 min for saved aircraft", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !FlightNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setNotificationsEnabled(enable)
                                }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Airborne / ground status changes", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = prefs.alertFavouriteStatusChange,
                            enabled = prefs.notificationsEnabled,
                            onCheckedChange = { viewModel.setAlertFavouriteStatusChange(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notify when OpenSky feed is delayed", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = prefs.alertDataOffline,
                            enabled = prefs.notificationsEnabled,
                            onCheckedChange = { viewModel.setAlertDataOffline(it) }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !FlightNotificationHelper.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                FlightNotificationHelper.postNotification(
                                    context = context,
                                    id = 7777,
                                    title = "SKYTRACE Test Alert",
                                    message = "Flight notifications are working. Saved aircraft status changes will appear here."
                                )
                                feedbackMessage = "Test notification sent."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Test Notification")
                    }
                }
            }

            // OpenSky Account (optional OAuth2)
            item {
                SettingsSectionCard(title = "OpenSky Network API", icon = Icons.Rounded.Key) {
                    Text(
                        text = if (prefs.hasOpenSkyCredentials) "Mode: Authenticated OAuth2 Client" else "Mode: Anonymous (400 credits/day per IP)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (prefs.hasOpenSkyCredentials) LiveEmerald else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Credits remaining: ${snapshot.rateLimitRemaining ?: prefs.lastRateLimitRemaining ?: "Unknown"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "OpenSky OAuth2 credentials are optional and stored strictly on this device — never committed to source control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showCredentialsDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (prefs.hasOpenSkyCredentials) "Update Keys" else "Add OAuth2 Keys")
                        }
                        if (prefs.hasOpenSkyCredentials) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.clearOpenSkyCredentials()
                                    feedbackMessage = "OpenSky credentials cleared."
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear", color = OfflineCoral)
                            }
                        }
                    }
                }
            }

            // Cache & Info Links
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column {
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            title = "Clear Aircraft Cache",
                            subtitle = "Removes locally cached OpenSky snapshot",
                            onClick = {
                                viewModel.clearAircraftCache()
                                feedbackMessage = "Cached aircraft snapshot cleared."
                            }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "Privacy Information",
                            subtitle = "How location, searches & credentials are handled",
                            onClick = { showPrivacyDialog = true }
                        )
                        HorizontalDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = "About SKYTRACE",
                            subtitle = "Version ${BuildConfig.VERSION_NAME} · The World Above, Live.",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showCredentialsDialog) {
        var clientId by remember { mutableStateOf(prefs.openSkyClientId) }
        var clientSecret by remember { mutableStateOf(prefs.openSkyClientSecret) }
        AlertDialog(
            onDismissRequest = { showCredentialsDialog = false },
            title = { Text("OpenSky OAuth2 Credentials") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Create an API client on your OpenSky Network account page. These keys stay only in app-private storage on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = clientId,
                        onValueChange = { clientId = it },
                        label = { Text("Client ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = clientSecret,
                        onValueChange = { clientSecret = it },
                        label = { Text("Client Secret") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveOpenSkyCredentials(clientId, clientSecret)
                        showCredentialsDialog = false
                        feedbackMessage = "OpenSky credentials saved locally."
                    },
                    enabled = clientId.isNotBlank() && clientSecret.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCredentialsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Information") },
            text = {
                Text(
                    "• Location is optional and only used locally on your device to center the map and sort nearby aircraft.\n\n" +
                        "• Favourites, search history, and unit preferences are stored locally in Room & DataStore.\n\n" +
                        "• Optional OpenSky OAuth2 credentials are excluded from Android cloud backup and never sent anywhere except auth.opensky-network.org.\n\n" +
                        "• SKYTRACE collects no analytics, advertising identifiers, or personal tracking data.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Done") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkytraceLogoMark(size = 36.dp)
                    Column {
                        Text("SKYTRACE", fontWeight = FontWeight.ExtraBold)
                        Text(
                            "The World Above, Live.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyBlue
                        )
                    }
                }
            },
            text = {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (com.arafat.skytrace)\n\n" +
                        "Data Sources & Attribution:\n" +
                        "• Live aircraft positions: OpenSky Network (opensky-network.org)\n" +
                        "• Aircraft models & routes: ADSBdb & HexDB\n" +
                        "• Aircraft photographs: Planespotters.net\n" +
                        "• Airports & runways: OurAirports public-domain dataset\n" +
                        "• Map tiles & geocoding: Esri Canvas & World Imagery, OpenStreetMap, OpenTopoMap\n" +
                        "• Airport photos & summaries: Wikimedia / Wikipedia REST API\n\n" +
                        "No fabricated aircraft positions or statistics are ever displayed.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
