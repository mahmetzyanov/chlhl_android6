package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.Division
import com.example.data.model.FavoriteTeam
import com.example.data.model.HockeyMatch
import com.example.data.model.LeaderboardCategory
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerPosition
import com.example.data.model.StandingRow
import com.example.data.model.SyncState
import com.example.data.model.Team
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.repository.LeagueRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MatchTab(val titleRu: String) {
    UPCOMING("Предстоящие"),
    LIVE("Идут сейчас"),
    PAST("Прошедшие")
}

enum class LeagueSubTab(val titleRu: String) {
    STANDINGS("Таблица"),
    SCORERS("Бомбардиры"),
    SNIPERS("Снайперы"),
    ASSISTS("Ассистенты"),
    PENALTIES("Штрафники")
}

data class FilterState(
    val selectedMatchTab: MatchTab = MatchTab.UPCOMING,
    val selectedMatchDivisionId: String? = null,
    val selectedArena: String? = null,
    val selectedMatchTeamId: String? = null,
    val selectedDateLabel: String? = null,
    val matchSearchQuery: String = "",
    val onlyFavoriteTeamsInMatches: Boolean = false,
    val selectedLeagueDivisionId: String? = null,
    val selectedLeagueSubTab: LeagueSubTab = LeagueSubTab.STANDINGS,
    val standingsSearchQuery: String = "",
    val playerSearchQuery: String = "",
    val selectedPlayerPosition: PlayerPosition? = null,
    val selectedPlayerTeamId: String? = null,
    val selectedPlayerDivisionId: String? = null
)

