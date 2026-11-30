package com.example.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.HockeyMatch

class MatchNotificationHelper(private val context: Context) {

    fun ensureChannelCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val upcomingChannel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_matches_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_matches_desc)
            enableVibration(true)
        }
        val resultsChannel = NotificationChannel(
            CHANNEL_ID_RESULTS,
            context.getString(R.string.notification_channel_results_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_results_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(upcomingChannel)
        manager.createNotificationChannel(resultsChannel)
    }

    fun hasNotificationPermission(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun showUpcomingMatchNotification(
        match: HockeyMatch,
        favoriteTeamIds: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannelCreated()

        val relativeTime = UpcomingMatchFilter.formatTimeUntilMatchRu(match.startEpochMillis, nowMillis)
        val favoriteLabel = when {
            match.homeTeamId in favoriteTeamIds && match.awayTeamId in favoriteTeamIds ->
                "Матч любимых команд"
            match.homeTeamId in favoriteTeamIds ->
                "Скоро играет ${match.homeTeamName}"
            match.awayTeamId in favoriteTeamIds ->
                "Скоро играет ${match.awayTeamName}"
            else -> "Предстоящий матч ЧЛХЛ"
        }

        val title = "$favoriteLabel: ${match.homeTeamName} — ${match.awayTeamName}"
        val arenaSuffix = if (match.arenaName.isNotBlank()) " · ${match.arenaName}" else ""
        val shortText = "Начало $relativeTime (${match.timeLabel})$arenaSuffix"
        val bigText = buildString {
            append("${match.homeTeamName} — ${match.awayTeamName}")
            if (match.divisionName.isNotBlank()) {
                append("\nДивизион: ${match.divisionName}")
            }
            append("\nВбрасывание: ${match.dateLabel} в ${match.timeLabel} ($relativeTime)")
            if (match.arenaName.isNotBlank()) {
                append("\nАрена: ${match.arenaName}")
                if (match.arenaAddress.isNotBlank()) {
                    append(" (${match.arenaAddress})")
                }
            }
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MATCH_ID, match.id)
        }
        val notificationId = notificationIdForMatch(match.id)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_hockey)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup(NOTIFICATION_GROUP_KEY)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showFinishedMatchResultNotification(
        match: HockeyMatch,
        favoriteTeamIds: Set<String>
    ): Boolean {
        if (!hasNotificationPermission()) return false
        val homeScore = match.homeScore ?: return false
        val awayScore = match.awayScore ?: return false
        ensureChannelCreated()

        val title = UpcomingMatchFilter.formatFinishedMatchHeadline(match, favoriteTeamIds)
        val periodsSummary = if (match.periodScores.isNotEmpty()) {
            match.periodScores.joinToString(", ") { "${it.homeGoals}:${it.awayGoals}" }
        } else {
            ""
        }
        val shortText = buildString {
            if (periodsSummary.isNotBlank()) {
                append("По периодам: $periodsSummary")
                if (match.divisionName.isNotBlank()) append(" · ${match.divisionName}")
            } else {
                append("Итоговый счёт $homeScore:$awayScore")
                if (match.divisionName.isNotBlank()) append(" · ${match.divisionName}")
            }
        }
        val bigText = buildString {
            append("${match.homeTeamName} $homeScore : $awayScore ${match.awayTeamName}")
            if (periodsSummary.isNotBlank()) {
                append("\nПо периодам: $periodsSummary")
            }
            if (match.divisionName.isNotBlank()) {
                append("\nДивизион: ${match.divisionName}")
            }
            if (match.arenaName.isNotBlank()) {
                append("\nАрена: ${match.arenaName}")
            }
            append("\nНажмите, чтобы открыть протокол матча.")
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MATCH_ID, match.id)
        }
        val notificationId = finishedNotificationIdForMatch(match.id)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_RESULTS)
            .setSmallIcon(R.drawable.ic_notification_hockey)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup(NOTIFICATION_GROUP_RESULTS_KEY)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun showTestNotification(
        nextFavoriteMatch: HockeyMatch?,
        lastFinishedFavoriteMatch: HockeyMatch? = null,
        preferResultPreview: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannelCreated()

        if (preferResultPreview) {
            val title = if (lastFinishedFavoriteMatch != null &&
                lastFinishedFavoriteMatch.homeScore != null &&
                lastFinishedFavoriteMatch.awayScore != null
            ) {
                "Итог матча: ${lastFinishedFavoriteMatch.homeTeamName} ${lastFinishedFavoriteMatch.homeScore}:${lastFinishedFavoriteMatch.awayScore} ${lastFinishedFavoriteMatch.awayTeamName}"
            } else {
                "Итоги матчей ЧЛХЛ активны"
            }
            val body = if (lastFinishedFavoriteMatch != null) {
                "Последняя завершённая игра (${lastFinishedFavoriteMatch.dateLabel}). Так будут приходить уведомления с итоговым счётом."
            } else {
                "Сразу после завершения матча любимой команды вы получите уведомление с итоговым счётом."
            }
            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (lastFinishedFavoriteMatch != null) {
                    putExtra(EXTRA_MATCH_ID, lastFinishedFavoriteMatch.id)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                TEST_NOTIFICATION_ID,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID_RESULTS)
                .setSmallIcon(R.drawable.ic_notification_hockey)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            return true
        }

        val title = if (nextFavoriteMatch != null) {
            "Ближайший матч: ${nextFavoriteMatch.homeTeamName} — ${nextFavoriteMatch.awayTeamName}"
        } else {
            "Уведомления ЧЛХЛ работают"
        }
        val body = if (nextFavoriteMatch != null) {
            val arena = nextFavoriteMatch.arenaName.ifBlank { "Арена ЧЛХЛ" }
            "${nextFavoriteMatch.dateLabel} в ${nextFavoriteMatch.timeLabel} · $arena. Вы получите напоминание перед стартом."
        } else {
            "Вы будете получать напоминания о предстоящих матчах и итоговом счёте выбранных любимых команд."
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (nextFavoriteMatch != null) {
                putExtra(EXTRA_MATCH_ID, nextFavoriteMatch.id)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_hockey)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
        return true
    }

    private fun notificationIdForMatch(matchId: String): Int {
        return MATCH_NOTIFICATION_ID_BASE + (matchId.hashCode() and 0x7FFF)
    }

    private fun finishedNotificationIdForMatch(matchId: String): Int {
        return FINISHED_NOTIFICATION_ID_BASE + (matchId.hashCode() and 0x7FFF)
    }

    companion object {
        const val CHANNEL_ID = "chlhl_upcoming_matches"
        const val CHANNEL_ID_RESULTS = "chlhl_finished_match_results"
        const val NOTIFICATION_GROUP_KEY = "com.example.chlhl.UPCOMING_MATCHES"
        const val NOTIFICATION_GROUP_RESULTS_KEY = "com.example.chlhl.FINISHED_MATCH_RESULTS"
        const val EXTRA_MATCH_ID = "extra_open_match_id"
        private const val MATCH_NOTIFICATION_ID_BASE = 2000
        private const val FINISHED_NOTIFICATION_ID_BASE = 40000
        private const val TEST_NOTIFICATION_ID = 1999
    }
}
