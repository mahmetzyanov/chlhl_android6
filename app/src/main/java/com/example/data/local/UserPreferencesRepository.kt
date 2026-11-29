package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
            siteBaseUrl = prefs[Keys.SITE_BASE_URL]?.ifBlank { DEFAULT_SITE_URL } ?: DEFAULT_SITE_URL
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

    companion object {
        const val DEFAULT_SITE_URL = "https://www.chlhl.ru"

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
