package com.arafat.skytrace

import android.app.Application
import android.content.Context
import com.arafat.skytrace.data.local.PreferencesManager
import com.arafat.skytrace.data.local.SkytraceDatabase
import com.arafat.skytrace.data.remote.NetworkModule
import com.arafat.skytrace.data.remote.OpenSkyTokenManager
import com.arafat.skytrace.data.repository.AircraftRepository
import com.arafat.skytrace.data.repository.AirportRepository
import com.arafat.skytrace.data.repository.FavouritesRepository
import com.arafat.skytrace.notifications.FlightNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import java.io.File

class AppContainer(context: Context) {
    val database: SkytraceDatabase = SkytraceDatabase.getInstance(context)
    val preferencesManager: PreferencesManager = PreferencesManager(context)
    private val tokenManager: OpenSkyTokenManager = OpenSkyTokenManager(
        authService = NetworkModule.openSkyAuth,
        preferencesManager = preferencesManager
    )
    val aircraftRepository: AircraftRepository = AircraftRepository(
        api = NetworkModule.openSkyApi,
        tokenManager = tokenManager,
        aircraftDao = database.aircraftDao(),
        preferencesManager = preferencesManager
    )
    val aircraftMetadataRepository: com.arafat.skytrace.data.repository.AircraftMetadataRepository =
        com.arafat.skytrace.data.repository.AircraftMetadataRepository(
            metadataDao = database.aircraftMetadataDao(),
            adsbDbApi = NetworkModule.adsbDbApi,
            hexDbApi = NetworkModule.hexDbApi,
            planespottersApi = NetworkModule.planespottersApi,
            wikipediaApi = NetworkModule.wikipediaApi
        )
    val airportRepository: AirportRepository = AirportRepository(
        context = context,
        airportDao = database.airportDao(),
        wikipediaApi = NetworkModule.wikipediaApi,
        nominatimApi = NetworkModule.nominatimApi
    )
    val favouritesRepository: FavouritesRepository = FavouritesRepository(
        favouritesDao = database.favouritesDao(),
        searchHistoryDao = database.searchHistoryDao()
    )
}

class SkytraceApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Configure osmdroid tile cache & user agent
        Configuration.getInstance().apply {
            load(this@SkytraceApp, getSharedPreferences("osmdroid_prefs", MODE_PRIVATE))
            userAgentValue = NetworkModule.USER_AGENT
            osmdroidBasePath = File(cacheDir, "osmdroid").apply { mkdirs() }
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles").apply { mkdirs() }
            expirationOverrideDuration = 1000L * 60 * 60 * 24 * 7
            tileDownloadThreads = 4.toShort()
            tileFileSystemThreads = 4.toShort()
            tileDownloadMaxQueueSize = 40.toShort()
        }

        FlightNotificationHelper.createChannel(this)
        container = AppContainer(this)

        appScope.launch {
            container.airportRepository.ensureSeeded()
            container.aircraftRepository.loadCachedSnapshot()
        }
    }
}
