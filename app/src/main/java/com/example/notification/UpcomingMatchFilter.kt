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

    /**
     * Ключ дедупликации для завершённого матча: включает идентификатор и итоговый счёт,
     * чтобы не дублировать уведомление, но корректно реагировать при исправлении счёта.
     */
    fun finishedNotificationKey(match: HockeyMatch): String =
        "${match.id}@${match.homeScore ?: -1}:${match.awayScore ?: -1}"

    /**
     * Проверяет, есть ли у избранных команд матч в статусе LIVE или стартовавший недавно,
     * который мог только что завершиться (повод принудительно обновить расписание в воркере).
     */
    fun hasPotentiallyFinishingFavoriteMatch(
        matches: List<HockeyMatch>,
        favoriteTeamIds: Set<String>,
        nowMillis: Long
    ): Boolean {
        if (favoriteTeamIds.isEmpty() || matches.isEmpty()) return false
        return matches.any { match ->
            val isFavorite = match.homeTeamId in favoriteTeamIds || match.awayTeamId in favoriteTeamIds
            if (!isFavorite) return@any false
            when (match.status) {
                MatchStatus.LIVE -> true
                MatchStatus.UPCOMING -> {
                    val elapsed = nowMillis - match.startEpochMillis
                    elapsed in 0L..ACTIVE_GAME_CHECK_WINDOW_MILLIS
                }
                else -> false
            }
        }
    }

    /**
     * Отбирает только что завершившиеся матчи избранных команд с известным итоговым счётом.
     * Защищает от повторных уведомлений и спама историческими результатами за прошлые дни.
     */
    fun selectFinishedMatchesToNotify(
        previousMatches: List<HockeyMatch>,
        currentMatches: List<HockeyMatch>,
        favoriteTeamIds: Set<String>,
        alreadyNotifiedFinishedKeys: Set<String>,
        baselineMillis: Long,
        nowMillis: Long
    ): List<HockeyMatch> {
        if (favoriteTeamIds.isEmpty() || currentMatches.isEmpty()) return emptyList()

        val previousStatusById = previousMatches.associate { it.id to it.status }
        val recencyCutoff = nowMillis - RECENT_FINISHED_WINDOW_MILLIS
        val baselineCutoff = if (baselineMillis > 0L) {
            baselineMillis - BASELINE_GAME_DURATION_GRACE_MILLIS
        } else {
            0L
        }

        return currentMatches
            .asSequence()
            .filter { match ->
                match.status == MatchStatus.FINISHED &&
                    match.homeScore != null &&
                    match.awayScore != null
            }
            .filter { match ->
                match.homeTeamId in favoriteTeamIds || match.awayTeamId in favoriteTeamIds
            }
            .filter { match -> finishedNotificationKey(match) !in alreadyNotifiedFinishedKeys }
            .filter { match ->
                val prevStatus = previousStatusById[match.id]
                val justTransitionedToFinished = prevStatus != null && prevStatus != MatchStatus.FINISHED
                val isRecentlyFinished = match.startEpochMillis >= recencyCutoff &&
                    match.startEpochMillis <= nowMillis &&
                    match.startEpochMillis >= baselineCutoff
                justTransitionedToFinished || isRecentlyFinished
            }
            .sortedBy { it.startEpochMillis }
            .toList()
    }

    fun formatFinishedMatchHeadline(match: HockeyMatch, favoriteTeamIds: Set<String>): String {
        val homeScore = match.homeScore ?: 0
        val awayScore = match.awayScore ?: 0
        val scoreText = "${match.homeTeamName} $homeScore:$awayScore ${match.awayTeamName}"
        val homeFav = match.homeTeamId in favoriteTeamIds
        val awayFav = match.awayTeamId in favoriteTeamIds

        return when {
            homeFav && awayFav -> "Матч завершён: $scoreText"
            homeScore == awayScore -> "Ничья: $scoreText"
            homeFav && homeScore > awayScore -> "Победа ${match.homeTeamName}! $scoreText"
            awayFav && awayScore > homeScore -> "Победа ${match.awayTeamName}! $scoreText"
            else -> "Матч завершён: $scoreText"
        }
    }

    private const val RECENT_FINISHED_WINDOW_MILLIS = 6L * 60L * 60L * 1000L
    private const val BASELINE_GAME_DURATION_GRACE_MILLIS = 4L * 60L * 60L * 1000L
    private const val ACTIVE_GAME_CHECK_WINDOW_MILLIS = 4L * 60L * 60L * 1000L
}
