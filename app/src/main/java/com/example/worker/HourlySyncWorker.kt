package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ChlhlApplication

/**
 * Фоновый синхронизатор данных ЧЛХЛ раз в час.
 * Обновляет кэш Room и при включённых уведомлениях запускает проверку ближайших матчей любимых команд.
 */
class HourlySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ChlhlApplication ?: return Result.failure()
        val repository = app.container.leagueRepository
        val prefs = app.container.preferencesRepository.currentPreferences()
        if (!prefs.autoSyncHourly) {
            return Result.success()
        }
        val refreshed = repository.refreshAll(force = true)
        if (refreshed && (prefs.matchNotificationsEnabled || prefs.finishedMatchNotificationsEnabled)) {
            app.container.matchNotificationScheduler.runImmediateCheck()
        }
        return if (refreshed) Result.success() else Result.retry()
    }
}
