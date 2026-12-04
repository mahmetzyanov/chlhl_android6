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
import com.example.data.remote.ChlhlSiteConfig
import com.example.data.repository.LeagueRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MatchTab(val titleRu: String) {
    ALL("Все"),
    LIVE("LIVE"),
    UPCOMING("Календарь"),
    PAST("Итоги")
}

enum class LeagueSubTab(val titleRu: String) {
    STANDINGS("Таблица"),
    SCORERS("Бомбардиры"),
    SNIPERS("Снайперы"),
    ASSISTS("Ассистенты"),
    PENALTIES("Штрафники")
}

enum class TeamSortMode(val titleRu: String) {
    POINTS("По очкам"),
    WINS("По победам"),
    ATTACK("По атаке"),
    DEFENSE("По обороне"),
    NAME("По названию")
}

data class TeamOverview(
    val team: Team,
    val standing: StandingRow?,
    val isFavorite: Boolean,
    val rosterCount: Int,
    val upcomingMatch: HockeyMatch?,
    val lastFinishedMatch: HockeyMatch?,
    val recentForm: List<String>
) {
    val gamesPlayed: Int get() = standing?.gamesPlayed ?: 0
    val totalWins: Int get() = standing?.let { it.wins + it.overtimeWins } ?: 0
    val totalLosses: Int get() = standing?.let { it.losses + it.overtimeLosses } ?: 0
    val goalsFor: Int get() = standing?.goalsFor ?: 0
    val goalsAgainst: Int get() = standing?.goalsAgainst ?: 0
    val goalDiff: Int get() = standing?.goalDiff ?: 0
    val points: Int get() = standing?.points ?: team.points ?: 0
    val rank: Int? get() = standing?.rank ?: team.rank
    val isPlayoffZone: Boolean get() = standing?.isPlayoffZone == true
    val winRatePercent: Int
        get() = if (gamesPlayed > 0) ((totalWins * 100.0) / gamesPlayed).toInt() else 0
    val goalsForPerGame: Double
        get() = if (gamesPlayed > 0) goalsFor.toDouble() / gamesPlayed else 0.0
    val goalsAgainstPerGame: Double
        get() = if (gamesPlayed > 0) goalsAgainst.toDouble() / gamesPlayed else 0.0
}

