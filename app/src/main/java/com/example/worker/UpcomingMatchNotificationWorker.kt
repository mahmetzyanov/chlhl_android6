package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ChlhlApplication
import com.example.notification.UpcomingMatchFilter

/**
 * Периодический воркер WorkManager для проверки расписания и результатов матчей
 * любимых команд: отправляет напоминания перед началом игры и итоговый счёт сразу после завершения.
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
        val upcomingEnabled = prefs.matchNotificationsEnabled
        val finishedEnabled = prefs.finishedMatchNotificationsEnabled
        if (!upcomingEnabled && !finishedEnabled) {
            return Result.success()
        }
        if (!notificationHelper.hasNotificationPermission()) {
            return Result.success()
        }

        val favoriteTeamIds = repository.getFavoriteTeamIdsOnce()
        if (favoriteTeamIds.isEmpty()) {
            return Result.success()
        }

        // Снимок матчей до синхронизации нужен для точного определения перехода в FINISHED
        val previousMatches = repository.getAllMatchesOnce()

        val now = System.currentTimeMillis()
        val isScheduleStale = prefs.lastSyncMillis <= 0L ||
            (now - prefs.lastSyncMillis) >= SCHEDULE_REFRESH_THRESHOLD_MILLIS
        val shouldCheckActiveGame = finishedEnabled &&
            UpcomingMatchFilter.hasPotentiallyFinishingFavoriteMatch(
                matches = previousMatches,
                favoriteTeamIds = favoriteTeamIds,
                nowMillis = now
            )

        if (isScheduleStale || shouldCheckActiveGame) {
            // Пробуем обновить расписание и результаты с сайта; при отсутствии сети используем кэш Room.
            runCatching { repository.syncMatchesOnly() }
        }

        val currentMatches = repository.getAllMatchesOnce()
        val activeMatchIds = currentMatches.map { it.id }.toSet()

        // 1. Уведомления о предстоящих матчах любимых команд
        if (upcomingEnabled) {
            val alreadyNotified = repository.getNotifiedMatchKeys()
            val dueMatches = UpcomingMatchFilter.selectMatchesToNotify(
                matches = currentMatches,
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
                    repository.markMatchesNotified(
                        newKeys = sentKeys,
                        activeMatchIds = activeMatchIds
                    )
                }
            }
        }

        // 2. Уведомления с итоговым счётом сразу после завершения матча любимой команды
        if (finishedEnabled) {
            val alreadyNotifiedFinished = repository.getNotifiedFinishedMatchKeys()
            val baselineMillis = repository.getFinishedNotificationsBaselineMillis()
            val newlyFinished = UpcomingMatchFilter.selectFinishedMatchesToNotify(
                previousMatches = previousMatches,
                currentMatches = currentMatches,
                favoriteTeamIds = favoriteTeamIds,
                alreadyNotifiedFinishedKeys = alreadyNotifiedFinished,
                baselineMillis = baselineMillis,
                nowMillis = System.currentTimeMillis()
            )

            if (newlyFinished.isNotEmpty()) {
                val sentFinishedKeys = mutableSetOf<String>()
                newlyFinished.forEach { match ->
                    val posted = notificationHelper.showFinishedMatchResultNotification(
                        match = match,
                        favoriteTeamIds = favoriteTeamIds
                    )
                    if (posted) {
                        sentFinishedKeys.add(UpcomingMatchFilter.finishedNotificationKey(match))
                    }
                }
                if (sentFinishedKeys.isNotEmpty()) {
                    repository.markFinishedMatchesNotified(
                        newKeys = sentFinishedKeys,
                        activeMatchIds = activeMatchIds
                    )
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val SCHEDULE_REFRESH_THRESHOLD_MILLIS = 30L * 60L * 1000L
    }
}
