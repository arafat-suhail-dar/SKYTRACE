package com.arafat.skytrace.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalAirport
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalAirport
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class SkytraceTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    data object Home : SkytraceTab("home", "Home", Icons.Outlined.Home, Icons.Rounded.Home)
    data object LiveMap : SkytraceTab("map", "Live Map", Icons.Outlined.Public, Icons.Rounded.Public)
    data object Explore : SkytraceTab("explore", "Explore", Icons.Outlined.Explore, Icons.Rounded.Explore)
    data object Airports : SkytraceTab("airports", "Airports", Icons.Outlined.LocalAirport, Icons.Rounded.LocalAirport)
    data object Settings : SkytraceTab("settings", "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings)

    companion object {
        val all = listOf(Home, LiveMap, Explore, Airports, Settings)
    }
}

object SkytraceRoutes {
    const val AIRCRAFT_DETAIL = "aircraft/{icao24}"
    const val AIRPORT_DETAIL = "airport/{icao}"

    fun aircraftDetail(icao24: String): String = "aircraft/${icao24.lowercase()}"
    fun airportDetail(icao: String): String = "airport/${icao.uppercase()}"
}
