package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Division
import com.example.data.model.FavoriteTeam
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchEvent
import com.example.data.model.MatchStatus
import com.example.data.model.PeriodScore
import com.example.data.model.Player
import com.example.data.model.PlayerAchievement
import com.example.data.model.PlayerCareerEntry
import com.example.data.model.PlayerGameLog
import com.example.data.model.PlayerPosition
import com.example.data.model.StandingRow
import com.example.data.model.StickHand
import com.example.data.model.Team
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val roomJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Entity(tableName = "divisions")
data class DivisionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val seasonName: String
)

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val logoUrl: String?,
    val divisionId: String,
    val divisionName: String,
    val rank: Int?,
    val points: Int?,
    val recentFormJson: String,
    val sourceUrl: String
)

@Entity(tableName = "standings")
data class StandingEntity(
    @PrimaryKey val id: String,
    val divisionId: String,
    val divisionName: String,
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamLogoUrl: String?,
    val gamesPlayed: Int,
    val wins: Int,
    val overtimeWins: Int,
    val losses: Int,
    val overtimeLosses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val isPlayoffZone: Boolean
)

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val divisionId: String,
    val divisionName: String,
    val homeTeamId: String,
    val homeTeamName: String,
    val homeTeamLogoUrl: String?,
    val awayTeamId: String,
    val awayTeamName: String,
    val awayTeamLogoUrl: String?,
    val startEpochMillis: Long,
    val dateLabel: String,
    val timeLabel: String,
    val arenaName: String,
    val arenaAddress: String,
    val status: String,
    val homeScore: Int?,
    val awayScore: Int?,
    val periodScoresJson: String,
    val eventsJson: String,
    val sourceUrl: String
)

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val photoUrl: String?,
    val jerseyNumber: Int?,
    val position: String,
    val stickHand: String,
    val heightCm: Int?,
    val weightKg: Int?,
    val birthDate: String?,
    val age: Int?,
    val sportStatus: String?,
    val currentTeamId: String,
    val currentTeamName: String,
    val divisionId: String,
    val divisionName: String,
    val gamesPlayed: Int,
    val goals: Int,
    val assists: Int,
    val points: Int,
    val penaltyMinutes: Int,
    val plusMinus: Int?,
    val goalsAgainst: Int?,
    val goalsAgainstAvg: Double?,
    val savePercentage: Double?,
    val shutouts: Int?,
    val careerHistoryJson: String,
    val achievementsJson: String,
    val recentGamesJson: String,
    val sourceUrl: String
)

@Entity(tableName = "favorites")
data class FavoriteTeamEntity(
    @PrimaryKey val teamId: String,
    val teamName: String,
    val teamLogoUrl: String?,
    val divisionId: String,
    val divisionName: String,
    val addedAtMillis: Long
)

fun Division.toEntity() = DivisionEntity(id = id, name = name, seasonName = seasonName)
fun DivisionEntity.toDomain() = Division(id = id, name = name, seasonName = seasonName)

fun Team.toEntity() = TeamEntity(
    id = id,
    name = name,
    logoUrl = logoUrl,
    divisionId = divisionId,
    divisionName = divisionName,
    rank = rank,
    points = points,
    recentFormJson = roomJson.encodeToString(recentForm),
    sourceUrl = sourceUrl
)

fun TeamEntity.toDomain() = Team(
    id = id,
    name = name,
    logoUrl = logoUrl,
    divisionId = divisionId,
    divisionName = divisionName,
    rank = rank,
    points = points,
    recentForm = runCatching { roomJson.decodeFromString<List<String>>(recentFormJson) }.getOrDefault(emptyList()),
    sourceUrl = sourceUrl
)

fun StandingRow.toEntity() = StandingEntity(
    id = id,
    divisionId = divisionId,
    divisionName = divisionName,
    rank = rank,
    teamId = teamId,
    teamName = teamName,
    teamLogoUrl = teamLogoUrl,
    gamesPlayed = gamesPlayed,
    wins = wins,
    overtimeWins = overtimeWins,
    losses = losses,
    overtimeLosses = overtimeLosses,
    goalsFor = goalsFor,
    goalsAgainst = goalsAgainst,
    points = points,
    isPlayoffZone = isPlayoffZone
)

fun StandingEntity.toDomain() = StandingRow(
    id = id,
    divisionId = divisionId,
    divisionName = divisionName,
    rank = rank,
    teamId = teamId,
    teamName = teamName,
    teamLogoUrl = teamLogoUrl,
    gamesPlayed = gamesPlayed,
    wins = wins,
    overtimeWins = overtimeWins,
    losses = losses,
    overtimeLosses = overtimeLosses,
    goalsFor = goalsFor,
    goalsAgainst = goalsAgainst,
    points = points,
    isPlayoffZone = isPlayoffZone
)