data class FilterState(
    val selectedMatchTab: MatchTab = MatchTab.ALL,
    val selectedMatchDivisionId: String? = null,
    val selectedArena: String? = null,
    val selectedMatchTeamId: String? = null,
    val selectedDateLabel: String? = null,
    val matchSearchQuery: String = "",
    val onlyFavoriteTeamsInMatches: Boolean = false,
    val teamSearchQuery: String = "",
    val selectedTeamDivisionId: String? = null,
    val selectedTeamSort: TeamSortMode = TeamSortMode.POINTS,
    val onlyFavoriteTeamsInDirectory: Boolean = false,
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
    val filters: FilterState = FilterState(),
    val isDetailRefreshing: Boolean = false
) {
    val isRefreshing: Boolean get() = syncState is SyncState.Syncing
    val hasAnyData: Boolean get() = matches.isNotEmpty() || standings.isNotEmpty() || players.isNotEmpty() || teams.isNotEmpty()
    val allMatchesCount: Int get() = matches.size
    val upcomingMatchesCount: Int get() = matches.count { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED }
    val liveMatchesCount: Int get() = matches.count { it.status == MatchStatus.LIVE }
    val finishedMatchesCount: Int get() = matches.count { it.status == MatchStatus.FINISHED }

    val availableArenas: List<String>
        get() = matches.map { it.arenaName }.filter { it.isNotBlank() }.distinct().sorted()

    private val tabScopedMatches: List<HockeyMatch>
        get() = when (filters.selectedMatchTab) {
            MatchTab.ALL -> matches.sortedWith { a, b ->
                val rankA = when (a.status) {
                    MatchStatus.LIVE -> 0
                    MatchStatus.UPCOMING, MatchStatus.POSTPONED -> 1
                    MatchStatus.FINISHED -> 2
                }
                val rankB = when (b.status) {
                    MatchStatus.LIVE -> 0
                    MatchStatus.UPCOMING, MatchStatus.POSTPONED -> 1
                    MatchStatus.FINISHED -> 2
                }
                if (rankA != rankB) {
                    rankA.compareTo(rankB)
                } else if (rankA == 2) {
                    b.startEpochMillis.compareTo(a.startEpochMillis)
                } else {
                    a.startEpochMillis.compareTo(b.startEpochMillis)
                }
            }
            MatchTab.UPCOMING -> matches
                .filter { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED }
                .sortedBy { it.startEpochMillis }
            MatchTab.LIVE -> matches
                .filter { it.status == MatchStatus.LIVE }
                .sortedBy { it.startEpochMillis }
            MatchTab.PAST -> matches
                .filter { it.status == MatchStatus.FINISHED }
                .sortedByDescending { it.startEpochMillis }
        }

    val availableDatesForTab: List<Pair<String, Int>>
        get() = tabScopedMatches
            .groupBy { it.dateLabel }
            .entries
            .map { it.key to it.value.size }

    val matchCountsByDateForTab: Map<String, Int>
        get() = tabScopedMatches
            .groupingBy { it.dateLabel }
            .eachCount()

    val matchCountsByDateAll: Map<String, Int>
        get() = matches
            .groupingBy { it.dateLabel }
            .eachCount()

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

    val groupedFilteredMatchesByDivision: List<Pair<Division, List<HockeyMatch>>>
        get() {
            val divById = divisions.associateBy { it.id }
            return filteredMatches
                .groupBy { it.divisionId.ifBlank { it.divisionName } }
                .entries
                .map { (key, list) ->
                    val first = list.first()
                    val div = divById[first.divisionId] ?: Division(
                        id = key,
                        name = first.divisionName.ifBlank { "ЧЛХЛ" }
                    )
                    div to list
                }
                .sortedWith(
                    compareBy<Pair<Division, List<HockeyMatch>>> {
                        ChlhlSiteConfig.divisionSortOrder(it.first.name)
                    }.thenBy { it.first.name }
                )
        }

    val activeLeagueDivisionId: String?
        get() = filters.selectedLeagueDivisionId
            ?: divisions.firstOrNull { div -> standings.any { it.divisionId == div.id } }?.id
            ?: divisions.firstOrNull()?.id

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

    fun standingsForDivision(divisionId: String): List<StandingRow> =
        standings.filter { it.divisionId == divisionId }.sortedBy { it.rank }

    fun recentFormForTeam(teamId: String, limit: Int = 5): List<String> {
        val fromTeam = teams.firstOrNull { it.id == teamId }?.recentForm.orEmpty()
        if (fromTeam.isNotEmpty()) return fromTeam.take(limit)
        return matches
            .filter { it.status == MatchStatus.FINISHED && (it.homeTeamId == teamId || it.awayTeamId == teamId) }
            .sortedByDescending { it.startEpochMillis }
            .take(limit)
            .mapNotNull { m ->
                val h = m.homeScore ?: return@mapNotNull null
                val a = m.awayScore ?: return@mapNotNull null
                val isHome = m.homeTeamId == teamId
                val teamScore = if (isHome) h else a
                val oppScore = if (isHome) a else h
                when {
                    teamScore > oppScore -> "В"
                    teamScore < oppScore -> "П"
                    else -> "Н"
                }
            }
    }

    fun headToHeadMatches(teamAId: String, teamBId: String): List<HockeyMatch> {
        if (teamAId.isBlank() || teamBId.isBlank()) return emptyList()
        return matches
            .filter { m ->
                m.status == MatchStatus.FINISHED && (
                    (m.homeTeamId == teamAId && m.awayTeamId == teamBId) ||
                        (m.homeTeamId == teamBId && m.awayTeamId == teamAId)
                    )
            }
            .sortedByDescending { it.startEpochMillis }
    }

    val allTeamOverviews: List<TeamOverview>
        get() {
            val standingByTeamId = standings.associateBy { it.teamId }
            val teamMap = linkedMapOf<String, Team>()
            teams.forEach { teamMap[it.id] = it }
            standings.forEach { row ->
                if (row.teamId !in teamMap) {
                    teamMap[row.teamId] = Team(
                        id = row.teamId,
                        name = row.teamName,
                        logoUrl = row.teamLogoUrl,
                        divisionId = row.divisionId,
                        divisionName = row.divisionName,
                        rank = row.rank,
                        points = row.points
                    )
                }
            }
            matches.forEach { m ->
                if (m.homeTeamId.isNotBlank() && m.homeTeamId !in teamMap) {
                    teamMap[m.homeTeamId] = Team(
                        id = m.homeTeamId,
                        name = m.homeTeamName,
                        logoUrl = m.homeTeamLogoUrl,
                        divisionId = m.divisionId,
                        divisionName = m.divisionName
                    )
                }
                if (m.awayTeamId.isNotBlank() && m.awayTeamId !in teamMap) {
                    teamMap[m.awayTeamId] = Team(
                        id = m.awayTeamId,
                        name = m.awayTeamName,
                        logoUrl = m.awayTeamLogoUrl,
                        divisionId = m.divisionId,
                        divisionName = m.divisionName
                    )
                }
            }
            players.forEach { p ->
                if (p.currentTeamId.isNotBlank() && p.currentTeamId != "team_unknown" && p.currentTeamId !in teamMap) {
                    teamMap[p.currentTeamId] = Team(
                        id = p.currentTeamId,
                        name = p.currentTeamName,
                        divisionId = p.divisionId,
                        divisionName = p.divisionName
                    )
                }
            }

            val rosterCountByTeam = players.groupingBy { it.currentTeamId }.eachCount()
            val rosterCountByNormKey = players
                .filter { it.currentTeamName.isNotBlank() && it.currentTeamName != "Команда не указана" }
                .groupingBy { ChlhlSiteConfig.normalizeTeamIdKey(it.currentTeamName) }
                .eachCount()
            val favIds = favoriteTeamIds

            return teamMap.values.map { rawTeam ->
                val standing = standingByTeamId[rawTeam.id]
                val teamMatches = matches.filter { it.homeTeamId == rawTeam.id || it.awayTeamId == rawTeam.id }
                val upcoming = teamMatches
                    .filter { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.LIVE || it.status == MatchStatus.POSTPONED }
                    .minByOrNull { it.startEpochMillis }
                val finishedDesc = teamMatches
                    .filter { it.status == MatchStatus.FINISHED }
                    .sortedByDescending { it.startEpochMillis }

                val computedForm = if (rawTeam.recentForm.isNotEmpty()) {
                    rawTeam.recentForm.take(5)
                } else {
                    finishedDesc.take(5).mapNotNull { m ->
                        val h = m.homeScore ?: return@mapNotNull null
                        val a = m.awayScore ?: return@mapNotNull null
                        val isHome = m.homeTeamId == rawTeam.id
                        val teamScore = if (isHome) h else a
                        val oppScore = if (isHome) a else h
                        when {
                            teamScore > oppScore -> "В"
                            teamScore < oppScore -> "П"
                            else -> "Н"
                        }
                    }
                }

                TeamOverview(
                    team = rawTeam.copy(
                        rank = standing?.rank ?: rawTeam.rank,
                        points = standing?.points ?: rawTeam.points,
                        divisionId = standing?.divisionId?.ifBlank { rawTeam.divisionId } ?: rawTeam.divisionId,
                        divisionName = standing?.divisionName?.ifBlank { rawTeam.divisionName } ?: rawTeam.divisionName
                    ),
                    standing = standing,
                    isFavorite = rawTeam.id in favIds,
                    rosterCount = rosterCountByTeam[rawTeam.id]
                        ?: rosterCountByNormKey[ChlhlSiteConfig.normalizeTeamIdKey(rawTeam.name)]
                        ?: 0,
                    upcomingMatch = upcoming,
                    lastFinishedMatch = finishedDesc.firstOrNull(),
                    recentForm = computedForm
                )
            }
        }

    val filteredTeamOverviews: List<TeamOverview>
        get() {
            val query = normalizeTeamQuery(filters.teamSearchQuery)
            val filtered = allTeamOverviews.filter { overview ->
                val matchesDiv = filters.selectedTeamDivisionId == null ||
                    overview.team.divisionId == filters.selectedTeamDivisionId
                val matchesFav = !filters.onlyFavoriteTeamsInDirectory || overview.isFavorite
                val matchesQuery = query.isEmpty() ||
                    normalizeTeamQuery(overview.team.name).contains(query) ||
                    normalizeTeamQuery(overview.team.divisionName).contains(query)
                matchesDiv && matchesFav && matchesQuery
            }

            return when (filters.selectedTeamSort) {
                TeamSortMode.POINTS -> filtered.sortedWith(
                    compareByDescending<TeamOverview> { it.points }
                        .thenByDescending { it.goalDiff }
                        .thenBy { it.rank ?: Int.MAX_VALUE }
                        .thenBy { it.team.name }
                )
                TeamSortMode.WINS -> filtered.sortedWith(
                    compareByDescending<TeamOverview> { it.totalWins }
                        .thenByDescending { it.winRatePercent }
                        .thenByDescending { it.points }
                        .thenBy { it.team.name }
                )
                TeamSortMode.ATTACK -> filtered.sortedWith(
                    compareByDescending<TeamOverview> { it.goalsFor }
                        .thenByDescending { it.goalsForPerGame }
                        .thenBy { it.team.name }
                )
                TeamSortMode.DEFENSE -> filtered.sortedWith(
                    compareBy<TeamOverview> { if (it.gamesPlayed > 0) 0 else 1 }
                        .thenBy { it.goalsAgainstPerGame }
                        .thenBy { it.goalsAgainst }
                        .thenBy { it.team.name }
                )
                TeamSortMode.NAME -> filtered.sortedBy { it.team.name.lowercase() }
            }
        }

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
    private val detailRefreshing = MutableStateFlow(false)

    private val _refreshEvents = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val refreshEvents: SharedFlow<String> = _refreshEvents.asSharedFlow()

    private val coreSnapshot = combine(
        repository.divisions,
        repository.teams,
        repository.standings,
        repository.matches,
        repository.players
    ) { divisions, teams, standings, matches, players ->
        LeagueCoreSnapshot(
            divisions = ChlhlSiteConfig.sortDivisions(divisions),
            teams = teams,
            standings = standings,
            matches = matches,
            players = players
        )
    }

    private val uiControls = combine(filterState, detailRefreshing) { filters, isDetailBusy ->
        filters to isDetailBusy
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreSnapshot,
        repository.favoriteTeams,
        repository.userPreferences,
        repository.syncState,
        uiControls
    ) { core, favTeams, prefs, sync, (filters, isDetailBusy) ->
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
            filters = filters,
            isDetailRefreshing = isDetailBusy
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
            val ok = repository.refreshAll(force = true)
            if (ok) {
                _refreshEvents.tryEmit("Данные ЧЛХЛ обновлены")
            }
        }
    }

    fun refreshStandings() {
        viewModelScope.launch {
            repository.syncStandingsOnly().onSuccess { count ->
                val message = if (count > 0) {
                    "Турнирная таблица обновлена ($count команд)"
                } else {
                    "Турнирная таблица обновлена"
                }
                _refreshEvents.tryEmit(message)
            }
        }
    }

    fun refreshMatchDetail(match: HockeyMatch) {
        viewModelScope.launch {
            detailRefreshing.value = true
            try {
                repository.refreshMatchDetail(match).fold(
                    onSuccess = { _refreshEvents.tryEmit("Протокол матча обновлён") },
                    onFailure = { err ->
                        _refreshEvents.tryEmit(err.message ?: "Не удалось обновить протокол матча")
                    }
                )
            } finally {
                detailRefreshing.value = false
            }
        }
    }

    fun refreshPlayerDetail(player: Player) {
        viewModelScope.launch {
            detailRefreshing.value = true
            try {
                repository.refreshPlayerDetail(player).fold(
                    onSuccess = { _refreshEvents.tryEmit("Профиль игрока обновлён") },
                    onFailure = { err ->
                        _refreshEvents.tryEmit(err.message ?: "Не удалось обновить профиль игрока")
                    }
                )
            } finally {
                detailRefreshing.value = false
            }
        }
    }

    fun refreshTeamDetail(team: Team) {
        viewModelScope.launch {
            detailRefreshing.value = true
            try {
                repository.refreshTeamDetail(team).fold(
                    onSuccess = { _refreshEvents.tryEmit("Состав и статистика команды обновлены") },
                    onFailure = { err ->
                        _refreshEvents.tryEmit(err.message ?: "Не удалось обновить состав команды")
                    }
                )
            } finally {
                detailRefreshing.value = false
            }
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

    fun updateTeamSearch(query: String) {
        filterState.update { it.copy(teamSearchQuery = query) }
    }

    fun selectTeamDivision(divisionId: String?) {
        filterState.update { it.copy(selectedTeamDivisionId = divisionId) }
    }

    fun selectTeamSort(sort: TeamSortMode) {
        filterState.update { it.copy(selectedTeamSort = sort) }
    }

    fun toggleOnlyFavoriteTeamsInDirectory() {
        filterState.update { it.copy(onlyFavoriteTeamsInDirectory = !it.onlyFavoriteTeamsInDirectory) }
    }

    fun clearTeamFilters() {
        filterState.update {
            it.copy(
                teamSearchQuery = "",
                selectedTeamDivisionId = null,
                onlyFavoriteTeamsInDirectory = false
            )
        }
    }

    fun selectLeagueDivision(divisionId: String?) {
        filterState.update { it.copy(selectedLeagueDivisionId = divisionId) }
    }

    fun openLeagueDivision(divisionId: String) {
        filterState.update {
            it.copy(
                selectedLeagueDivisionId = divisionId,
                selectedLeagueSubTab = LeagueSubTab.STANDINGS
            )
        }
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

    fun toggleFavoriteTeam(team: Team) {
        viewModelScope.launch {
            repository.toggleFavoriteTeam(
                teamId = team.id,
                teamName = team.name,
                teamLogoUrl = team.logoUrl,
                divisionId = team.divisionId,
                divisionName = team.divisionName
            )
        }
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

    fun setMatchNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setMatchNotificationsEnabled(enabled) }
    }

    fun setFinishedMatchNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setFinishedMatchNotificationsEnabled(enabled) }
    }

    fun setNotificationLeadMinutes(minutes: Int) {
        viewModelScope.launch { repository.setNotificationLeadMinutes(minutes) }
    }

    fun setNotificationCheckIntervalMinutes(minutes: Int) {
        viewModelScope.launch { repository.setNotificationCheckIntervalMinutes(minutes) }
    }

    fun notifyUserMessage(message: String) {
        _refreshEvents.tryEmit(message)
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
