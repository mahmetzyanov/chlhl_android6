package com.example

import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchEvent
import com.example.data.model.MatchEventType
import com.example.data.model.MatchStatus
import com.example.data.model.PeriodScore
import com.example.data.model.Player
import com.example.data.model.PlayerAchievement
import com.example.data.model.PlayerCareerEntry
import com.example.data.model.PlayerPosition
import com.example.data.model.StickHand
import com.example.data.repository.CachePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachePolicyAndMapperTest {

    @Test
    fun cachePolicy_returnsStaleWhenNeverSyncedOrOlderThanOneHour() {
        val now = 1_760_000_000_000L
        assertTrue(CachePolicy.isCacheStale(lastSyncMillis = 0L, nowMillis = now))
        assertTrue(CachePolicy.isCacheStale(lastSyncMillis = now - CachePolicy.HOURLY_TTL_MILLIS, nowMillis = now))
        assertTrue(CachePolicy.isCacheStale(lastSyncMillis = now - CachePolicy.HOURLY_TTL_MILLIS - 1_000L, nowMillis = now))
        assertFalse(CachePolicy.isCacheStale(lastSyncMillis = now - (59L * 60L * 1000L), nowMillis = now))
    }

    @Test
    fun roomMappers_preserveMatchProtocolAndPlayerDossierRoundTrip() {
        val match = HockeyMatch(
            id = "m_10",
            divisionId = "d_1",
            divisionName = "Премьер",
            homeTeamId = "t_1",
            homeTeamName = "Трактор-Л",
            awayTeamId = "t_2",
            awayTeamName = "Металлург-Л",
            startEpochMillis = 1_760_000_000_000L,
            dateLabel = "29.11.2026",
            timeLabel = "19:00",
            arenaName = "ЛД «Трактор»",
            status = MatchStatus.FINISHED,
            homeScore = 3,
            awayScore = 2,
            periodScores = listOf(PeriodScore("1П", 1, 1), PeriodScore("2П", 2, 1)),
            events = listOf(
                MatchEvent(
                    period = "1П",
                    time = "05:12",
                    type = MatchEventType.GOAL,
                    teamName = "Трактор-Л",
                    primaryPlayerName = "Иван Петров",
                    assistPlayerNames = listOf("Олег Смирнов"),
                    strengthTag = "РАВ"
                )
            )
        )
        assertEquals(match, match.toEntity().toDomain())

        val player = Player(
            id = "p_1",
            fullName = "Иван Петров",
            jerseyNumber = 77,
            position = PlayerPosition.DEFENSEMAN,
            stickHand = StickHand.RIGHT,
            heightCm = 188,
            weightKg = 92,
            currentTeamId = "t_1",
            currentTeamName = "Трактор-Л",
            gamesPlayed = 10,
            goals = 3,
            assists = 7,
            points = 10,
            penaltyMinutes = 14,
            careerHistory = listOf(PlayerCareerEntry(season = "2024/25", teamName = "Сталь", gamesPlayed = 15, goals = 4, assists = 5, points = 9)),
            achievements = listOf(PlayerAchievement(title = "Лучший защитник", season = "2024/25"))
        )
        assertEquals(player, player.toEntity().toDomain())
    }
}