data class MainUiState(
    val divisions: List<Division> = emptyList(),
    val teams: List<Team> = emptyList(),
    val standings: List<StandingRow> = emptyList(),
    val matches: List<HockeyMatch> = emptyList(),
    val players: List<Player> = emptyList(),
    val favoriteTeamRecords: List<FavoriteTeam> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val syncState: SyncState = SyncState.Idle,
    val filters: FilterState = FilterState()
) {
    val isRefreshing: Boolean get() = syncState is SyncState.Syncing
    val hasAnyData: Boolean get() = matches.isNotEmpty() || standings.isNotEmpty() || players.isNotEmpty() || teams.isNotEmpty()
    val upcomingMatchesCount: Int get() = matches.count { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED }
    val liveMatchesCount: Int get() = matches.count { it.status == MatchStatus.LIVE }
    val finishedMatchesCount: Int get() = matches.count { it.status == MatchStatus.FINISHED }

    val availableArenas: List<String>
        get() = matches.map { it.arenaName }.filter { it.isNotBlank() }.distinct().sorted()

    private val tabScopedMatches: List<HockeyMatch>
        get() = matches.filter { m ->
            when (filters.selectedMatchTab) {
                MatchTab.UPCOMING -> m.status == MatchStatus.UPCOMING || m.status == MatchStatus.POSTPONED
                MatchTab.LIVE -> m.status == MatchStatus.LIVE
                MatchTab.PAST -> m.status == MatchStatus.FINISHED
            }
        }.let { list ->
            if (filters.selectedMatchTab == MatchTab.PAST) {
                list.sortedByDescending { it.startEpochMillis }
            } else {
                list.sortedBy { it.startEpochMillis }
            }
        }

    val availableDatesForTab: List<Pair<String, Int>>
        get() = tabScopedMatches
            .groupBy { it.dateLabel }
            .entries
            .map { it.key to it.value.size }

    val filteredMatches: List<HockeyMatch>
        get() {
            val query = filters.matchSearchQuery.trim().lowercase()
            return tabScopedMatches.filter { m ->
                val divisionMatches = filters.selectedMatchDivisionId == null || m.divisionId == filters.selectedMatchDivisionId
                val arenaMatches = filters.selectedArena == null || m.arenaName == filters.selectedArena
                val teamMatches = filters.selectedMatchTeamId == null ||
                    m.homeTeamId == filters.selectedMatchTeamId || m.awayTeamId == filters.selectedMatchTeamId
                val dateMatches = filters.selectedDateLabel == null || m.dateLabel == filters.selectedDateLabel
                val favMatches = !filters.onlyFavoriteTeamsInMatches ||
                    m.homeTeamId in preferences.favoriteTeamIds ||
                    m.awayTeamId in preferences.favoriteTeamIds
                val queryMatches = query.isBlank() ||
                    m.homeTeamName.lowercase().contains(query) ||
                    m.awayTeamName.lowercase().contains(query) ||
                    m.arenaName.lowercase().contains(query) ||
                    m.divisionName.lowercase().contains(query)
                divisionMatches && arenaMatches && teamMatches && dateMatches && favMatches && queryMatches
            }
        }

    val groupedFilteredMatches: Map<String, List<HockeyMatch>>
        get() = filteredMatches.groupBy { it.dateLabel }

    val activeLeagueDivisionId: String?
        get() = filters.selectedLeagueDivisionId ?: divisions.firstOrNull()?.id

    val filteredStandings: List<StandingRow>
        get() {
            val divId = activeLeagueDivisionId
            return standings
                .filter { divId == null || it.divisionId == divId }
                .sortedBy { it.rank }
        }

    val searchedStandings: List<StandingRow>
        get() {
            val query = normalizeTeamQuery(filters.standingsSearchQuery)
            if (query.isEmpty()) return filteredStandings
            return filteredStandings.filter { row ->
                normalizeTeamQuery(row.teamName).contains(query)
            }
        }

    fun leaderboardPlayers(category: LeaderboardCategory): List<Player> {
        val divId = activeLeagueDivisionId
        val scoped = players.filter { divId == null || it.divisionId.isBlank() || it.divisionId == divId }
        return when (category) {
            LeaderboardCategory.SCORERS -> scoped.sortedWith(
                compareByDescending<Player> { it.points }.thenByDescending { it.goals }.thenBy { it.gamesPlayed }
            )
            LeaderboardCategory.SNIPERS -> scoped.sortedWith(
                compareByDescending<Player> { it.goals }.thenByDescending { it.points }.thenBy { it.gamesPlayed }
            )
            LeaderboardCategory.ASSISTS -> scoped.sortedWith(
                compareByDescending<Player> { it.assists }.thenByDescending { it.points }.thenBy { it.gamesPlayed }
            )
            LeaderboardCategory.PENALTIES -> scoped.sortedWith(
                compareByDescending<Player> { it.penaltyMinutes }.thenByDescending { it.gamesPlayed }
            )
        }
    }

    val filteredPlayers: List<Player>
        get() {
            val query = filters.playerSearchQuery.trim().lowercase()
            return players.filter { p ->
                val matchesQuery = query.isBlank() ||
                    p.fullName.lowercase().contains(query) ||
                    p.currentTeamName.lowercase().contains(query) ||
                    (p.jerseyNumber?.toString()?.contains(query) == true)
                val matchesPos = filters.selectedPlayerPosition == null || p.position == filters.selectedPlayerPosition
                val matchesTeam = filters.selectedPlayerTeamId == null || p.currentTeamId == filters.selectedPlayerTeamId
                val matchesDiv = filters.selectedPlayerDivisionId == null || p.divisionId == filters.selectedPlayerDivisionId
                matchesQuery && matchesPos && matchesTeam && matchesDiv
            }.sortedWith(compareByDescending<Player> { it.points }.thenByDescending { it.goals }.thenBy { it.fullName })
        }

    val favoriteTeamIds: Set<String>
        get() = favoriteTeamRecords.map { it.teamId }.toSet()

    val favoriteTeams: List<Team>
        get() {
            val teamById = teams.associateBy { it.id }
            val standingByTeamId = standings.associateBy { it.teamId }
            return favoriteTeamRecords.map { fav ->
                val liveTeam = teamById[fav.teamId]
                val liveStanding = standingByTeamId[fav.teamId]
                Team(
                    id = fav.teamId,
                    name = liveTeam?.name ?: liveStanding?.teamName ?: fav.teamName,
                    logoUrl = liveTeam?.logoUrl ?: liveStanding?.teamLogoUrl ?: fav.teamLogoUrl,
                    divisionId = liveTeam?.divisionId ?: liveStanding?.divisionId ?: fav.divisionId,
                    divisionName = liveTeam?.divisionName ?: liveStanding?.divisionName ?: fav.divisionName,
                    rank = liveStanding?.rank ?: liveTeam?.rank,
                    points = liveStanding?.points ?: liveTeam?.points,
                    recentForm = liveTeam?.recentForm.orEmpty(),
                    sourceUrl = liveTeam?.sourceUrl.orEmpty()
                )
            }
        }

    val favoriteStandings: List<StandingRow>
        get() {
            val favIds = favoriteTeamIds
            return standings
                .filter { it.teamId in favIds }
                .sortedWith(compareBy<StandingRow> { it.divisionName }.thenBy { it.rank })
        }

    fun standingForTeam(teamId: String): StandingRow? = standings.firstOrNull { it.teamId == teamId }

    val favoritePlayers: List<Player>
        get() = players.filter { it.id in preferences.favoritePlayerIds }

    val favoriteUpcomingMatches: List<HockeyMatch>
        get() = matches.filter { m ->
            val favIds = favoriteTeamIds
            (m.status == MatchStatus.UPCOMING || m.status == MatchStatus.LIVE || m.status == MatchStatus.POSTPONED) &&
                (m.homeTeamId in favIds || m.awayTeamId in favIds)
        }.sortedBy { it.startEpochMillis }

    val favoritePastMatches: List<HockeyMatch>
        get() = matches.filter { m ->
            val favIds = favoriteTeamIds
            m.status == MatchStatus.FINISHED &&
                (m.homeTeamId in favIds || m.awayTeamId in favIds)
        }.sortedByDescending { it.startEpochMillis }
}

