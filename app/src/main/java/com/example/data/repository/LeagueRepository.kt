package com.example.data.repository

import com.example.data.local.ChlhlDao
import com.example.data.local.FavoriteTeamEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.Division
import com.example.data.model.FavoriteTeam
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.StandingRow
import com.example.data.model.SyncState
import com.example.data.model.Team
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.remote.ChlhlHtmlParser
import com.example.data.remote.ChlhlScraperService
import com.example.data.remote.ChlhlSiteConfig
import com.example.notification.UpcomingMatchFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LeagueRepository(
    private val dao: ChlhlDao,
    private val scraperService: ChlhlScraperService,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val syncMutex = Mutex()
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val divisions: Flow<List<Division>> = dao.observeDivisions().map { list -> list.map { it.toDomain() } }
    val teams: Flow<List<Team>> = dao.observeTeams().map { list -> list.map { it.toDomain() } }
    val standings: Flow<List<StandingRow>> = dao.observeStandings().map { list -> list.map { it.toDomain() } }
    val matches: Flow<List<HockeyMatch>> = dao.observeMatches().map { list -> list.map { it.toDomain() } }
    val players: Flow<List<Player>> = dao.observePlayers().map { list -> list.map { it.toDomain() } }
    val favoriteTeams: Flow<List<FavoriteTeam>> = dao.observeFavoriteTeams().map { list -> list.map { it.toDomain() } }
    val favoriteTeamIds: Flow<Set<String>> = dao.observeFavoriteTeamIds().map { it.toSet() }
    val userPreferences: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    fun observeMatch(matchId: String): Flow<HockeyMatch?> = dao.observeMatchById(matchId).map { it?.toDomain() }
    fun observePlayer(playerId: String): Flow<Player?> = dao.observePlayerById(playerId).map { it?.toDomain() }
    fun observeTeam(teamId: String): Flow<Team?> = dao.observeTeamById(teamId).map { it?.toDomain() }

    suspend fun refreshIfStale(): Boolean {
        val prefs = preferencesRepository.currentPreferences()
        val hasLegacyGenericDivisions = dao.getAllDivisionsOnce().any {
            ChlhlSiteConfig.isGenericDivisionName(it.name)
        }
        if (!hasLegacyGenericDivisions) {
            if (!prefs.autoSyncHourly && prefs.lastSyncMillis > 0L) return false
            if (!CachePolicy.isCacheStale(prefs.lastSyncMillis)) return false
        }
        return refreshAll(force = true)
    }

    suspend fun refreshAll(force: Boolean = true): Boolean = syncMutex.withLock {
        val prefs = preferencesRepository.currentPreferences()
        if (!force && !CachePolicy.isCacheStale(prefs.lastSyncMillis)) {
            return@withLock true
        }
        _syncState.value = SyncState.Syncing
        val result = scraperService.fetchFullSnapshot(prefs.siteBaseUrl)
        return@withLock result.fold(
            onSuccess = { dataset ->
                dao.replaceAll(
                    divisions = dataset.divisions.map { it.toEntity() },
                    teams = dataset.teams.map { it.toEntity() },
                    standings = dataset.standings.map { it.toEntity() },
                    matches = dataset.matches.map { it.toEntity() },
                    players = dataset.players.map { it.toEntity() }
                )
                val now = System.currentTimeMillis()
                preferencesRepository.setLastSyncMillis(now)
                _syncState.value = SyncState.Success(now)
                true
            },
            onFailure = { error ->
                val message = formatUserError(error, prefs.siteBaseUrl)
                _syncState.value = SyncState.Error(message = message, failedAtMillis = System.currentTimeMillis())
                false
            }
        )
    }

    suspend fun syncMatchesOnly(): Result<Int> = syncMutex.withLock {
        val prefs = preferencesRepository.currentPreferences()
        _syncState.value = SyncState.Syncing
        return@withLock scraperService.fetchMatches(prefs.siteBaseUrl).fold(
            onSuccess = { parsedMatches ->
                dao.replaceMatches(parsedMatches.map { it.toEntity() })
                val now = System.currentTimeMillis()
                preferencesRepository.setLastSyncMillis(now)
                _syncState.value = SyncState.Success(now)
                Result.success(parsedMatches.size)
            },
            onFailure = { error ->
                val message = formatUserError(error, prefs.siteBaseUrl)
                _syncState.value = SyncState.Error(message = message, failedAtMillis = System.currentTimeMillis())
                Result.failure(IllegalStateException(message, error))
            }
        )
    }

    suspend fun syncPlayersOnly(): Result<Int> = syncMutex.withLock {
        val prefs = preferencesRepository.currentPreferences()
        _syncState.value = SyncState.Syncing
        return@withLock scraperService.fetchPlayers(prefs.siteBaseUrl).fold(
            onSuccess = { parsedPlayers ->
                dao.replacePlayers(parsedPlayers.map { it.toEntity() })
                val now = System.currentTimeMillis()
                preferencesRepository.setLastSyncMillis(now)
                _syncState.value = SyncState.Success(now)
                Result.success(parsedPlayers.size)
            },
            onFailure = { error ->
                val message = formatUserError(error, prefs.siteBaseUrl)
                _syncState.value = SyncState.Error(message = message, failedAtMillis = System.currentTimeMillis())
                Result.failure(IllegalStateException(message, error))
            }
        )
    }

    suspend fun syncStandingsOnly(): Result<Int> = syncMutex.withLock {
        val prefs = preferencesRepository.currentPreferences()
        _syncState.value = SyncState.Syncing
        return@withLock scraperService.fetchStandings(prefs.siteBaseUrl).fold(
            onSuccess = { (parsedDivisions, parsedStandings) ->
                val derivedTeams = parsedStandings.map { row ->
                    Team(
                        id = row.teamId,
                        name = row.teamName,
                        logoUrl = row.teamLogoUrl,
                        divisionId = row.divisionId,
                        divisionName = row.divisionName,
                        rank = row.rank,
                        points = row.points
                    )
                }
                dao.replaceStandings(
                    divisions = parsedDivisions.map { it.toEntity() },
                    teams = derivedTeams.map { it.toEntity() },
                    standings = parsedStandings.map { it.toEntity() }
                )
                val now = System.currentTimeMillis()
                preferencesRepository.setLastSyncMillis(now)
                _syncState.value = SyncState.Success(now)
                Result.success(parsedStandings.size)
            },
            onFailure = { error ->
                val message = formatUserError(error, prefs.siteBaseUrl)
                _syncState.value = SyncState.Error(message = message, failedAtMillis = System.currentTimeMillis())
                Result.failure(IllegalStateException(message, error))
            }
        )
    }

    suspend fun refreshMatchDetail(match: HockeyMatch): Result<Unit> {
        if (match.sourceUrl.isBlank()) {
            return syncMatchesOnly().map { Unit }
        }
        return scraperService.fetchMatchDetail(match).fold(
            onSuccess = { updated ->
                dao.upsertMatch(updated.toEntity())
                Result.success(Unit)
            },
            onFailure = { error ->
                val prefs = preferencesRepository.currentPreferences()
                Result.failure(IllegalStateException(formatUserError(error, prefs.siteBaseUrl), error))
            }
        )
    }

    suspend fun refreshPlayerDetail(player: Player): Result<Unit> {
        if (player.sourceUrl.isBlank()) {
            return syncPlayersOnly().map { Unit }
        }
        return scraperService.fetchPlayerDetail(player).fold(
            onSuccess = { updated ->
                dao.upsertPlayer(updated.toEntity())
                Result.success(Unit)
            },
            onFailure = { error ->
                val prefs = preferencesRepository.currentPreferences()
                Result.failure(IllegalStateException(formatUserError(error, prefs.siteBaseUrl), error))
            }
        )
    }

    suspend fun refreshTeamDetail(team: Team): Result<Unit> {
        val prefs = preferencesRepository.currentPreferences()
        return scraperService.fetchTeamDetail(team, prefs.siteBaseUrl).fold(
            onSuccess = { (updatedTeam, rosterPlayers) ->
                dao.upsertTeam(updatedTeam.toEntity())
                if (rosterPlayers.isNotEmpty()) {
                    val parser = ChlhlHtmlParser()
                    val existingPlayers = dao.getAllPlayersOnce().map { it.toDomain() }
                    val knownTeams = (dao.getAllTeamsOnce().map { it.toDomain() } + updatedTeam)
                        .distinctBy { it.id }
                    val mergedPlayers = parser.mergePlayers(existingPlayers + rosterPlayers, knownTeams)
                    if (mergedPlayers.isNotEmpty()) {
                        dao.replacePlayers(mergedPlayers.map { it.toEntity() })
                    } else {
                        dao.upsertPlayers(rosterPlayers.map { it.toEntity() })
                    }
                }
                Result.success(Unit)
            },
            onFailure = { error ->
                Result.failure(IllegalStateException(formatUserError(error, prefs.siteBaseUrl), error))
            }
        )
    }

    suspend fun toggleFavoriteTeam(
        teamId: String,
        teamName: String = "",
        teamLogoUrl: String? = null,
        divisionId: String = "",
        divisionName: String = ""
    ) {
        if (dao.isFavoriteTeam(teamId)) {
            dao.deleteFavoriteTeam(teamId)
        } else {
            val cachedTeam = dao.getTeamById(teamId)
            val cachedStanding = dao.getStandingByTeamId(teamId)
            dao.insertFavoriteTeam(
                FavoriteTeamEntity(
                    teamId = teamId,
                    teamName = teamName.ifBlank { cachedTeam?.name ?: cachedStanding?.teamName ?: teamId },
                    teamLogoUrl = teamLogoUrl ?: cachedTeam?.logoUrl ?: cachedStanding?.teamLogoUrl,
                    divisionId = divisionId.ifBlank { cachedTeam?.divisionId ?: cachedStanding?.divisionId.orEmpty() },
                    divisionName = divisionName.ifBlank { cachedTeam?.divisionName ?: cachedStanding?.divisionName.orEmpty() },
                    addedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleFavoriteTeam(row: StandingRow) {
        toggleFavoriteTeam(
            teamId = row.teamId,
            teamName = row.teamName,
            teamLogoUrl = row.teamLogoUrl,
            divisionId = row.divisionId,
            divisionName = row.divisionName
        )
    }

    suspend fun toggleFavoritePlayer(playerId: String) = preferencesRepository.toggleFavoritePlayer(playerId)
    suspend fun setThemeMode(mode: ThemeMode) = preferencesRepository.setThemeMode(mode)
    suspend fun setUseDynamicColor(enabled: Boolean) = preferencesRepository.setUseDynamicColor(enabled)
    suspend fun setAutoSyncHourly(enabled: Boolean) = preferencesRepository.setAutoSyncHourly(enabled)
    suspend fun setSiteBaseUrl(url: String) = preferencesRepository.setSiteBaseUrl(url)
    suspend fun setMatchNotificationsEnabled(enabled: Boolean) =
        preferencesRepository.setMatchNotificationsEnabled(enabled)
    suspend fun setFinishedMatchNotificationsEnabled(enabled: Boolean) {
        val seedKeys = if (enabled) {
            dao.getAllMatchesOnce()
                .map { it.toDomain() }
                .filter { it.status == MatchStatus.FINISHED && it.homeScore != null && it.awayScore != null }
                .map { UpcomingMatchFilter.finishedNotificationKey(it) }
                .toSet()
        } else {
            emptySet()
        }
        preferencesRepository.setFinishedMatchNotificationsEnabled(
            enabled = enabled,
            seedFinishedKeys = seedKeys,
            baselineMillis = System.currentTimeMillis()
        )
    }
    suspend fun setNotificationLeadMinutes(minutes: Int) =
        preferencesRepository.setNotificationLeadMinutes(minutes)
    suspend fun setNotificationCheckIntervalMinutes(minutes: Int) =
        preferencesRepository.setNotificationCheckIntervalMinutes(minutes)

    suspend fun getFavoriteTeamIdsOnce(): Set<String> = dao.getFavoriteTeamIdsOnce().toSet()
    suspend fun getAllMatchesOnce(): List<HockeyMatch> = dao.getAllMatchesOnce().map { it.toDomain() }
    suspend fun getNotifiedMatchKeys(): Set<String> = preferencesRepository.getNotifiedMatchKeys()
    suspend fun markMatchesNotified(newKeys: Set<String>, activeMatchIds: Set<String>) =
        preferencesRepository.markMatchesNotified(newKeys, activeMatchIds)
    suspend fun getFinishedNotificationsBaselineMillis(): Long =
        preferencesRepository.getFinishedNotificationsBaselineMillis()
    suspend fun getNotifiedFinishedMatchKeys(): Set<String> =
        preferencesRepository.getNotifiedFinishedMatchKeys()
    suspend fun markFinishedMatchesNotified(newKeys: Set<String>, activeMatchIds: Set<String>) =
        preferencesRepository.markFinishedMatchesNotified(newKeys, activeMatchIds)

    suspend fun clearCache() {
        dao.clearAll()
        preferencesRepository.setLastSyncMillis(0L)
        preferencesRepository.clearNotifiedMatchKeys()
        _syncState.value = SyncState.Idle
    }

    private fun formatUserError(error: Throwable, baseUrl: String): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("UnknownHostException", ignoreCase = true) ->
                "Нет подключения к $baseUrl (домен недоступен или нет сети)"
            raw.contains("timeout", ignoreCase = true) ->
                "Превышено время ожидания ответа от $baseUrl"
            raw.isNotBlank() -> raw
            else -> "Не удалось обновить данные с $baseUrl"
        }
    }
}
