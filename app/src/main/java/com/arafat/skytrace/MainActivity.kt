package com.arafat.skytrace

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.arafat.skytrace.data.model.BoundingBox
import com.arafat.skytrace.ui.MainViewModel
import com.arafat.skytrace.ui.navigation.SkytraceRoutes
import com.arafat.skytrace.ui.navigation.SkytraceTab
import com.arafat.skytrace.ui.screens.AircraftDetailScreen
import com.arafat.skytrace.ui.screens.AirportDetailScreen
import com.arafat.skytrace.ui.screens.AirportsScreen
import com.arafat.skytrace.ui.screens.ExploreScreen
import com.arafat.skytrace.ui.screens.HomeScreen
import com.arafat.skytrace.ui.screens.LiveMapScreen
import com.arafat.skytrace.ui.screens.SettingsScreen
import com.arafat.skytrace.ui.theme.SkyBlue
import com.arafat.skytrace.ui.theme.SkytraceTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            SkytraceTheme(themeMode = prefs.themeMode) {
                SkytraceRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SkytraceRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var exploreInitialTab by remember { mutableIntStateOf(0) }

    val showBottomBar = SkytraceTab.all.any { it.route == currentRoute }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    SkytraceTab.all.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SkyBlue,
                                selectedTextColor = SkyBlue,
                                indicatorColor = SkyBlue.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
        ) {
            NavHost(
                navController = navController,
                startDestination = SkytraceTab.Home.route
            ) {
                composable(SkytraceTab.Home.route) {
                    HomeScreen(
                        viewModel = viewModel,
                        onOpenLiveMap = { navigateToTab(SkytraceTab.LiveMap.route) },
                        onOpenExplore = { tabIdx ->
                            exploreInitialTab = tabIdx
                            navigateToTab(SkytraceTab.Explore.route)
                        },
                        onOpenAirports = { navigateToTab(SkytraceTab.Airports.route) },
                        onOpenAircraftDetail = { icao24 ->
                            navController.navigate(SkytraceRoutes.aircraftDetail(icao24))
                        },
                        onOpenAirportDetail = { icao ->
                            navController.navigate(SkytraceRoutes.airportDetail(icao))
                        }
                    )
                }

                composable(SkytraceTab.LiveMap.route) {
                    LiveMapScreen(
                        viewModel = viewModel,
                        onOpenAircraftDetail = { icao24 ->
                            navController.navigate(SkytraceRoutes.aircraftDetail(icao24))
                        },
                        onOpenAirportDetail = { icao ->
                            navController.navigate(SkytraceRoutes.airportDetail(icao))
                        }
                    )
                }

                composable(SkytraceTab.Explore.route) {
                    ExploreScreen(
                        viewModel = viewModel,
                        initialTab = exploreInitialTab,
                        onOpenAircraftDetail = { icao24 ->
                            navController.navigate(SkytraceRoutes.aircraftDetail(icao24))
                        },
                        onOpenAirportDetail = { icao ->
                            navController.navigate(SkytraceRoutes.airportDetail(icao))
                        }
                    )
                }

                composable(SkytraceTab.Airports.route) {
                    AirportsScreen(
                        viewModel = viewModel,
                        onOpenAirportDetail = { icao ->
                            navController.navigate(SkytraceRoutes.airportDetail(icao))
                        }
                    )
                }

                composable(SkytraceTab.Settings.route) {
                    SettingsScreen(viewModel = viewModel)
                }

                composable(
                    route = SkytraceRoutes.AIRCRAFT_DETAIL,
                    arguments = listOf(navArgument("icao24") { type = NavType.StringType })
                ) { entry ->
                    val icao24 = entry.arguments?.getString("icao24") ?: return@composable
                    AircraftDetailScreen(
                        icao24 = icao24,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onShowOnLiveMap = { lat, lon, id ->
                            viewModel.focusMapOn(lat, lon, zoom = 8.5, icao24 = id)
                            navigateToTab(SkytraceTab.LiveMap.route)
                        }
                    )
                }

                composable(
                    route = SkytraceRoutes.AIRPORT_DETAIL,
                    arguments = listOf(navArgument("icao") { type = NavType.StringType })
                ) { entry ->
                    val icao = entry.arguments?.getString("icao") ?: return@composable
                    AirportDetailScreen(
                        icao = icao,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onShowTrafficOnMap = { lat, lon, name ->
                            viewModel.focusMapOn(lat, lon, zoom = 8.2)
                            viewModel.refreshAircraft(
                                boundingBox = BoundingBox.around(lat, lon, 5.0, 7.0),
                                scopeLabel = "Around $name"
                            )
                            navigateToTab(SkytraceTab.LiveMap.route)
                        }
                    )
                }
            }
        }
    }
}
