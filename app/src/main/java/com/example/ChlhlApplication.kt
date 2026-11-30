package com.example

import android.app.Application
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ChlhlApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.matchNotificationHelper.ensureChannelCreated()
        appScope.launch {
            container.preferencesRepository.preferencesFlow
                .map { it.autoSyncHourly }
                .distinctUntilChanged()
                .collect { enabled ->
                    container.syncScheduler.updateSchedule(enabled)
                }
        }
        appScope.launch {
            container.preferencesRepository.preferencesFlow
                .map {
                    (it.matchNotificationsEnabled || it.finishedMatchNotificationsEnabled) to
                        it.notificationCheckIntervalMinutes
                }
                .distinctUntilChanged()
                .collect { (enabled, intervalMinutes) ->
                    container.matchNotificationScheduler.updateSchedule(
                        enabled = enabled,
                        intervalMinutes = intervalMinutes
                    )
                }
        }
    }
}
