package com.arafat.skytrace.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arafat.skytrace.SkytraceApp
import java.util.concurrent.TimeUnit

class FlightAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SkytraceApp ?: return Result.success()
        val prefs = app.container.preferencesManager.current()
        if (!prefs.notificationsEnabled) return Result.success()

        val tracked = app.container.database.favouritesDao()
            .getFavouriteAircraft()
            .filter { it.notifyOnUpdate }
        if (tracked.isEmpty()) return Result.success()

        val result = app.container.aircraftRepository.fetchMultipleAircraft(tracked.map { it.icao24 })
        result.onSuccess { liveList ->
            val byIcao = liveList.associateBy { it.icao24.lowercase() }
            val favDao = app.container.database.favouritesDao()
            for (fav in tracked) {
                val live = byIcao[fav.icao24.lowercase()] ?: continue
                val prevGround = fav.lastOnGround
                if (prefs.alertFavouriteStatusChange && prevGround != null && prevGround != live.onGround) {
                    val statusText = if (live.onGround) "landed / now on ground" else "now airborne"
                    FlightNotificationHelper.postNotification(
                        context = applicationContext,
                        id = live.icao24.hashCode(),
                        title = "${live.displayCallsign} · Status Update",
                        message = "Tracked aircraft ${live.displayCallsign} (${live.icao24.uppercase()}) is $statusText."
                    )
                }
                favDao.updateAircraftLastState(fav.icao24, live.onGround, live.callsign)
            }
        }.onFailure { err ->
            if (prefs.alertDataOffline) {
                FlightNotificationHelper.postNotification(
                    context = applicationContext,
                    id = 9001,
                    title = "SKYTRACE Data Delayed",
                    message = err.message ?: "Unable to check tracked aircraft via OpenSky Network."
                )
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "skytrace_favourite_flight_monitor"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<FlightAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
