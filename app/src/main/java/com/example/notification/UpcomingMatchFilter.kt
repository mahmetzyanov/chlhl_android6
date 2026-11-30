package com.example.notification

import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import kotlin.math.max

/**
 * Чистая логика отбора предстоящих матчей любимых команд,
 * о которых нужно отправить push-уведомление в заданном временном окне.
 */
object UpcomingMatchFilter {

    fun notificationKey(match: HockeyMatch): String = "${match.id}@${match.startEpochMillis}"

    fun selectMatchesToNotify(
        matches: List<HockeyMatch>,
        favoriteTeamIds: Set<String>,
        alreadyNotifiedKeys: Set<String>,
        nowMillis: Long,
        leadTimeMinutes: Int
    ): List<HockeyMatch> {
        if (favoriteTeamIds.isEmpty() || matches.isEmpty()) return emptyList()
        val leadTimeMillis = max(1, leadTimeMinutes).toLong() * 60_000L
        val windowEndMillis = nowMillis + leadTimeMillis

        return matches
            .asSequence()
            .filter { match -> match.status == MatchStatus.UPCOMING }
            .filter { match ->
                match.homeTeamId in favoriteTeamIds || match.awayTeamId in favoriteTeamIds
            }
            .filter { match ->
                match.startEpochMillis > nowMillis && match.startEpochMillis <= windowEndMillis
            }
            .filter { match -> notificationKey(match) !in alreadyNotifiedKeys }
            .sortedBy { it.startEpochMillis }
            .toList()
    }

    fun formatLeadTimeRu(minutes: Int): String = when {
        minutes < 60 -> "$minutes мин"
        minutes == 60 -> "1 час"
        minutes % 60 == 0 -> {
            val hours = minutes / 60
            when {
                hours % 10 == 1 && hours % 100 != 11 -> "$hours час"
                hours % 10 in 2..4 && hours % 100 !in 12..14 -> "$hours часа"
                else -> "$hours часов"
            }
        }
        else -> {
            val hours = minutes / 60
            val remMin = minutes % 60
            "$hours ч $remMin мин"
        }
    }

    fun formatTimeUntilMatchRu(startEpochMillis: Long, nowMillis: Long): String {
        val diffMinutes = ((startEpochMillis - nowMillis) / 60_000L).toInt()
        return when {
            diffMinutes <= 1 -> "вот-вот"
            diffMinutes < 60 -> "через $diffMinutes мин"
            else -> {
                val hours = diffMinutes / 60
                val remMin = diffMinutes % 60
                if (remMin == 0) {
                    "через $hours ч"
                } else {
                    "через $hours ч $remMin мин"
                }
            }
        }
    }
}
