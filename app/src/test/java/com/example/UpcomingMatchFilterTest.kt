package com.example

import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.notification.UpcomingMatchFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpcomingMatchFilterTest {

    private val baseNow = 1_750_000_000_000L

    private fun sampleMatch(
        id: String,
        homeTeamId: String = "team_a",
        awayTeamId: String = "team_b",
        offsetMinutes: Long,
        status: MatchStatus = MatchStatus.UPCOMING,
        homeScore: Int? = null,
        awayScore: Int? = null
    ) = HockeyMatch(
        id = id,
        divisionId = "div_1",
        divisionName = "Дивизион Любитель",
        homeTeamId = homeTeamId,
        homeTeamName = "Команда $homeTeamId",
        awayTeamId = awayTeamId,
        awayTeamName = "Команда $awayTeamId",
        startEpochMillis = baseNow + offsetMinutes * 60_000L,
        dateLabel = "15.10.2026",
        timeLabel = "19:30",
        arenaName = "ЛД Трактор",
        status = status,
        homeScore = homeScore,
        awayScore = awayScore
    )

    @Test
    fun selectsOnlyUpcomingFavoriteMatchesWithinLeadWindow() {
        val matches = listOf(
            sampleMatch(id = "m_soon_home", homeTeamId = "fav_1", awayTeamId = "other", offsetMinutes = 45),
            sampleMatch(id = "m_soon_away", homeTeamId = "other", awayTeamId = "fav_2", offsetMinutes = 120),
            sampleMatch(id = "m_too_far", homeTeamId = "fav_1", awayTeamId = "other", offsetMinutes = 121),
            sampleMatch(id = "m_past", homeTeamId = "fav_1", awayTeamId = "other", offsetMinutes = -10),
            sampleMatch(id = "m_other_teams", homeTeamId = "x", awayTeamId = "y", offsetMinutes = 30),
            sampleMatch(id = "m_live", homeTeamId = "fav_1", awayTeamId = "other", offsetMinutes = 10, status = MatchStatus.LIVE),
            sampleMatch(id = "m_postponed", homeTeamId = "fav_1", awayTeamId = "other", offsetMinutes = 30, status = MatchStatus.POSTPONED)
        )

        val selected = UpcomingMatchFilter.selectMatchesToNotify(
            matches = matches,
            favoriteTeamIds = setOf("fav_1", "fav_2"),
            alreadyNotifiedKeys = emptySet(),
            nowMillis = baseNow,
            leadTimeMinutes = 120
        )

        assertEquals(listOf("m_soon_home", "m_soon_away"), selected.map { it.id })
    }

    @Test
    fun skipsAlreadyNotifiedMatchesUnlessRescheduled() {
        val original = sampleMatch(id = "m1", homeTeamId = "fav_1", offsetMinutes = 60)
        val rescheduled = sampleMatch(id = "m1", homeTeamId = "fav_1", offsetMinutes = 90)
        val notifiedKeys = setOf(UpcomingMatchFilter.notificationKey(original))

        val sameSchedule = UpcomingMatchFilter.selectMatchesToNotify(
            matches = listOf(original),
            favoriteTeamIds = setOf("fav_1"),
            alreadyNotifiedKeys = notifiedKeys,
            nowMillis = baseNow,
            leadTimeMinutes = 120
        )
        assertTrue(sameSchedule.isEmpty())

        val afterReschedule = UpcomingMatchFilter.selectMatchesToNotify(
            matches = listOf(rescheduled),
            favoriteTeamIds = setOf("fav_1"),
            alreadyNotifiedKeys = notifiedKeys,
            nowMillis = baseNow,
            leadTimeMinutes = 120
        )
        assertEquals(listOf("m1"), afterReschedule.map { it.id })
    }

    @Test
    fun formatsLeadTimeAndRelativeTimeInRussian() {
        assertEquals("30 мин", UpcomingMatchFilter.formatLeadTimeRu(30))
        assertEquals("1 час", UpcomingMatchFilter.formatLeadTimeRu(60))
        assertEquals("2 часа", UpcomingMatchFilter.formatLeadTimeRu(120))
        assertEquals("6 часов", UpcomingMatchFilter.formatLeadTimeRu(360))
        assertEquals("24 часа", UpcomingMatchFilter.formatLeadTimeRu(1440))

        assertEquals("через 45 мин", UpcomingMatchFilter.formatTimeUntilMatchRu(baseNow + 45 * 60_000L, baseNow))
        assertEquals("через 1 ч 30 мин", UpcomingMatchFilter.formatTimeUntilMatchRu(baseNow + 90 * 60_000L, baseNow))
        assertEquals("через 2 ч", UpcomingMatchFilter.formatTimeUntilMatchRu(baseNow + 120 * 60_000L, baseNow))
    }

    @Test
    fun selectsNewlyFinishedFavoriteMatchesAndIgnoresOldHistory() {
        val prevLive = sampleMatch(
            id = "m_transitioned",
            homeTeamId = "fav_1",
            awayTeamId = "other",
            offsetMinutes = -120,
            status = MatchStatus.LIVE,
            homeScore = 2,
            awayScore = 2
        )
        val nowFinishedTransition = prevLive.copy(
            status = MatchStatus.FINISHED,
            homeScore = 4,
            awayScore = 2
        )
        val recentFinishedAfterBaseline = sampleMatch(
            id = "m_recent_new",
            homeTeamId = "other",
            awayTeamId = "fav_2",
            offsetMinutes = -90,
            status = MatchStatus.FINISHED,
            homeScore = 1,
            awayScore = 3
        )
        val historicalFinished = sampleMatch(
            id = "m_old",
            homeTeamId = "fav_1",
            awayTeamId = "other",
            offsetMinutes = -1_440,
            status = MatchStatus.FINISHED,
            homeScore = 5,
            awayScore = 0
        )
        val finishedNoScore = sampleMatch(
            id = "m_no_score",
            homeTeamId = "fav_1",
            awayTeamId = "other",
            offsetMinutes = -60,
            status = MatchStatus.FINISHED,
            homeScore = null,
            awayScore = null
        )
        val finishedOtherTeam = sampleMatch(
            id = "m_non_fav",
            homeTeamId = "x",
            awayTeamId = "y",
            offsetMinutes = -60,
            status = MatchStatus.FINISHED,
            homeScore = 2,
            awayScore = 1
        )

        val selected = UpcomingMatchFilter.selectFinishedMatchesToNotify(
            previousMatches = listOf(prevLive),
            currentMatches = listOf(
                nowFinishedTransition,
                recentFinishedAfterBaseline,
                historicalFinished,
                finishedNoScore,
                finishedOtherTeam
            ),
            favoriteTeamIds = setOf("fav_1", "fav_2"),
            alreadyNotifiedFinishedKeys = emptySet(),
            baselineMillis = baseNow - 30 * 60_000L,
            nowMillis = baseNow
        )

        assertEquals(listOf("m_transitioned", "m_recent_new"), selected.map { it.id })

        val notifiedKeys = selected.map { UpcomingMatchFilter.finishedNotificationKey(it) }.toSet()
        val secondPass = UpcomingMatchFilter.selectFinishedMatchesToNotify(
            previousMatches = listOf(nowFinishedTransition, recentFinishedAfterBaseline),
            currentMatches = listOf(nowFinishedTransition, recentFinishedAfterBaseline),
            favoriteTeamIds = setOf("fav_1", "fav_2"),
            alreadyNotifiedFinishedKeys = notifiedKeys,
            baselineMillis = baseNow - 30 * 60_000L,
            nowMillis = baseNow + 15 * 60_000L
        )
        assertTrue(secondPass.isEmpty())
    }

    @Test
    fun detectsPotentiallyFinishingFavoriteMatchAndFormatsHeadlines() {
        val liveFav = sampleMatch(id = "m_live", homeTeamId = "fav_1", offsetMinutes = -45, status = MatchStatus.LIVE)
        val startedUpcomingFav = sampleMatch(id = "m_started", awayTeamId = "fav_1", offsetMinutes = -110, status = MatchStatus.UPCOMING)
        val futureFav = sampleMatch(id = "m_future", homeTeamId = "fav_1", offsetMinutes = 60, status = MatchStatus.UPCOMING)

        assertTrue(UpcomingMatchFilter.hasPotentiallyFinishingFavoriteMatch(listOf(liveFav), setOf("fav_1"), baseNow))
        assertTrue(UpcomingMatchFilter.hasPotentiallyFinishingFavoriteMatch(listOf(startedUpcomingFav), setOf("fav_1"), baseNow))
        assertFalse(UpcomingMatchFilter.hasPotentiallyFinishingFavoriteMatch(listOf(futureFav), setOf("fav_1"), baseNow))

        val winMatch = sampleMatch(id = "w", homeTeamId = "fav_1", awayTeamId = "opp", offsetMinutes = -90, status = MatchStatus.FINISHED, homeScore = 5, awayScore = 2)
        val lossMatch = sampleMatch(id = "l", homeTeamId = "fav_1", awayTeamId = "opp", offsetMinutes = -90, status = MatchStatus.FINISHED, homeScore = 1, awayScore = 4)
        val tieMatch = sampleMatch(id = "t", homeTeamId = "fav_1", awayTeamId = "opp", offsetMinutes = -90, status = MatchStatus.FINISHED, homeScore = 3, awayScore = 3)

        assertEquals("Победа Команда fav_1! Команда fav_1 5:2 Команда opp", UpcomingMatchFilter.formatFinishedMatchHeadline(winMatch, setOf("fav_1")))
        assertEquals("Матч завершён: Команда fav_1 1:4 Команда opp", UpcomingMatchFilter.formatFinishedMatchHeadline(lossMatch, setOf("fav_1")))
        assertEquals("Ничья: Команда fav_1 3:3 Команда opp", UpcomingMatchFilter.formatFinishedMatchHeadline(tieMatch, setOf("fav_1")))
    }
}
