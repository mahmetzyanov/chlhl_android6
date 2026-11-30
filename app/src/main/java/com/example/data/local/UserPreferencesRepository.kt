package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chlhl_user_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val FAVORITE_TEAMS = stringSetPreferencesKey("favorite_team_ids")
        val FAVORITE_PLAYERS = stringSetPreferencesKey("favorite_player_ids")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val AUTO_SYNC_HOURLY = booleanPreferencesKey("auto_sync_hourly")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val SITE_BASE_URL = stringPreferencesKey("site_base_url")
        val MATCH_NOTIFICATIONS_ENABLED = booleanPreferencesKey("match_notifications_enabled")
        val FINISHED_MATCH_NOTIFICATIONS_ENABLED = booleanPreferencesKey("finished_match_notifications_enabled")
        val NOTIFICATION_LEAD_MINUTES = intPreferencesKey("notification_lead_minutes")
        val NOTIFICATION_CHECK_INTERVAL_MINUTES = intPreferencesKey("notification_check_interval_minutes")
        val NOTIFIED_MATCH_KEYS = stringSetPreferencesKey("notified_match_keys")
        val NOTIFIED_FINISHED_MATCH_KEYS = stringSetPreferencesKey("notified_finished_match_keys")
        val FINISHED_NOTIFICATIONS_BASELINE_MILLIS = longPreferencesKey("finished_notifications_baseline_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM

        UserPreferences(
            favoriteTeamIds = prefs[Keys.FAVORITE_TEAMS] ?: emptySet(),
            favoritePlayerIds = prefs[Keys.FAVORITE_PLAYERS] ?: emptySet(),
            themeMode = themeMode,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            autoSyncHourly = prefs[Keys.AUTO_SYNC_HOURLY] ?: true,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            siteBaseUrl = prefs[Keys.SITE_BASE_URL]?.ifBlank { DEFAULT_SITE_URL } ?: DEFAULT_SITE_URL,
            matchNotificationsEnabled = prefs[Keys.MATCH_NOTIFICATIONS_ENABLED] ?: false,
            finishedMatchNotificationsEnabled = prefs[Keys.FINISHED_MATCH_NOTIFICATIONS_ENABLED] ?: false,
            notificationLeadMinutes = prefs[Keys.NOTIFICATION_LEAD_MINUTES] ?: DEFAULT_NOTIFICATION_LEAD_MINUTES,
            notificationCheckIntervalMinutes = (prefs[Keys.NOTIFICATION_CHECK_INTERVAL_MINUTES]
                ?: DEFAULT_NOTIFICATION_CHECK_INTERVAL_MINUTES).coerceAtLeast(MIN_CHECK_INTERVAL_MINUTES)
        )
    }

    suspend fun currentPreferences(): UserPreferences = preferencesFlow.first()

    suspend fun toggleFavoriteTeam(teamId: String) {
        context.userPreferencesDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TEAMS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(teamId)) {
                current.remove(teamId)
            }
            prefs[Keys.FAVORITE_TEAMS] = current
        }
    }

    suspend fun toggleFavoritePlayer(playerId: String) {
        context.userPreferencesDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_PLAYERS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(playerId)) {
                current.remove(playerId)
            }
            prefs[Keys.FAVORITE_PLAYERS] = current
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setAutoSyncHourly(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_HOURLY] = enabled
        }
    }

    suspend fun setLastSyncMillis(timestampMillis: Long) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_MILLIS] = timestampMillis
        }
    }

    suspend fun setSiteBaseUrl(url: String) {
        val normalized = normalizeUrl(url)
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.SITE_BASE_URL] = normalized
        }
    }

    suspend fun setMatchNotificationsEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.MATCH_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setFinishedMatchNotificationsEnabled(
        enabled: Boolean,
        seedFinishedKeys: Set<String> = emptySet(),
        baselineMillis: Long = System.currentTimeMillis()
    ) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.FINISHED_MATCH_NOTIFICATIONS_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.FINISHED_NOTIFICATIONS_BASELINE_MILLIS] = baselineMillis
                if (seedFinishedKeys.isNotEmpty()) {
                    val existing = prefs[Keys.NOTIFIED_FINISHED_MATCH_KEYS] ?: emptySet()
                    prefs[Keys.NOTIFIED_FINISHED_MATCH_KEYS] = existing + seedFinishedKeys
                }
            }
        }
    }

    suspend fun getFinishedNotificationsBaselineMillis(): Long {
        return context.userPreferencesDataStore.data.first()[Keys.FINISHED_NOTIFICATIONS_BASELINE_MILLIS] ?: 0L
    }

    suspend fun getNotifiedFinishedMatchKeys(): Set<String> {
        return context.userPreferencesDataStore.data.first()[Keys.NOTIFIED_FINISHED_MATCH_KEYS] ?: emptySet()
    }

    suspend fun markFinishedMatchesNotified(newKeys: Set<String>, activeMatchIds: Set<String>) {
        context.userPreferencesDataStore.edit { prefs ->
            val existing = prefs[Keys.NOTIFIED_FINISHED_MATCH_KEYS] ?: emptySet()
            val retained = existing.filter { key ->
                val matchId = key.substringBefore('@')
                matchId in activeMatchIds
            }.toMutableSet()
            retained.addAll(newKeys)
            prefs[Keys.NOTIFIED_FINISHED_MATCH_KEYS] = retained
        }
    }

    suspend fun setNotificationLeadMinutes(minutes: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_LEAD_MINUTES] = minutes.coerceIn(15, 24 * 60)
        }
    }

    suspend fun setNotificationCheckIntervalMinutes(minutes: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_CHECK_INTERVAL_MINUTES] = minutes.coerceAtLeast(MIN_CHECK_INTERVAL_MINUTES)
        }
    }

    suspend fun getNotifiedMatchKeys(): Set<String> {
        return context.userPreferencesDataStore.data.first()[Keys.NOTIFIED_MATCH_KEYS] ?: emptySet()
    }

    suspend fun markMatchesNotified(newKeys: Set<String>, activeMatchIds: Set<String>) {
        context.userPreferencesDataStore.edit { prefs ->
            val existing = prefs[Keys.NOTIFIED_MATCH_KEYS] ?: emptySet()
            val retained = existing.filter { key ->
                val matchId = key.substringBefore('@')
                matchId in activeMatchIds
            }.toMutableSet()
            retained.addAll(newKeys)
            prefs[Keys.NOTIFIED_MATCH_KEYS] = retained
        }
    }

    suspend fun clearNotifiedMatchKeys() {
        context.userPreferencesDataStore.edit { prefs ->
            prefs.remove(Keys.NOTIFIED_MATCH_KEYS)
            prefs.remove(Keys.NOTIFIED_FINISHED_MATCH_KEYS)
        }
    }

    companion object {
        const val DEFAULT_SITE_URL = "https://www.chlhl.ru"
        const val DEFAULT_NOTIFICATION_LEAD_MINUTES = 120
        const val DEFAULT_NOTIFICATION_CHECK_INTERVAL_MINUTES = 30
        const val MIN_CHECK_INTERVAL_MINUTES = 15

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_SITE_URL
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }
}