private data class LeagueCoreSnapshot(
    val divisions: List<Division>,
    val teams: List<Team>,
    val standings: List<StandingRow>,
    val matches: List<HockeyMatch>,
    val players: List<Player>
)

class MainViewModel(
    private val repository: LeagueRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())

    private val coreSnapshot = combine(
        repository.divisions,
        repository.teams,
        repository.standings,
        repository.matches,
        repository.players
    ) { divisions, teams, standings, matches, players ->
        LeagueCoreSnapshot(
            divisions = divisions,
            teams = teams,
            standings = standings,
            matches = matches,
            players = players
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreSnapshot,
        repository.favoriteTeams,
        repository.userPreferences,
        repository.syncState,
        filterState
    ) { core, favTeams, prefs, sync, filters ->
        val syncedPrefs = prefs.copy(favoriteTeamIds = favTeams.map { it.teamId }.toSet())
        MainUiState(
            divisions = core.divisions,
            teams = core.teams,
            standings = core.standings,
            matches = core.matches,
            players = core.players,
            favoriteTeamRecords = favTeams,
            preferences = syncedPrefs,
            syncState = sync,
            filters = filters
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.refreshIfStale()
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            repository.refreshAll(force = true)
        }
    }

    fun refreshMatchDetail(match: HockeyMatch) {
        viewModelScope.launch {
            repository.refreshMatchDetail(match)
        }
    }

    fun refreshPlayerDetail(player: Player) {
        viewModelScope.launch {
            repository.refreshPlayerDetail(player)
        }
    }

    fun selectMatchTab(tab: MatchTab) {
        filterState.update { it.copy(selectedMatchTab = tab, selectedDateLabel = null) }
    }

    fun selectMatchDivision(divisionId: String?) {
        filterState.update { it.copy(selectedMatchDivisionId = divisionId) }
    }

    fun selectArena(arenaName: String?) {
        filterState.update { it.copy(selectedArena = arenaName) }
    }

    fun selectMatchTeam(teamId: String?) {
        filterState.update { it.copy(selectedMatchTeamId = teamId) }
    }

    fun selectMatchDate(dateLabel: String?) {
        filterState.update { it.copy(selectedDateLabel = dateLabel) }
    }

    fun updateMatchSearch(query: String) {
        filterState.update { it.copy(matchSearchQuery = query) }
    }

    fun toggleFavoriteTeamsInMatches() {
        filterState.update { it.copy(onlyFavoriteTeamsInMatches = !it.onlyFavoriteTeamsInMatches) }
    }

    fun clearMatchFilters() {
        filterState.update {
            it.copy(
                selectedMatchDivisionId = null,
                selectedArena = null,
                selectedMatchTeamId = null,
                selectedDateLabel = null,
                matchSearchQuery = "",
                onlyFavoriteTeamsInMatches = false
            )
        }
    }

    fun selectLeagueDivision(divisionId: String?) {
        filterState.update { it.copy(selectedLeagueDivisionId = divisionId) }
    }

    fun selectLeagueSubTab(subTab: LeagueSubTab) {
        filterState.update { it.copy(selectedLeagueSubTab = subTab) }
    }

    fun updateStandingsSearch(query: String) {
        filterState.update { it.copy(standingsSearchQuery = query) }
    }

    fun updatePlayerSearch(query: String) {
        filterState.update { it.copy(playerSearchQuery = query) }
    }

    fun selectPlayerPosition(position: PlayerPosition?) {
        filterState.update { it.copy(selectedPlayerPosition = position) }
    }

    fun selectPlayerTeam(teamId: String?) {
        filterState.update { it.copy(selectedPlayerTeamId = teamId) }
    }

    fun selectPlayerDivision(divisionId: String?) {
        filterState.update { it.copy(selectedPlayerDivisionId = divisionId) }
    }

    fun toggleFavoriteTeam(teamId: String) {
        viewModelScope.launch { repository.toggleFavoriteTeam(teamId) }
    }

    fun toggleFavoriteTeam(row: StandingRow) {
        viewModelScope.launch { repository.toggleFavoriteTeam(row) }
    }

    fun toggleFavoritePlayer(playerId: String) {
        viewModelScope.launch { repository.toggleFavoritePlayer(playerId) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun toggleLightDarkTheme(currentlyDark: Boolean) {
        val nextMode = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        viewModelScope.launch { repository.setThemeMode(nextMode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setUseDynamicColor(enabled) }
    }

    fun setAutoSyncHourly(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSyncHourly(enabled) }
    }

    fun setSiteBaseUrl(url: String) {
        viewModelScope.launch { repository.setSiteBaseUrl(url) }
    }

    fun clearCache() {
        viewModelScope.launch { repository.clearCache() }
    }

    class Factory(private val repository: LeagueRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}

private fun normalizeTeamQuery(raw: String): String =
    raw.trim().lowercase().replace('ё', 'е')
