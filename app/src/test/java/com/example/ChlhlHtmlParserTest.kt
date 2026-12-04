package com.example

import com.example.data.model.MatchEventType
import com.example.data.model.MatchStatus
import com.example.data.model.PlayerPosition
import com.example.data.model.StickHand
import com.example.data.remote.ChlhlHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChlhlHtmlParserTest {

    private val parser = ChlhlHtmlParser()
    private val baseUrl = "https://www.chlhl.ru"

    @Test
    fun parseMatches_extractsUpcomingAndFinishedMatchesWithArenaDateAndTime() {
        val html = """
            <html><body>
              <div class="match-card" data-match-id="m1">
                <span class="match-division">Дивизион Премьер</span>
                <span class="match-date">15.12.2026</span>
                <span class="match-time">19:30</span>
                <span class="match-arena">ЛД «Трактор»</span>
                <span class="arena-address">ул. 250-летия Челябинска, 38</span>
                <div class="home-team">Металлург</div>
                <div class="away-team">Уральские Медведи</div>
                <span class="match-status">Запланирован</span>
              </div>
              <div class="match-card" data-match-id="m2">
                <span class="match-division">Дивизион Премьер</span>
                <span class="match-date">10.11.2026</span>
                <span class="match-time">20:15</span>
                <span class="match-arena">ЛА «Юность»</span>
                <div class="home-team">Сталь</div>
                <div class="away-team">Торпедо ЧЛ</div>
                <div class="match-score">4 : 2</div>
                <span class="match-status">Завершён</span>
                <div class="period-score" data-period="1П">1:0</div>
                <div class="period-score" data-period="2П">2:1</div>
                <div class="period-score" data-period="3П">1:1</div>
                <div class="protocol-event goal-row">
                  <span class="period">1П</span>
                  <span class="time">12:40</span>
                  <span class="team">Сталь</span>
                  <a class="player" href="/player/1">Алексей Морозов</a>
                  <span class="assist">Дмитрий Орлов</span>
                  <span class="strength">БОЛ</span>
                </div>
                <div class="protocol-event penalty-row">
                  <span class="period">2П</span>
                  <span class="time">08:15</span>
                  <span class="team">Торпедо ЧЛ</span>
                  <span class="player">Игорь Соколов</span>
                  <span class="reason">Подножка 2 мин</span>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val matches = parser.parseMatches(html, baseUrl)
        assertEquals(2, matches.size)

        val upcoming = matches[0]
        assertEquals("m1", upcoming.id)
        assertEquals("Дивизион Премьер", upcoming.divisionName)
        assertEquals("15.12.2026", upcoming.dateLabel)
        assertEquals("19:30", upcoming.timeLabel)
        assertEquals("ЛД «Трактор»", upcoming.arenaName)
        assertEquals(MatchStatus.UPCOMING, upcoming.status)

        val finished = matches[1]
        assertEquals(MatchStatus.FINISHED, finished.status)
        assertEquals(4, finished.homeScore)
        assertEquals(2, finished.awayScore)
        assertEquals(3, finished.periodScores.size)
        assertEquals(2, finished.events.size)
        assertEquals(MatchEventType.GOAL, finished.events[0].type)
        assertEquals("Алексей Морозов", finished.events[0].primaryPlayerName)
        assertEquals(listOf("Дмитрий Орлов"), finished.events[0].assistPlayerNames)
        assertEquals(MatchEventType.PENALTY, finished.events[1].type)
        assertEquals(2, finished.events[1].penaltyMinutes)
    }

    @Test
    fun parseStandings_extractsDivisionsAndTabularMetrics() {
        val html = """
            <html><body>
              <h2>Дивизион Любитель</h2>
              <table class="standings">
                <thead>
                  <tr><th>М</th><th>Команда</th><th>И</th><th>В</th><th>ВО</th><th>П</th><th>ПО</th><th>Ш</th><th>О</th></tr>
                </thead>
                <tbody>
                  <tr class="playoff"><td>1</td><td>Искра Челябинск</td><td>12</td><td>9</td><td>1</td><td>2</td><td>0</td><td>48-21</td><td>20</td></tr>
                  <tr><td>2</td><td>Южный Урал</td><td>12</td><td>8</td><td>0</td><td>3</td><td>1</td><td>39-25</td><td>17</td></tr>
                </tbody>
              </table>
            </body></html>
        """.trimIndent()

        val (divisions, rows) = parser.parseStandings(html, baseUrl)
        assertEquals(1, divisions.size)
        assertEquals("Дивизион Любитель", divisions[0].name)
        assertEquals(2, rows.size)
        assertEquals("Искра Челябинск", rows[0].teamName)
        assertEquals(48, rows[0].goalsFor)
        assertEquals(21, rows[0].goalsAgainst)
        assertEquals(27, rows[0].goalDiff)
        assertEquals(20, rows[0].points)
        assertTrue(rows[0].isPlayoffZone)
    }

    @Test
    fun parsePlayerProfile_extractsFullBiometricsStatsCareerAndAchievements() {
        val html = """
            <html><body>
              <div class="player-profile">
                <h1>Сергей Кузнецов</h1>
                <span class="jersey-number">#19</span>
                <span class="player-team">Металлург</span>
                <dl>
                  <dt>Амплуа:</dt><dd>Нападающий</dd>
                  <dt>Рост:</dt><dd>184 см</dd>
                  <dt>Вес:</dt><dd>86 кг</dd>
                  <dt>Хват клюшки:</dt><dd>Левый</dd>
                  <dt>Дата рождения:</dt><dd>14.05.1991</dd>
                  <dt>Игры:</dt><dd>18</dd>
                  <dt>Голы:</dt><dd>14</dd>
                  <dt>Передачи:</dt><dd>11</dd>
                  <dt>Очки:</dt><dd>25</dd>
                  <dt>Штраф:</dt><dd>12</dd>
                  <dt>+/-:</dt><dd>+9</dd>
                </dl>
                <table class="career-history">
                  <thead><tr><th>Сезон</th><th>Команда</th><th>Дивизион</th><th>И</th><th>Г</th><th>П</th><th>О</th><th>ШТР</th></tr></thead>
                  <tbody>
                    <tr><td>2025/26</td><td>Металлург</td><td>Премьер</td><td>18</td><td>14</td><td>11</td><td>25</td><td>12</td></tr>
                    <tr><td>2024/25</td><td>Сталь</td><td>Любитель</td><td>22</td><td>10</td><td>15</td><td>25</td><td>8</td></tr>
                  </tbody>
                </table>
                <ul class="achievements">
                  <li class="achievement"><strong>Лучший бомбардир дивизиона</strong> <span class="season">2024/25</span></li>
                </ul>
              </div>
            </body></html>
        """.trimIndent()

        val player = parser.parsePlayerProfile(html, "$baseUrl/player/19")
        assertNotNull(player)
        player!!
        assertEquals("Сергей Кузнецов", player.fullName)
        assertEquals(19, player.jerseyNumber)
        assertEquals("Металлург", player.currentTeamName)
        assertEquals(PlayerPosition.FORWARD, player.position)
        assertEquals(StickHand.LEFT, player.stickHand)
        assertEquals(184, player.heightCm)
        assertEquals(86, player.weightKg)
        assertEquals("14.05.1991", player.birthDate)
        assertEquals(18, player.gamesPlayed)
        assertEquals(14, player.goals)
        assertEquals(11, player.assists)
        assertEquals(25, player.points)
        assertEquals(12, player.penaltyMinutes)
        assertEquals(9, player.plusMinus)
        assertEquals(2, player.careerHistory.size)
        assertEquals("Сталь", player.careerHistory[1].teamName)
        assertEquals(1, player.achievements.size)
        assertEquals("Лучший бомбардир дивизиона", player.achievements[0].title)
    }

    @Test
    fun discoverNavigationLinks_findsCalendarStandingsAndPlayersLinks() {
        val html = """
            <html><body>
              <nav>
                <a href="/calendar">Календарь матчей</a>
                <a href="/tables">Турнирная таблица</a>
                <a href="/stats">Статистика игроков</a>
              </nav>
            </body></html>
        """.trimIndent()

        val links = parser.discoverNavigationLinks(html, baseUrl)
        assertTrue(links.calendarUrls.contains("https://www.chlhl.ru/calendar"))
        assertTrue(links.standingsUrls.contains("https://www.chlhl.ru/tables"))
        assertTrue(links.playersUrls.contains("https://www.chlhl.ru/stats"))
    }

    @Test
    fun parseMatches_handlesRussianMonthNamesAndTeamLinks() {
        val html = """
            <html><body>
              <div class="match-card" data-match-id="m_rus">
                <span class="match-division">Дивизион Старт</span>
                <span class="match-date">29 ноября 2026</span>
                <span class="match-time">18:45</span>
                <span class="match-arena">ЛД «Молния»</span>
                <div class="home-team"><a href="/team/traktor">Трактор-Л</a></div>
                <div class="away-team"><a href="/team/iskra">Искра</a></div>
              </div>
            </body></html>
        """.trimIndent()

        val matches = parser.parseMatches(html, baseUrl)
        assertEquals(1, matches.size)
        assertEquals("29.11.2026", matches[0].dateLabel)
        assertEquals("18:45", matches[0].timeLabel)

        val teams = parser.discoverTeamPageUrls(html, baseUrl)
        assertEquals(2, teams.size)
        assertEquals("https://www.chlhl.ru/team/traktor", teams[0].first)
    }

    @Test
    fun parseStandings_supportsSeparateGoalsForAndAgainstColumns() {
        val html = """
            <html><body>
              <h3>Дивизион Мастер</h3>
              <table class="league-table">
                <thead>
                  <tr><th>№</th><th>Команда</th><th>И</th><th>В</th><th>П</th><th>ЗШ</th><th>ПШ</th><th>О</th></tr>
                </thead>
                <tbody>
                  <tr><td>1</td><td>Челябинские Тигры</td><td>10</td><td>8</td><td>2</td><td>42</td><td>19</td><td>16</td></tr>
                </tbody>
              </table>
            </body></html>
        """.trimIndent()

        val (divisions, rows) = parser.parseStandings(html, baseUrl)
        assertEquals(1, divisions.size)
        assertEquals("Дивизион Мастер", divisions[0].name)
        assertEquals(1, rows.size)
        assertEquals(42, rows[0].goalsFor)
        assertEquals(19, rows[0].goalsAgainst)
        assertEquals(23, rows[0].goalDiff)
        assertEquals(16, rows[0].points)
    }

    @Test
    fun discoverDivisionLinks_findsAllEightOfficialChlhlDivisionsInOrder() {
        val html = """
            <html><body>
              <nav class="menu">
                <a href="/div/veteran">Ветеран</a>
                <a href="/div/master">Разрядник &amp; Мастер</a>
                <a href="/div/lubitel-a">Любитель-А</a>
                <a href="/div/lubitel-b">Любитель-Б</a>
                <a href="/div/progress">Прогресс</a>
                <a href="/div/progress-a">Прогресс-А</a>
                <a href="/div/progress-b">Прогресс-Б</a>
                <a href="/div/debutant">Дебютант</a>
              </nav>
            </body></html>
        """.trimIndent()

        val links = parser.discoverDivisionLinks(html, baseUrl)
        assertEquals(
            listOf(
                "Дебютант",
                "Прогресс-Б",
                "Прогресс-А",
                "Прогресс",
                "Любитель-Б",
                "Любитель-А",
                "Разрядник & Мастер",
                "Ветеран"
            ),
            links.map { it.name }
        )
    }

    @Test
    fun discoverDivisionLinks_supportsSelectDropdownWithFormQueryParams() {
        val html = """
            <html><body>
              <form action="/standings" method="get">
                <select name="division">
                  <option value="1">Дебютант</option>
                  <option value="2">Прогресс-Б</option>
                  <option value="3">Прогресс-А</option>
                  <option value="4">Прогресс</option>
                  <option value="5">Любитель-Б</option>
                  <option value="6">Любитель-А</option>
                  <option value="7">Разрядник &amp; Мастер</option>
                  <option value="8">Ветеран</option>
                </select>
              </form>
            </body></html>
        """.trimIndent()

        val links = parser.discoverDivisionLinks(html, baseUrl)
        assertEquals(8, links.size)
        assertEquals("https://www.chlhl.ru/standings?division=2", links[1].url)
        assertEquals("Прогресс-Б", links[1].name)
        assertEquals("https://www.chlhl.ru/standings?division=7", links[6].url)
        assertEquals("Разрядник & Мастер", links[6].name)
    }

    @Test
    fun parseStandings_resolvesWrappedTabbedTablesWithoutGenericDivision1Fallback() {
        val html = """
            <html><body>
              <ul class="nav-tabs">
                <li><a href="#tab-deb">Дебютант</a></li>
                <li><a href="#tab-pb">Прогресс-Б</a></li>
                <li><a href="#tab-rm">Разрядник &amp; Мастер</a></li>
              </ul>
              <div class="tab-content">
                <div id="tab-deb" class="tab-pane">
                  <div class="table-responsive">
                    <table>
                      <thead><tr><th>М</th><th>Команда</th><th>И</th><th>В</th><th>П</th><th>Ш</th><th>О</th></tr></thead>
                      <tbody><tr><td>1</td><td>Ледокол</td><td>8</td><td>7</td><td>1</td><td>32-12</td><td>14</td></tr></tbody>
                    </table>
                  </div>
                </div>
                <div id="tab-pb" class="tab-pane">
                  <div class="table-responsive">
                    <table>
                      <thead><tr><th>М</th><th>Команда</th><th>И</th><th>В</th><th>П</th><th>Ш</th><th>О</th></tr></thead>
                      <tbody><tr><td>1</td><td>Уралмаш</td><td>9</td><td>8</td><td>1</td><td>41-18</td><td>16</td></tr></tbody>
                    </table>
                  </div>
                </div>
                <div id="tab-rm" class="tab-pane">
                  <div class="table-responsive">
                    <table>
                      <thead><tr><th>М</th><th>Команда</th><th>И</th><th>В</th><th>П</th><th>Ш</th><th>О</th></tr></thead>
                      <tbody><tr><td>1</td><td>Трактор-Про</td><td>10</td><td>9</td><td>1</td><td>55-20</td><td>18</td></tr></tbody>
                    </table>
                  </div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val (divisions, rows) = parser.parseStandings(html, baseUrl)
        assertEquals(listOf("Дебютант", "Прогресс-Б", "Разрядник & Мастер"), divisions.map { it.name })
        assertEquals(3, rows.size)
        assertEquals("Прогресс-Б", rows[1].divisionName)
    }

    @Test
    fun reconcileOfficialDivisions_dropsDuplicateGenericDivision1AndOrdersAllEightDivisions() {
        val genericDivId = parser.stableId("div", "Дивизион 1")
        val debDivId = parser.stableId("div", "Дебютант")
        val teamId = parser.stableId("team", "Ледокол")

        val discovered = listOf(
            com.example.data.model.Division(genericDivId, "Дивизион 1"),
            com.example.data.model.Division(debDivId, "Дебютант")
        )
        val rows = listOf(
            com.example.data.model.StandingRow("${genericDivId}_$teamId", genericDivId, "Дивизион 1", 1, teamId, "Ледокол", null, 8, 7, 0, 1, 0, 30, 10, 14, true),
            com.example.data.model.StandingRow("${debDivId}_$teamId", debDivId, "Дебютант", 1, teamId, "Ледокол", null, 8, 7, 0, 1, 0, 30, 10, 14, true)
        )

        val (finalDivs, cleanedRows) = parser.reconcileOfficialDivisions(
            discoveredDivisions = discovered,
            standings = rows,
            includeAllOfficialDivisions = true
        )

        assertEquals(
            listOf(
                "Дебютант",
                "Прогресс-Б",
                "Прогресс-А",
                "Прогресс",
                "Любитель-Б",
                "Любитель-А",
                "Разрядник & Мастер",
                "Ветеран"
            ),
            finalDivs.map { it.name }
        )
        assertEquals(1, cleanedRows.size)
        assertEquals("Дебютант", cleanedRows.first().divisionName)
    }

    @Test
    fun discoverNavigationLinks_andDivisionLinks_parseJoinSportTournamentArchive() {
        val homeHtml = """
            <html><body>
              <nav>
                <a href="/tournaments">Все дивизионы</a>
                <a href="/participants/teams">Команды</a>
                <a href="/participants/players">Игроки</a>
              </nav>
            </body></html>
        """.trimIndent()
        val navLinks = parser.discoverNavigationLinks(homeHtml, baseUrl)
        assertTrue(navLinks.tournamentsUrls.contains("https://www.chlhl.ru/tournaments"))
        assertTrue(navLinks.standingsUrls.contains("https://www.chlhl.ru/tournaments"))

        val tournamentsHtml = """
            <html><body>
              <section class="blk-tarchive">
                <a class="blk-tarchive__link" href="/tournament/108">
                  <div class="blk-tarchive__title">Ветеран</div>
                  <div class="blk-tarchive__meta">Сезон 2025/2026 · 8 команд</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/107">
                  <div class="blk-tarchive__title">Разрядник &amp; Мастер</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/106">
                  <div class="blk-tarchive__title">Любитель-А</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/105">
                  <div class="blk-tarchive__title">Любитель-Б</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/104">
                  <div class="blk-tarchive__title">Прогресс</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/103">
                  <div class="blk-tarchive__title">Прогресс-А</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/102">
                  <div class="blk-tarchive__title">Прогресс-Б</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/101">
                  <div class="blk-tarchive__title">Дебютант</div>
                </a>
                <a class="blk-tarchive__link" href="/tournament/109">
                  <div class="blk-tarchive__title">Кубок Надежды</div>
                </a>
              </section>
            </body></html>
        """.trimIndent()

        val links = parser.discoverDivisionLinks(tournamentsHtml, "$baseUrl/tournaments")
        assertEquals(
            listOf(
                "Дебютант",
                "Прогресс-Б",
                "Прогресс-А",
                "Прогресс",
                "Любитель-Б",
                "Любитель-А",
                "Разрядник & Мастер",
                "Ветеран",
                "Кубок Надежды"
            ),
            links.map { it.name }
        )
        assertEquals("https://www.chlhl.ru/tournament/101", links.first().url)
    }

    @Test
    fun parseStandings_andMatches_andPlayers_handleJoinSportTournamentPageMarkup() {
        val tournamentHtml = """
            <html><body>
              <div class="blk-tournamentheader">
                <h1 class="blk-tournamentheader__title">Открытый чемпионат ЧЛХЛ. Прогресс-Б</h1>
              </div>
              <table class="table table--table">
                <thead>
                  <tr><th>М</th><th>Команда</th><th>И</th><th>В</th><th>ВО</th><th>П</th><th>ПО</th><th>Ш</th><th>О</th></tr>
                </thead>
                <tbody>
                  <tr><td>1</td><td>Стальные Крылья</td><td>10</td><td>8</td><td>1</td><td>1</td><td>0</td><td>44 - 19</td><td>18</td></tr>
                </tbody>
              </table>
              <section class="blk-tcalendar">
                <div class="blk-tcalendar__date">22.12.2026</div>
                <div class="blk-tcalendar__unit" data-match-id="js_m1">
                  <span class="blk-tcalendar__time">20:00</span>
                  <span class="blk-tcalendar__stadium">ЛА «Трактор»</span>
                  <a class="blk-tcalendar__team" href="/team/1">Стальные Крылья</a>
                  <span class="blk-tcalendar__score">5 : 3</span>
                  <a class="blk-tcalendar__team" href="/team/2">Метеор ЧЛ</a>
                </div>
              </section>
              <div class="blk-tteams">
                <a class="blk-tteams__item" href="/team/1"><span class="blk-tteams__name">Стальные Крылья</span></a>
              </div>
              <div class="custom-table-stats">
                <div class="custom-table__line custom-table__line--head">
                  <div class="custom-table__cell">Игрок</div>
                  <div class="custom-table__cell">Команда</div>
                  <div class="custom-table__cell">И</div>
                  <div class="custom-table__cell">Г</div>
                  <div class="custom-table__cell">П</div>
                  <div class="custom-table__cell">О</div>
                </div>
                <div class="custom-table__line">
                  <div class="custom-table__cell"><a href="/player/77">Иван Петров</a></div>
                  <div class="custom-table__cell"><a href="/team/1">Стальные Крылья</a></div>
                  <div class="custom-table__cell">10</div>
                  <div class="custom-table__cell">9</div>
                  <div class="custom-table__cell">7</div>
                  <div class="custom-table__cell">16</div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val (divs, standings) = parser.parseStandings(tournamentHtml, "$baseUrl/tournament/102")
        assertEquals(listOf("Прогресс-Б"), divs.map { it.name })
        assertEquals(1, standings.size)
        assertEquals("Прогресс-Б", standings[0].divisionName)
        assertEquals(44, standings[0].goalsFor)
        assertEquals(19, standings[0].goalsAgainst)

        val matches = parser.parseMatches(tournamentHtml, "$baseUrl/tournament/102")
        assertEquals(1, matches.size)
        assertEquals("Прогресс-Б", matches[0].divisionName)
        assertEquals("22.12.2026", matches[0].dateLabel)
        assertEquals("20:00", matches[0].timeLabel)
        assertEquals("ЛА «Трактор»", matches[0].arenaName)
        assertEquals(5, matches[0].homeScore)
        assertEquals(3, matches[0].awayScore)
        assertEquals(MatchStatus.FINISHED, matches[0].status)

        val teams = parser.parseTeamsFromCards(tournamentHtml, "$baseUrl/tournament/102")
        assertEquals(1, teams.size)
        assertEquals("Стальные Крылья", teams[0].name)
        assertEquals("Прогресс-Б", teams[0].divisionName)

        val players = parser.parsePlayersList(tournamentHtml, "$baseUrl/tournament/102")
        assertEquals(1, players.size)
        assertEquals("Иван Петров", players[0].fullName)
        assertEquals("Прогресс-Б", players[0].divisionName)
        assertEquals(16, players[0].points)
    }

    @Test
    fun parsePlayersList_handlesJoinSportCustomTableBemAndTeamRosterPages() {
        val customStatsHtml = """
            <html><body>
              <div class="blk-tournamentheader">
                <h1 class="blk-tournamentheader__title">Открытый чемпионат ЧЛХЛ. Любитель-А</h1>
              </div>
              <div class="custom-table custom-table--stats">
                <div class="custom-table__head">
                  <div class="custom-table__cell">Игрок</div>
                  <div class="custom-table__cell">Команда</div>
                  <div class="custom-table__cell">И</div>
                  <div class="custom-table__cell">Ш</div>
                  <div class="custom-table__cell">П</div>
                  <div class="custom-table__cell">О</div>
                  <div class="custom-table__cell">Штр</div>
                </div>
                <div class="custom-table__row">
                  <div class="custom-table__cell custom-table__cell--player"><a href="/player/101">#17 Смирнов Алексей</a></div>
                  <div class="custom-table__cell custom-table__cell--team"><a href="/team/55"><img alt="Урал-Сталь" src="/logo.png" /></a></div>
                  <div class="custom-table__cell custom-table__cell--games">14</div>
                  <div class="custom-table__cell custom-table__cell--goals">11</div>
                  <div class="custom-table__cell custom-table__cell--assists">9</div>
                  <div class="custom-table__cell custom-table__cell--points">20</div>
                  <div class="custom-table__cell custom-table__cell--pim">8</div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val parsedStats = parser.parsePlayersList(customStatsHtml, "$baseUrl/tournament/201/stats")
        assertEquals(1, parsedStats.size)
        assertEquals("Смирнов Алексей", parsedStats[0].fullName)
        assertEquals(17, parsedStats[0].jerseyNumber)
        assertEquals("Урал-Сталь", parsedStats[0].currentTeamName)
        assertEquals("Любитель-А", parsedStats[0].divisionName)
        assertEquals(14, parsedStats[0].gamesPlayed)
        assertEquals(11, parsedStats[0].goals)
        assertEquals(9, parsedStats[0].assists)
        assertEquals(20, parsedStats[0].points)
        assertEquals(8, parsedStats[0].penaltyMinutes)

        val teamPageHtml = """
            <html><body>
              <h1 class="blk-team__title">Урал-Сталь</h1>
              <section class="team-roster">
                <h3>Вратари</h3>
                <div class="blk-tplayers__item">
                  <span class="jersey">#30</span>
                  <a href="/player/100">Орлов Игорь</a>
                </div>
                <h3>Нападающие</h3>
                <div class="blk-tplayers__item">
                  <a href="/player/101">Алексей Смирнов</a>
                  <span>№17</span>
                </div>
              </section>
            </body></html>
        """.trimIndent()

        val teamRoster = parser.parsePlayersList(
            html = teamPageHtml,
            baseUrl = "$baseUrl/team/55",
            defaultTeamName = "Урал-Сталь",
            defaultDivisionName = "Любитель-А"
        )
        assertEquals(2, teamRoster.size)
        val goalie = teamRoster.first { it.fullName == "Орлов Игорь" }
        assertEquals(PlayerPosition.GOALIE, goalie.position)
        assertEquals(30, goalie.jerseyNumber)

        val knownTeams = listOf(
            com.example.data.model.Team(
                id = parser.stableId("team", "Урал-Сталь"),
                name = "Урал-Сталь",
                divisionId = parser.stableId("div", "Любитель-А"),
                divisionName = "Любитель-А",
                sourceUrl = "$baseUrl/team/55"
            )
        )
        val teamlessStats = parsedStats.map {
            it.copy(
                id = parser.stableId("player", "${it.fullName}|unknown"),
                currentTeamId = parser.stableId("team", "unknown"),
                currentTeamName = "Команда не указана"
            )
        }
        val merged = parser.mergePlayers(teamRoster + teamlessStats, knownTeams)
        assertEquals(2, merged.size)
        val forward = merged.first { it.sourceUrl == "$baseUrl/player/101" }
        assertEquals("Урал-Сталь", forward.currentTeamName)
        assertEquals(14, forward.gamesPlayed)
        assertEquals(11, forward.goals)
        assertEquals(9, forward.assists)
        assertEquals(20, forward.points)
        assertEquals(8, forward.penaltyMinutes)
    }

    @Test
    fun discoverTournamentSubLinks_andStandingsTeamUrls_supportQueryTabsAndLinks() {
        val tournamentHtml = """
            <html><body>
              <div class="tabs">
                <a href="/tournament/305?tab=tables">Таблица</a>
                <a href="/tournament/305?tab=stats">Статистика игроков</a>
                <a href="/tournament/305?tab=teams">Команды</a>
                <a href="/tournament/305/calendar">Календарь</a>
              </div>
              <table>
                <thead><tr><th>М</th><th>Команда</th><th>И</th><th>О</th></tr></thead>
                <tbody>
                  <tr><td>1</td><td><a href="/team/91">Грифоны</a></td><td>6</td><td>12</td></tr>
                </tbody>
              </table>
            </body></html>
        """.trimIndent()

        val subLinks = parser.discoverTournamentSubLinks(tournamentHtml, "$baseUrl/tournament/305")
        assertTrue(subLinks.statsUrls.contains("$baseUrl/tournament/305?tab=stats"))
        assertTrue(subLinks.teamsUrls.contains("$baseUrl/tournament/305?tab=teams"))
        assertEquals("$baseUrl/tournament/305/calendar", subLinks.calendarUrl)

        val teams = parser.parseTeamsFromCards(tournamentHtml, "$baseUrl/tournament/305")
        assertEquals(1, teams.size)
        assertEquals("Грифоны", teams[0].name)
        assertEquals("$baseUrl/team/91", teams[0].sourceUrl)
    }
}

