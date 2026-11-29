package com.example.data.repository

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CachePolicy {
    const val HOURLY_TTL_MILLIS: Long = 60L * 60L * 1000L
    val CHELYABINSK_ZONE: ZoneId = ZoneId.of("Asia/Yekaterinburg")

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale("ru", "RU"))
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale("ru", "RU"))

    fun isCacheStale(
        lastSyncMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        ttlMillis: Long = HOURLY_TTL_MILLIS
    ): Boolean {
        if (lastSyncMillis <= 0L) return true
        val elapsed = nowMillis - lastSyncMillis
        return elapsed < 0L || elapsed >= ttlMillis
    }

    fun formatSyncTimeShort(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        return Instant.ofEpochMilli(epochMillis)
            .atZone(CHELYABINSK_ZONE)
            .format(timeFormatter)
    }

    fun formatSyncDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        return Instant.ofEpochMilli(epochMillis)
            .atZone(CHELYABINSK_ZONE)
            .format(dateTimeFormatter)
    }
}
