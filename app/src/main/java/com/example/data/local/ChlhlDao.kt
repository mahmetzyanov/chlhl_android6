package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChlhlDao {

    @Query("SELECT * FROM divisions ORDER BY name ASC")
    fun observeDivisions(): Flow<List<DivisionEntity>>

    @Query("SELECT * FROM teams ORDER BY divisionName ASC, name ASC")
    fun observeTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM standings ORDER BY divisionId ASC, rank ASC")
    fun observeStandings(): Flow<List<StandingEntity>>

    @Query("SELECT * FROM matches ORDER BY startEpochMillis ASC")
    fun observeMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM players ORDER BY points DESC, goals DESC, fullName ASC")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    fun observePlayerById(playerId: String): Flow<PlayerEntity?>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    fun observeTeamById(teamId: String): Flow<TeamEntity?>

    @Query("SELECT * FROM favorites ORDER BY addedAtMillis DESC")
    fun observeFavoriteTeams(): Flow<List<FavoriteTeamEntity>>

    @Query("SELECT teamId FROM favorites")
    fun observeFavoriteTeamIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE teamId = :teamId)")
    suspend fun isFavoriteTeam(teamId: String): Boolean

    @Query("SELECT teamId FROM favorites")
    suspend fun getFavoriteTeamIdsOnce(): List<String>

    @Query("SELECT * FROM divisions ORDER BY name ASC")
    suspend fun getAllDivisionsOnce(): List<DivisionEntity>

    @Query("SELECT * FROM matches ORDER BY startEpochMillis ASC")
    suspend fun getAllMatchesOnce(): List<MatchEntity>

    @Query("SELECT * FROM teams ORDER BY divisionName ASC, name ASC")
    suspend fun getAllTeamsOnce(): List<TeamEntity>

    @Query("SELECT * FROM players ORDER BY points DESC, goals DESC, fullName ASC")
    suspend fun getAllPlayersOnce(): List<PlayerEntity>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    suspend fun getTeamById(teamId: String): TeamEntity?

    @Query("SELECT * FROM standings WHERE teamId = :teamId LIMIT 1")
    suspend fun getStandingByTeamId(teamId: String): StandingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDivisions(divisions: List<DivisionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeams(teams: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStandings(standings: List<StandingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<MatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayers(players: List<PlayerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeam(team: TeamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayers(players: List<PlayerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteTeam(favorite: FavoriteTeamEntity)

    @Query("DELETE FROM favorites WHERE teamId = :teamId")
    suspend fun deleteFavoriteTeam(teamId: String)

    @Query("DELETE FROM divisions")
    suspend fun clearDivisions()

    @Query("DELETE FROM teams")
    suspend fun clearTeams()

    @Query("DELETE FROM standings")
    suspend fun clearStandings()

    @Query("DELETE FROM matches")
    suspend fun clearMatches()

    @Query("DELETE FROM players")
    suspend fun clearPlayers()

    @Transaction
    suspend fun replaceAll(
        divisions: List<DivisionEntity>,
        teams: List<TeamEntity>,
        standings: List<StandingEntity>,
        matches: List<MatchEntity>,
        players: List<PlayerEntity>
    ) {
        if (divisions.isNotEmpty()) {
            clearDivisions()
            insertDivisions(divisions)
        }
        if (teams.isNotEmpty()) {
            clearTeams()
            insertTeams(teams)
        }
        if (standings.isNotEmpty()) {
            clearStandings()
            insertStandings(standings)
        }
        if (matches.isNotEmpty()) {
            clearMatches()
            insertMatches(matches)
        }
        if (players.isNotEmpty()) {
            clearPlayers()
            insertPlayers(players)
        }
    }

    @Transaction
    suspend fun replaceMatches(matches: List<MatchEntity>) {
        if (matches.isNotEmpty()) {
            clearMatches()
            insertMatches(matches)
        }
    }

    @Transaction
    suspend fun replacePlayers(players: List<PlayerEntity>) {
        if (players.isNotEmpty()) {
            clearPlayers()
            insertPlayers(players)
        }
    }

    @Transaction
    suspend fun replaceStandings(
        divisions: List<DivisionEntity>,
        teams: List<TeamEntity>,
        standings: List<StandingEntity>
    ) {
        if (divisions.isNotEmpty()) {
            clearDivisions()
            insertDivisions(divisions)
        }
        if (teams.isNotEmpty()) {
            insertTeams(teams)
        }
        if (standings.isNotEmpty()) {
            clearStandings()
            insertStandings(standings)
        }
    }

    @Transaction
    suspend fun clearAll() {
        clearDivisions()
        clearTeams()
        clearStandings()
        clearMatches()
        clearPlayers()
    }
}
