package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
enum class MatchStatus {
    UPCOMING,
    LIVE,
    FINISHED,
    POSTPONED
}

@Serializable
enum class MatchEventType {
    GOAL,
    PENALTY,
    OTHER
}

@Serializable
enum class PlayerPosition(val displayNameRu: String, val shortLabelRu: String) {
    GOALIE("Вратарь", "ВР"),
    DEFENSEMAN("Защитник", "ЗЩ"),
    FORWARD("Нападающий", "НП"),
    UNKNOWN("Игрок", "ИГ")
}

@Serializable
enum class StickHand(val displayNameRu: String) {
    LEFT("Левый"),
    RIGHT("Правый"),
    UNKNOWN("—")
}

enum class LeaderboardCategory(val titleRu: String) {
    SCORERS("Бомбардиры"),
    SNIPERS("Снайперы"),
    ASSISTS("Ассистенты"),
    PENALTIES("Штрафники")
}

@Serializable
data class Division(
    val id: String,
    val name: String,
    val seasonName: String = ""
)

@Serializable
data class PeriodScore(
    val label: String,
    val homeGoals: Int,
    val awayGoals: Int
)

@Serializable
data class MatchEvent(
    val period: String,
    val time: String,
    val type: MatchEventType,
    val teamName: String,
    val primaryPlayerName: String,
    val primaryPlayerId: String? = null,
    val assistPlayerNames: List<String> = emptyList(),
    val strengthTag: String = "",
    val penaltyMinutes: Int? = null,
    val description: String = ""
)

@Serializable
data class HockeyMatch(
    val id: String,
    val divisionId: String,
    val divisionName: String,
    val homeTeamId: String,
    val homeTeamName: String,
    val homeTeamLogoUrl: String? = null,
    val awayTeamId: String,
    val awayTeamName: String,
    val awayTeamLogoUrl: String? = null,
    val startEpochMillis: Long,
    val dateLabel: String,
    val timeLabel: String,
    val arenaName: String,
    val arenaAddress: String = "",
    val status: MatchStatus,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val periodScores: List<PeriodScore> = emptyList(),
    val events: List<MatchEvent> = emptyList(),
    val sourceUrl: String = ""
)

@Serializable
data class Team(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val divisionId: String,
    val divisionName: String,
    val rank: Int? = null,
    val points: Int? = null,
    val recentForm: List<String> = emptyList(),
    val sourceUrl: String = ""
)

@Serializable
data class FavoriteTeam(
    val teamId: String,
    val teamName: String,
    val teamLogoUrl: String? = null,
    val divisionId: String = "",
    val divisionName: String = "",
    val addedAtMillis: Long = 0L
)

@Serializable
data class StandingRow(
    val id: String,
    val divisionId: String,
    val divisionName: String,
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogoUrl: String? = null,
    val gamesPlayed: Int,
    val wins: Int,
    val overtimeWins: Int = 0,
    val losses: Int,
    val overtimeLosses: Int = 0,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val isPlayoffZone: Boolean = false
) {
    val goalDiff: Int get() = goalsFor - goalsAgainst
}

@Serializable
data class PlayerCareerEntry(
    val season: String,
    val teamName: String,
    val teamId: String? = null,
    val divisionName: String = "",
    val gamesPlayed: Int = 0,
    val goals: Int = 0,
    val assists: Int = 0,
    val points: Int = 0,
    val penaltyMinutes: Int = 0
)

@Serializable
data class PlayerAchievement(
    val title: String,
    val season: String = "",
    val detail: String = ""
)

@Serializable
data class PlayerGameLog(
    val matchId: String? = null,
    val dateLabel: String,
    val opponentName: String,
    val goals: Int = 0,
    val assists: Int = 0,
    val penaltyMinutes: Int = 0
)

@Serializable
data class Player(
    val id: String,
    val fullName: String,
    val photoUrl: String? = null,
    val jerseyNumber: Int? = null,
    val position: PlayerPosition = PlayerPosition.UNKNOWN,
    val stickHand: StickHand = StickHand.UNKNOWN,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val birthDate: String? = null,
    val age: Int? = null,
    val sportStatus: String? = null,
    val currentTeamId: String,
    val currentTeamName: String,
    val divisionId: String = "",
    val divisionName: String = "",
    val gamesPlayed: Int = 0,
    val goals: Int = 0,
    val assists: Int = 0,
    val points: Int = 0,
    val penaltyMinutes: Int = 0,
    val plusMinus: Int? = null,
    val goalsAgainst: Int? = null,
    val goalsAgainstAvg: Double? = null,
    val savePercentage: Double? = null,
    val shutouts: Int? = null,
    val careerHistory: List<PlayerCareerEntry> = emptyList(),
    val achievements: List<PlayerAchievement> = emptyList(),
    val recentGames: List<PlayerGameLog> = emptyList(),
    val sourceUrl: String = ""
) {
    val pointsPerGame: Double
        get() = if (gamesPlayed > 0) points.toDouble() / gamesPlayed else 0.0
}

data class UserPreferences(
    val favoriteTeamIds: Set<String> = emptySet(),
    val favoritePlayerIds: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val autoSyncHourly: Boolean = true,
    val lastSyncMillis: Long = 0L,
    val siteBaseUrl: String = "https://www.chlhl.ru",
    val matchNotificationsEnabled: Boolean = false,
    val finishedMatchNotificationsEnabled: Boolean = false,
    val notificationLeadMinutes: Int = 120,
    val notificationCheckIntervalMinutes: Int = 30
)

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Success(val syncedAtMillis: Long) : SyncState
    data class Error(val message: String, val failedAtMillis: Long) : SyncState
}

data class LeagueDataset(
    val divisions: List<Division>,
    val teams: List<Team>,
    val standings: List<StandingRow>,
    val matches: List<HockeyMatch>,
    val players: List<Player>
)
