package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ChlhlApplication
import com.example.notification.UpcomingMatchFilter

/**
 * Периодический воркер WorkManager для проверки расписания предстоящих матчей
 * любимых команд и отправки локальных push-уведомлений перед началом игры.
 */
class UpcomingMatchNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ChlhlApplication ?: return Result.failure()
        val container = app.container
        val repository = container.leagueRepository
        val notificationHelper = container.matchNotificationHelper

        val prefs = container.preferencesRepository.currentPreferences()
        if (!prefs.matchNotificationsEnabled) {
            return Result.success()
        }
        if (!notificationHelper.hasNotificationPermission()) {
            return Result.success()
        }

        val favoriteTeamIds = repository.getFavoriteTeamIdsOnce()
        if (favoriteTeamIds.isEmpty()) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val isScheduleStale = prefs.lastSyncMillis <= 0L ||
            (now - prefs.lastSyncMillis) >= SCHEDULE_REFRESH_THRESHOLD_MILLIS
        if (isScheduleStale) {
            // Пробуем обновить расписание с сайта; при отсутствии сети используем кэш Room.
            runCatching { repository.syncMatchesOnly() }
        }

        val matches = repository.getAllMatchesOnce()
        val alreadyNotified = repository.getNotifiedMatchKeys()
        val dueMatches = UpcomingMatchFilter.selectMatchesToNotify(
            matches = matches,
            favoriteTeamIds = favoriteTeamIds,
            alreadyNotifiedKeys = alreadyNotified,
            nowMillis = System.currentTimeMillis(),
            leadTimeMinutes = prefs.notificationLeadMinutes
        )

        if (dueMatches.isNotEmpty()) {
            val sentKeys = mutableSetOf<String>()
            val notifyTime = System.currentTimeMillis()
            dueMatches.forEach { match ->
                val posted = notificationHelper.showUpcomingMatchNotification(
                    match = match,
                    favoriteTeamIds = favoriteTeamIds,
                    nowMillis = notifyTime
                )
                if (posted) {
                    sentKeys.add(UpcomingMatchFilter.notificationKey(match))
                }
            }
            if (sentKeys.isNotEmpty()) {
                val activeMatchIds = matches.map { it.id }.toSet()
                repository.markMatchesNotified(
                    newKeys = sentKeys,
                    activeMatchIds = activeMatchIds
                )
            }
        }

        return Result.success()
    }

    companion object {
        private const val SCHEDULE_REFRESH_THRESHOLD_MILLIS = 30L * 60L * 1000L
    }
}