fun HockeyMatch.toEntity() = MatchEntity(
    id = id,
    divisionId = divisionId,
    divisionName = divisionName,
    homeTeamId = homeTeamId,
    homeTeamName = homeTeamName,
    homeTeamLogoUrl = homeTeamLogoUrl,
    awayTeamId = awayTeamId,
    awayTeamName = awayTeamName,
    awayTeamLogoUrl = awayTeamLogoUrl,
    startEpochMillis = startEpochMillis,
    dateLabel = dateLabel,
    timeLabel = timeLabel,
    arenaName = arenaName,
    arenaAddress = arenaAddress,
    status = status.name,
    homeScore = homeScore,
    awayScore = awayScore,
    periodScoresJson = roomJson.encodeToString(periodScores),
    eventsJson = roomJson.encodeToString(events),
    sourceUrl = sourceUrl
)

fun MatchEntity.toDomain() = HockeyMatch(
    id = id,
    divisionId = divisionId,
    divisionName = divisionName,
    homeTeamId = homeTeamId,
    homeTeamName = homeTeamName,
    homeTeamLogoUrl = homeTeamLogoUrl,
    awayTeamId = awayTeamId,
    awayTeamName = awayTeamName,
    awayTeamLogoUrl = awayTeamLogoUrl,
    startEpochMillis = startEpochMillis,
    dateLabel = dateLabel,
    timeLabel = timeLabel,
    arenaName = arenaName,
    arenaAddress = arenaAddress,
    status = runCatching { MatchStatus.valueOf(status) }.getOrDefault(MatchStatus.UPCOMING),
    homeScore = homeScore,
    awayScore = awayScore,
    periodScores = runCatching { roomJson.decodeFromString<List<PeriodScore>>(periodScoresJson) }.getOrDefault(emptyList()),
    events = runCatching { roomJson.decodeFromString<List<MatchEvent>>(eventsJson) }.getOrDefault(emptyList()),
    sourceUrl = sourceUrl
)

fun Player.toEntity() = PlayerEntity(
    id = id,
    fullName = fullName,
    photoUrl = photoUrl,
    jerseyNumber = jerseyNumber,
    position = position.name,
    stickHand = stickHand.name,
    heightCm = heightCm,
    weightKg = weightKg,
    birthDate = birthDate,
    age = age,
    sportStatus = sportStatus,
    currentTeamId = currentTeamId,
    currentTeamName = currentTeamName,
    divisionId = divisionId,
    divisionName = divisionName,
    gamesPlayed = gamesPlayed,
    goals = goals,
    assists = assists,
    points = points,
    penaltyMinutes = penaltyMinutes,
    plusMinus = plusMinus,
    goalsAgainst = goalsAgainst,
    goalsAgainstAvg = goalsAgainstAvg,
    savePercentage = savePercentage,
    shutouts = shutouts,
    careerHistoryJson = roomJson.encodeToString(careerHistory),
    achievementsJson = roomJson.encodeToString(achievements),
    recentGamesJson = roomJson.encodeToString(recentGames),
    sourceUrl = sourceUrl
)

fun PlayerEntity.toDomain() = Player(
    id = id,
    fullName = fullName,
    photoUrl = photoUrl,
    jerseyNumber = jerseyNumber,
    position = runCatching { PlayerPosition.valueOf(position) }.getOrDefault(PlayerPosition.UNKNOWN),
    stickHand = runCatching { StickHand.valueOf(stickHand) }.getOrDefault(StickHand.UNKNOWN),
    heightCm = heightCm,
    weightKg = weightKg,
    birthDate = birthDate,
    age = age,
    sportStatus = sportStatus,
    currentTeamId = currentTeamId,
    currentTeamName = currentTeamName,
    divisionId = divisionId,
    divisionName = divisionName,
    gamesPlayed = gamesPlayed,
    goals = goals,
    assists = assists,
    points = points,
    penaltyMinutes = penaltyMinutes,
    plusMinus = plusMinus,
    goalsAgainst = goalsAgainst,
    goalsAgainstAvg = goalsAgainstAvg,
    savePercentage = savePercentage,
    shutouts = shutouts,
    careerHistory = runCatching { roomJson.decodeFromString<List<PlayerCareerEntry>>(careerHistoryJson) }.getOrDefault(emptyList()),
    achievements = runCatching { roomJson.decodeFromString<List<PlayerAchievement>>(achievementsJson) }.getOrDefault(emptyList()),
    recentGames = runCatching { roomJson.decodeFromString<List<PlayerGameLog>>(recentGamesJson) }.getOrDefault(emptyList()),
    sourceUrl = sourceUrl
)

fun FavoriteTeam.toEntity() = FavoriteTeamEntity(
    teamId = teamId,
    teamName = teamName,
    teamLogoUrl = teamLogoUrl,
    divisionId = divisionId,
    divisionName = divisionName,
    addedAtMillis = addedAtMillis
)

fun FavoriteTeamEntity.toDomain() = FavoriteTeam(
    teamId = teamId,
    teamName = teamName,
    teamLogoUrl = teamLogoUrl,
    divisionId = divisionId,
    divisionName = divisionName,
    addedAtMillis = addedAtMillis
)
