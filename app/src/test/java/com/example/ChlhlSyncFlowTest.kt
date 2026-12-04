package com.example

import com.example.data.local.ChlhlDao
import com.example.data.local.DivisionEntity
import com.example.data.local.FavoriteTeamEntity
import com.example.data.local.MatchEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.StandingEntity
import com.example.data.local.TeamEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.Division
import com.example.data.model.HockeyMatch
import com.example.data.model.LeagueDataset
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerPosition
import com.example.data.model.StandingRow
import com.example.data.model.Team
import com.example.data.remote.ChlhlScraperService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChlhlSyncFlowTest {

    private class FakeChlhlDao : ChlhlDao {
        val divisions = MutableStateFlow<List<DivisionEntity>>(emptyList())
        val teams = MutableStateFlow<List<TeamEntity>>(emptyList())
        val standings = MutableStateFlow<List<StandingEntity>>(emptyList())
        val matches = MutableStateFlow<List<MatchEntity>>(emptyList())
        val players = MutableStateFlow<List<PlayerEntity>>(emptyList())
        val favorites = MutableStateFlow<List<FavoriteTeamEntity>>(emptyList())

        override fun observeDivisions(): Flow<List<DivisionEntity>> = divisions
        override fun observeTeams(): Flow<List<TeamEntity>> = teams
        override fun observeStandings(): Flow<List<StandingEntity>> = standings
        override fun observeMatches(): Flow<List<MatchEntity>> = matches
        override fun observePlayers(): Flow<List<PlayerEntity>> = players
        override fun observeMatchById(matchId: String): Flow<MatchEntity?> = matches.map { l -> l.firstOrNull { it.id == matchId } }
        override fun observePlayerById(playerId: String): Flow<PlayerEntity?> = players.map { l -> l.firstOrNull { it.id == playerId } }
        override fun observeTeamById(teamId: String): Flow<TeamEntity?> = teams.map { l -> l.firstOrNull { it.id == teamId } }
        override fun observeFavoriteTeams(): Flow<List<FavoriteTeamEntity>> = favorites
        override fun observeFavoriteTeamIds(): Flow<List<String>> = favorites.map { list -> list.map { it.teamId } }
        override suspend fun isFavoriteTeam(teamId: String): Boolean = favorites.value.any { it.teamId == teamId }
        override suspend fun getFavoriteTeamIdsOnce(): List<String> = favorites.value.map { it.teamId }
        override suspend fun getAllDivisionsOnce(): List<DivisionEntity> = divisions.value
        override suspend fun getAllMatchesOnce(): List<MatchEntity> = matches.value
        override suspend fun getAllTeamsOnce(): List<TeamEntity> = teams.value
        override suspend fun getAllPlayersOnce(): List<PlayerEntity> = players.value
        override suspend fun getTeamById(teamId: String): TeamEntity? = teams.value.firstOrNull { it.id == teamId }
        override suspend fun getStandingByTeamId(teamId: String): StandingEntity? = standings.value.firstOrNull { it.teamId == teamId }

        override suspend fun insertDivisions(divisions: List<DivisionEntity>) { this.divisions.value = divisions }
        override suspend fun insertTeams(teams: List<TeamEntity>) { this.teams.value = teams }
        override suspend fun insertStandings(standings: List<StandingEntity>) { this.standings.value = standings }
        override suspend fun insertMatches(matches: List<MatchEntity>) { this.matches.value = matches }
        override suspend fun insertPlayers(players: List<PlayerEntity>) { this.players.value = players }
        override suspend fun upsertTeam(team: TeamEntity) {
            teams.value = teams.value.filterNot { it.id == team.id } + team
        }
        override suspend fun upsertMatch(match: MatchEntity) {
            matches.value = matches.value.filterNot { it.id == match.id } + match
        }
        override suspend fun upsertPlayer(player: PlayerEntity) {
            players.value = players.value.filterNot { it.id == player.id } + player
        }
        override suspend fun upsertPlayers(players: List<PlayerEntity>) {
            val map = this.players.value.associateBy { it.id }.toMutableMap()
            players.forEach { map[it.id] = it }
            this.players.value = map.values.toList()
        }
        override suspend fun insertFavoriteTeam(favorite: FavoriteTeamEntity) {
            favorites.value = favorites.value.filterNot { it.teamId == favorite.teamId } + favorite
        }
        override suspend fun deleteFavoriteTeam(teamId: String) {
            favorites.value = favorites.value.filterNot { it.teamId == teamId }
        }

        override suspend fun clearDivisions() { divisions.value = emptyList() }
        override suspend fun clearTeams() { teams.value = emptyList() }
        override suspend fun clearStandings() { standings.value = emptyList() }
        override suspend fun clearMatches() { matches.value = emptyList() }
        override suspend fun clearPlayers() { players.value = emptyList() }
    }

    private class FakeScraperService(
        private val dataset: LeagueDataset,
        private val teamDetails: Map<String, Pair<Team, List<Player>>> = emptyMap()
    ) : ChlhlScraperService {
        override suspend fun fetchFullSnapshot(baseUrl: String): Result<LeagueDataset> = Result.success(dataset)
        override suspend fun fetchMatches(baseUrl: String): Result<List<HockeyMatch>> = Result.success(dataset.matches)
        override suspend fun fetchStandings(baseUrl: String): Result<Pair<List<Division>, List<StandingRow>>> =
            Result.success(dataset.divisions to dataset.standings)
        override suspend fun fetchPlayers(baseUrl: String): Result<List<Player>> = Result.success(dataset.players)
        override suspend fun fetchMatchDetail(match: HockeyMatch): Result<HockeyMatch> = Result.success(match)
        override suspend fun fetchPlayerDetail(player: Player): Result<Player> = Result.success(player)
        override suspend fun fetchTeamDetail(team: Team, baseUrl: String): Result<Pair<Team, List<Player>>> =
            Result.success(teamDetails[team.id] ?: (team to dataset.players.filter { it.currentTeamId == team.id }))
    }

    @Test
    fun scraperServiceAndDao_persistMatchesAndPlayersCorrectly() = runTest {
        val sampleMatch = HockeyMatch(
            id = "m_1",
            divisionId = "d_1",
            divisionName = "Премьер",
            homeTeamId = "t_1",
            homeTeamName = "Металлург",
            awayTeamId = "t_2",
            awayTeamName = "Сталь",
            startEpochMillis = 1_760_000_000_000L,
            dateLabel = "29.11.2026",
            timeLabel = "19:30",
            arenaName = "ЛД «Трактор»",
            status = MatchStatus.UPCOMING
        )
        val samplePlayer = Player(
            id = "p_1",
            fullName = "Дмитрий Волков",
            jerseyNumber = 9,
            position = PlayerPosition.FORWARD,
            currentTeamId = "t_1",
            currentTeamName = "Металлург",
            gamesPlayed = 12,
            goals = 8,
            assists = 6,
            points = 14,
            penaltyMinutes = 4
        )
        val dataset = LeagueDataset(
            divisions = listOf(Division("d_1", "Премьер")),
            teams = listOf(Team("t_1", "Металлург", null, "d_1", "Премьер")),
            standings = listOf(StandingRow("s_1", "d_1", "Премьер", 1, "t_1", "Металлург", null, 12, 10, 0, 2, 0, 45, 20, 20, true)),
            matches = listOf(sampleMatch),
            players = listOf(samplePlayer)
        )

        val dao = FakeChlhlDao()
        val scraper = FakeScraperService(dataset)

        val matches = scraper.fetchMatches().getOrThrow()
        dao.replaceMatches(matches.map { it.toEntity() })
        assertEquals(1, dao.observeMatches().first().size)
        assertEquals("ЛД «Трактор»", dao.observeMatches().first().first().toDomain().arenaName)

        val players = scraper.fetchPlayers().getOrThrow()
        dao.replacePlayers(players.map { it.toEntity() })
        assertEquals(1, dao.observePlayers().first().size)
        assertEquals(14, dao.observePlayers().first().first().toDomain().points)

        val (divisions, standings) = scraper.fetchStandings().getOrThrow()
        dao.replaceStandings(
            divisions = divisions.map { it.toEntity() },
            teams = dataset.teams.map { it.toEntity() },
            standings = standings.map { it.toEntity() }
        )
        assertEquals(1, dao.observeStandings().first().size)
        assertEquals(20, dao.observeStandings().first().first().toDomain().points)

        dao.clearAll()
        assertTrue(dao.observeMatches().first().isEmpty())
        assertTrue(dao.observeStandings().first().isEmpty())
        assertTrue(dao.observePlayers().first().isEmpty())
    }

    @Test
    fun favoriteTeams_insertDeleteAndSurviveCacheClear() = runTest {
        val dao = FakeChlhlDao()
        val fav = FavoriteTeamEntity(
            teamId = "t_1",
            teamName = "Металлург",
            teamLogoUrl = null,
            divisionId = "d_1",
            divisionName = "Премьер",
            addedAtMillis = 1_760_000_000_000L
        )
        dao.insertFavoriteTeam(fav)
        assertTrue(dao.isFavoriteTeam("t_1"))
        assertEquals(listOf("t_1"), dao.observeFavoriteTeamIds().first())
        assertEquals("Металлург", dao.observeFavoriteTeams().first().first().toDomain().teamName)

        // Clearing cached standings/matches must not wipe user favorites
        dao.clearAll()
        assertTrue(dao.isFavoriteTeam("t_1"))

        dao.deleteFavoriteTeam("t_1")
        assertFalse(dao.isFavoriteTeam("t_1"))
        assertTrue(dao.observeFavoriteTeams().first().isEmpty())
    }

    @Test
    fun standingsSearch_filtersTeamsByNameInRealTime() {
        val rows = listOf(
            StandingRow("s_1", "d_1", "Премьер", 1, "t_1", "Металлург", null, 10, 8, 0, 2, 0, 40, 20, 16, true),
            StandingRow("s_2", "d_1", "Премьер", 2, "t_2", "Звёздный Лёд", null, 10, 7, 0, 3, 0, 35, 22, 14, true),
            StandingRow("s_3", "d_1", "Премьер", 3, "t_3", "Сталь-74", null, 10, 5, 0, 5, 0, 28, 30, 10, false)
        )
        val baseState = com.example.ui.viewmodel.MainUiState(
            divisions = listOf(Division("d_1", "Премьер")),
            standings = rows
        )

        assertEquals(3, baseState.searchedStandings.size)

        val partial = baseState.copy(
            filters = baseState.filters.copy(standingsSearchQuery = "мет")
        )
        assertEquals(listOf("Металлург"), partial.searchedStandings.map { it.teamName })

        val yoNormalized = baseState.copy(
            filters = baseState.filters.copy(standingsSearchQuery = "звездный")
        )
        assertEquals(listOf("Звёздный Лёд"), yoNormalized.searchedStandings.map { it.teamName })

        val noMatch = baseState.copy(
            filters = baseState.filters.copy(standingsSearchQuery = "несуществующая")
        )
        assertTrue(noMatch.searchedStandings.isEmpty())
    }

    @Test
    fun teamOverviews_aggregatesStatsFiltersAndSortsCorrectly() {
        val teams = listOf(
            Team("t_1", "Металлург", null, "d_1", "Премьер"),
            Team("t_2", "Сталь-74", null, "d_1", "Премьер"),
            Team("t_3", "Молния", null, "d_2", "Любитель")
        )
        val standings = listOf(
            StandingRow("s_1", "d_1", "Премьер", 1, "t_1", "Металлург", null, 10, 8, 0, 2, 0, 35, 18, 16, true),
            StandingRow("s_2", "d_1", "Премьер", 2, "t_2", "Сталь-74", null, 10, 6, 1, 3, 0, 44, 29, 14, true),
            StandingRow("s_3", "d_2", "Любитель", 1, "t_3", "Молния", null, 8, 7, 0, 1, 0, 30, 12, 14, true)
        )
        val finishedMatch = HockeyMatch(
            id = "m_done",
            divisionId = "d_1",
            divisionName = "Премьер",
            homeTeamId = "t_1",
            homeTeamName = "Металлург",
            awayTeamId = "t_2",
            awayTeamName = "Сталь-74",
            startEpochMillis = 1_760_000_000_000L,
            dateLabel = "25.11.2026",
            timeLabel = "19:00",
            arenaName = "ЛД «Трактор»",
            status = MatchStatus.FINISHED,
            homeScore = 4,
            awayScore = 2
        )
        val baseState = com.example.ui.viewmodel.MainUiState(
            divisions = listOf(Division("d_1", "Премьер"), Division("d_2", "Любитель")),
            teams = teams,
            standings = standings,
            matches = listOf(finishedMatch)
        )

        // Default POINTS sort puts Металлург first and computes recent form from finished matches
        val byPoints = baseState.filteredTeamOverviews
        assertEquals("Металлург", byPoints.first().team.name)
        assertEquals(listOf("В"), byPoints.first().recentForm)
        assertEquals(80, byPoints.first().winRatePercent)

        // ATTACK sort puts Сталь-74 (44 goals) first
        val byAttack = baseState.copy(
            filters = baseState.filters.copy(selectedTeamSort = com.example.ui.viewmodel.TeamSortMode.ATTACK)
        ).filteredTeamOverviews
        assertEquals("Сталь-74", byAttack.first().team.name)

        // DEFENSE sort puts Молния (1.5 GA/game) first
        val byDefense = baseState.copy(
            filters = baseState.filters.copy(selectedTeamSort = com.example.ui.viewmodel.TeamSortMode.DEFENSE)
        ).filteredTeamOverviews
        assertEquals("Молния", byDefense.first().team.name)

        // Division filter scopes teams strictly to selected division
        val div2Only = baseState.copy(
            filters = baseState.filters.copy(selectedTeamDivisionId = "d_2")
        ).filteredTeamOverviews
        assertEquals(listOf("Молния"), div2Only.map { it.team.name })
    }

    @Test
    fun flashscoreMatchGroupingFormAndH2h_workCorrectly() {
        val debutant = Division("div_deb", "Дебютант")
        val progressA = Division("div_pa", "Прогресс-А")
        val mLive = HockeyMatch(
            id = "m_live",
            divisionId = "div_pa",
            divisionName = "Прогресс-А",
            homeTeamId = "t_1",
            homeTeamName = "Металлург",
            awayTeamId = "t_2",
            awayTeamName = "Сталь",
            startEpochMillis = 2_000L,
            dateLabel = "04.12.2026",
            timeLabel = "20:00",
            arenaName = "ЛД «Трактор»",
            status = MatchStatus.LIVE,
            homeScore = 2,
            awayScore = 1
        )
        val mUpcoming = HockeyMatch(
            id = "m_up",
            divisionId = "div_deb",
            divisionName = "Дебютант",
            homeTeamId = "t_3",
            homeTeamName = "Восход",
            awayTeamId = "t_4",
            awayTeamName = "Искра",
            startEpochMillis = 3_000L,
            dateLabel = "05.12.2026",
            timeLabel = "19:00",
            arenaName = "Молния",
            status = MatchStatus.UPCOMING
        )
        val mFinished = HockeyMatch(
            id = "m_fin",
            divisionId = "div_pa",
            divisionName = "Прогресс-А",
            homeTeamId = "t_2",
            homeTeamName = "Сталь",
            awayTeamId = "t_1",
            awayTeamName = "Металлург",
            startEpochMillis = 1_000L,
            dateLabel = "01.12.2026",
            timeLabel = "18:30",
            arenaName = "ЛД «Трактор»",
            status = MatchStatus.FINISHED,
            homeScore = 1,
            awayScore = 4
        )
        val state = com.example.ui.viewmodel.MainUiState(
            divisions = listOf(progressA, debutant),
            matches = listOf(mFinished, mUpcoming, mLive)
        )

        // Default MatchTab.ALL orders LIVE -> UPCOMING -> FINISHED
        assertEquals(
            listOf("m_live", "m_up", "m_fin"),
            state.filteredMatches.map { it.id }
        )

        // Division grouping follows official CHLHL order (Дебютант before Прогресс-А)
        val grouped = state.groupedFilteredMatchesByDivision
        assertEquals(listOf("Дебютант", "Прогресс-А"), grouped.map { it.first.name })

        // Recent form and H2H reflect finished meetings between teams
        assertEquals(listOf("В"), state.recentFormForTeam("t_1"))
        assertEquals(listOf("П"), state.recentFormForTeam("t_2"))
        assertEquals(listOf("m_fin"), state.headToHeadMatches("t_1", "t_2").map { it.id })
    }

    @Test
    fun teamDetailRefresh_persistsRosterAndMergesStatsFromStatsPage() = runTest {
        val parser = com.example.data.remote.ChlhlHtmlParser()
        val teamId = parser.stableId("team", "Металлург")
        val unknownTeamId = parser.stableId("team", "unknown")
        val initialStatsPlayer = Player(
            id = parser.stableId("player", "Волков Дмитрий|unknown"),
            fullName = "Волков Дмитрий",
            currentTeamId = unknownTeamId,
            currentTeamName = "Команда не указана",
            divisionId = "d_1",
            divisionName = "Прогресс-А",
            gamesPlayed = 11,
            goals = 9,
            assists = 7,
            points = 16,
            penaltyMinutes = 6,
            sourceUrl = "https://www.chlhl.ru/player/77"
        )
        val rosterPlayer = Player(
            id = parser.stableId("player", "Дмитрий Волков|Металлург"),
            fullName = "Дмитрий Волков",
            jerseyNumber = 77,
            position = PlayerPosition.FORWARD,
            currentTeamId = teamId,
            currentTeamName = "Металлург",
            divisionId = "d_1",
            divisionName = "Прогресс-А",
            gamesPlayed = 0,
            goals = 0,
            assists = 0,
            points = 0,
            sourceUrl = "https://www.chlhl.ru/player/77"
        )
        val team = Team(
            id = teamId,
            name = "Металлург",
            divisionId = "d_1",
            divisionName = "Прогресс-А"
        )
        val updatedTeam = team.copy(sourceUrl = "https://www.chlhl.ru/team/10")

        val dao = FakeChlhlDao()
        dao.insertTeams(listOf(team.toEntity()))
        dao.insertPlayers(listOf(initialStatsPlayer.toEntity()))

        val scraper = FakeScraperService(
            dataset = LeagueDataset(
                divisions = listOf(Division("d_1", "Прогресс-А")),
                teams = emptyList(),
                standings = emptyList(),
                matches = emptyList(),
                players = emptyList()
            ),
            teamDetails = mapOf(teamId to (updatedTeam to listOf(rosterPlayer)))
        )

        val (fetchedTeam, fetchedRoster) = scraper.fetchTeamDetail(team).getOrThrow()
        dao.upsertTeam(fetchedTeam.toEntity())
        val existingPlayers = dao.getAllPlayersOnce().map { it.toDomain() }
        val knownTeams = dao.getAllTeamsOnce().map { it.toDomain() }
        val merged = parser.mergePlayers(existingPlayers + fetchedRoster, knownTeams)
        dao.replacePlayers(merged.map { it.toEntity() })

        val savedTeam = dao.getTeamById(teamId)?.toDomain()
        assertEquals("https://www.chlhl.ru/team/10", savedTeam?.sourceUrl)

        val savedPlayers = dao.getAllPlayersOnce().map { it.toDomain() }
        assertEquals(1, savedPlayers.size)
        val player = savedPlayers.first()
        assertEquals(teamId, player.currentTeamId)
        assertEquals("Металлург", player.currentTeamName)
        assertEquals(77, player.jerseyNumber)
        assertEquals(11, player.gamesPlayed)
        assertEquals(9, player.goals)
        assertEquals(7, player.assists)
        assertEquals(16, player.points)
        assertEquals(6, player.penaltyMinutes)

        val uiState = com.example.ui.viewmodel.MainUiState(
            divisions = listOf(Division("d_1", "Прогресс-А")),
            teams = listOf(savedTeam!!),
            players = savedPlayers
        )
        assertEquals(1, uiState.allTeamOverviews.first().rosterCount)
    }
}
