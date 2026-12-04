package com.example.data.remote

import com.example.data.model.Division
import com.example.data.model.HockeyMatch
import com.example.data.model.LeagueDataset
import com.example.data.model.Player
import com.example.data.model.StandingRow
import com.example.data.model.Team
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

interface ChlhlScraperService {
    suspend fun fetchFullSnapshot(baseUrl: String = ChlhlSiteConfig.DEFAULT_BASE_URL): Result<LeagueDataset>
    suspend fun fetchMatches(baseUrl: String = ChlhlSiteConfig.DEFAULT_BASE_URL): Result<List<HockeyMatch>>
    suspend fun fetchStandings(baseUrl: String = ChlhlSiteConfig.DEFAULT_BASE_URL): Result<Pair<List<Division>, List<StandingRow>>>
    suspend fun fetchPlayers(baseUrl: String = ChlhlSiteConfig.DEFAULT_BASE_URL): Result<List<Player>>
    suspend fun fetchMatchDetail(match: HockeyMatch): Result<HockeyMatch>
    suspend fun fetchPlayerDetail(player: Player): Result<Player>
    suspend fun fetchTeamDetail(
        team: Team,
        baseUrl: String = ChlhlSiteConfig.DEFAULT_BASE_URL
    ): Result<Pair<Team, List<Player>>>
}

private data class CrawledDivisionData(
    val divisions: List<Division>,
    val standings: List<StandingRow>,
    val matches: List<HockeyMatch>,
    val players: List<Player>,
    val teams: List<Team> = emptyList()
)

/**
 * Сервис парсинга актуальных данных матчей, турнирных таблиц, составов и статистики игроков
 * с сайта www.chlhl.ru (включая вёрстку JoinSport) на базе OkHttp + Jsoup.
 * Поддерживает многоэтапный обход всех дивизионов ЧЛХЛ:
 * главная / /tournaments -> карточки section.blk-tarchive -> страницы /tournament/{id} и их вкладки.
 */
class ChlhlJsoupService(
    private val parser: ChlhlHtmlParser = ChlhlHtmlParser(),
    private val httpClient: OkHttpClient = defaultHttpClient()
) : ChlhlScraperService {

    override suspend fun fetchFullSnapshot(baseUrl: String): Result<LeagueDataset> = withContext(Dispatchers.IO) {
        val homeResult = fetchHomePage(baseUrl)
        if (homeResult.isFailure) {
            return@withContext Result.failure(
                homeResult.exceptionOrNull() ?: IOException("Не удалось подключиться к $baseUrl")
            )
        }

        val (resolvedBase, homeHtml) = homeResult.getOrThrow()
        val discovered = parser.discoverNavigationLinks(homeHtml, resolvedBase)

        val divisionsMap = linkedMapOf<String, Division>()
        val standingsList = mutableListOf<StandingRow>()
        val matchesList = mutableListOf<HockeyMatch>()
        val playersList = mutableListOf<Player>()
        val extraTeamsList = mutableListOf<Team>()

        // 1. Первичный разбор данных с главной страницы
        matchesList.addAll(parser.parseMatches(homeHtml, resolvedBase))
        val (homeDivs, homeStandings) = parser.parseStandings(homeHtml, resolvedBase)
        homeDivs.forEach { divisionsMap[it.id] = it }
        standingsList.addAll(homeStandings)
        playersList.addAll(parser.parsePlayersList(homeHtml, resolvedBase))
        extraTeamsList.addAll(parser.parseTeamsFromCards(homeHtml, resolvedBase))

        // 2. Параллельная загрузка /tournaments, всех дивизионов, календаря, статистики и карточек команд
        coroutineScope {
            val matchesDeferred = async { fetchMatchesFromCandidates(resolvedBase, discovered.calendarUrls) }
            val divisionCrawlDeferred = async { crawlAllStandingsAndDivisionPages(resolvedBase, discovered) }
            val playersDeferred = async { fetchPlayersFromCandidates(resolvedBase, discovered.playersUrls) }
            val teamCardsDeferred = async {
                collectTeamDirectory(resolvedBase, homeHtml, discovered.teamsUrls)
            }

            matchesList.addAll(matchesDeferred.await())
            val crawled = divisionCrawlDeferred.await()
            crawled.divisions.forEach { divisionsMap[it.id] = it }
            standingsList.addAll(crawled.standings)
            matchesList.addAll(crawled.matches)
            playersList.addAll(crawled.players)
            extraTeamsList.addAll(crawled.teams)
            playersList.addAll(playersDeferred.await())
            val (dirTeamPages, dirCardTeams) = teamCardsDeferred.await()
            extraTeamsList.addAll(dirCardTeams)

            // 3. Обход страниц команд (из дивизионов, таблиц, календаря и /participants/teams) для загрузки составов
            val knownTeamPages = linkedMapOf<String, Pair<String, String>>()
            parser.discoverTeamPageUrls(homeHtml, resolvedBase).forEach { (url, name) ->
                knownTeamPages.putIfAbsent(url, name to "ЧЛХЛ")
            }
            dirTeamPages.forEach { (url, name) ->
                knownTeamPages.putIfAbsent(url, name to "ЧЛХЛ")
            }
            extraTeamsList.forEach { t ->
                if (t.sourceUrl.isNotBlank()) {
                    knownTeamPages.putIfAbsent(t.sourceUrl, t.name to t.divisionName)
                }
            }
            if (knownTeamPages.isNotEmpty()) {
                val (rosterPlayers, headerTeams) = fetchRostersFromTeamPages(knownTeamPages)
                playersList.addAll(rosterPlayers)
                extraTeamsList.addAll(headerTeams)
            }
        }

        val uniqueMatches = matchesList.distinctBy { it.id }
        val uniqueStandings = standingsList.distinctBy { it.id }

        uniqueMatches.forEach { m ->
            if (!ChlhlSiteConfig.isGenericDivisionName(m.divisionName)) {
                divisionsMap.putIfAbsent(m.divisionId, Division(id = m.divisionId, name = m.divisionName))
            }
        }
        extraTeamsList.forEach { t ->
            if (!ChlhlSiteConfig.isGenericDivisionName(t.divisionName)) {
                divisionsMap.putIfAbsent(t.divisionId, Division(id = t.divisionId, name = t.divisionName))
            }
        }

        // Оставляем только реальные актуальные дивизионы, распарсенные с сайта (без «Дивизион 1» и фиктивных пустых вкладок)
        val (finalDivisions, cleanedStandings) = parser.reconcileOfficialDivisions(
            discoveredDivisions = divisionsMap.values.toList(),
            standings = uniqueStandings,
            includeAllOfficialDivisions = false
        )
        val baseTeams = parser.buildTeamsFromStandingsAndMatches(cleanedStandings, uniqueMatches)
        val mergedTeams = mergeTeams(baseTeams, extraTeamsList)
        val uniquePlayers = parser.mergePlayers(playersList, mergedTeams)
        // Команды, упомянутые только в составах игроков, тоже должны попасть в общий список
        val teamsFromPlayers = uniquePlayers.mapNotNull { p ->
            val cleanName = ChlhlSiteConfig.cleanTeamName(p.currentTeamName)
            if (cleanName.isBlank() || cleanName == "Команда не указана") null
            else {
                Team(
                    id = p.currentTeamId,
                    name = cleanName,
                    divisionId = p.divisionId,
                    divisionName = p.divisionName
                )
            }
        }
        val teams = mergeTeams(mergedTeams, teamsFromPlayers)

        if (uniqueMatches.isEmpty() && cleanedStandings.isEmpty() && uniquePlayers.isEmpty() && finalDivisions.isEmpty()) {
            return@withContext Result.failure(
                IOException("Сайт $resolvedBase ответил, но таблицы матчей и статистики не обнаружены")
            )
        }

        Result.success(
            LeagueDataset(
                divisions = finalDivisions,
                teams = teams,
                standings = cleanedStandings,
                matches = uniqueMatches,
                players = uniquePlayers
            )
        )
    }

    override suspend fun fetchMatches(baseUrl: String): Result<List<HockeyMatch>> = withContext(Dispatchers.IO) {
        val homeResult = fetchHomePage(baseUrl)
        if (homeResult.isFailure) {
            return@withContext Result.failure(
                homeResult.exceptionOrNull() ?: IOException("Не удалось подключиться к $baseUrl")
            )
        }
        val (resolvedBase, homeHtml) = homeResult.getOrThrow()
        val discovered = parser.discoverNavigationLinks(homeHtml, resolvedBase)
        val allDivisionLinks = expandDivisionLinksFromTournaments(resolvedBase, discovered)

        val collected = mutableListOf<HockeyMatch>()
        collected.addAll(parser.parseMatches(homeHtml, resolvedBase))
        collected.addAll(fetchMatchesFromCandidates(resolvedBase, discovered.calendarUrls))

        if (allDivisionLinks.isNotEmpty()) {
            val crawled = crawlDivisionPagesOnly(allDivisionLinks)
            collected.addAll(crawled.matches)
        }

        val unique = collected.distinctBy { it.id }
        if (unique.isEmpty()) {
            Result.failure(IOException("На сайте $resolvedBase не удалось найти расписание матчей"))
        } else {
            Result.success(unique)
        }
    }

    override suspend fun fetchStandings(baseUrl: String): Result<Pair<List<Division>, List<StandingRow>>> =
        withContext(Dispatchers.IO) {
            val homeResult = fetchHomePage(baseUrl)
            if (homeResult.isFailure) {
                return@withContext Result.failure(
                    homeResult.exceptionOrNull() ?: IOException("Не удалось подключиться к $baseUrl")
                )
            }
            val (resolvedBase, homeHtml) = homeResult.getOrThrow()
            val discovered = parser.discoverNavigationLinks(homeHtml, resolvedBase)

            val divisionsMap = linkedMapOf<String, Division>()
            val rows = mutableListOf<StandingRow>()

            val (homeDivs, homeRows) = parser.parseStandings(homeHtml, resolvedBase)
            homeDivs.forEach { divisionsMap[it.id] = it }
            rows.addAll(homeRows)

            val crawled = crawlAllStandingsAndDivisionPages(resolvedBase, discovered)
            crawled.divisions.forEach { divisionsMap[it.id] = it }
            rows.addAll(crawled.standings)

            val uniqueRows = rows.distinctBy { it.id }
            val (finalDivisions, cleanedRows) = parser.reconcileOfficialDivisions(
                discoveredDivisions = divisionsMap.values.toList(),
                standings = uniqueRows,
                includeAllOfficialDivisions = false
            )
            if (cleanedRows.isEmpty() && finalDivisions.isEmpty()) {
                Result.failure(IOException("На сайте $resolvedBase не удалось найти турнирную таблицу"))
            } else {
                Result.success(finalDivisions to cleanedRows)
            }
        }

    override suspend fun fetchPlayers(baseUrl: String): Result<List<Player>> = withContext(Dispatchers.IO) {
        val homeResult = fetchHomePage(baseUrl)
        if (homeResult.isFailure) {
            return@withContext Result.failure(
                homeResult.exceptionOrNull() ?: IOException("Не удалось подключиться к $baseUrl")
            )
        }
        val (resolvedBase, homeHtml) = homeResult.getOrThrow()
        val discovered = parser.discoverNavigationLinks(homeHtml, resolvedBase)
        val allDivisionLinks = expandDivisionLinksFromTournaments(resolvedBase, discovered)

        val collected = mutableListOf<Player>()
        val knownTeams = mutableListOf<Team>()
        knownTeams.addAll(parser.parseTeamsFromCards(homeHtml, resolvedBase))
        collected.addAll(parser.parsePlayersList(homeHtml, resolvedBase))
        collected.addAll(fetchPlayersFromCandidates(resolvedBase, discovered.playersUrls))

        if (allDivisionLinks.isNotEmpty()) {
            val crawledDivs = crawlDivisionPagesOnly(allDivisionLinks)
            collected.addAll(crawledDivs.players)
            knownTeams.addAll(crawledDivs.teams)
        }

        val (dirTeamPages, dirCardTeams) = collectTeamDirectory(resolvedBase, homeHtml, discovered.teamsUrls)
        knownTeams.addAll(dirCardTeams)

        val teamPagesToCrawl = linkedMapOf<String, Pair<String, String>>()
        dirTeamPages.forEach { (url, name) -> teamPagesToCrawl.putIfAbsent(url, name to "ЧЛХЛ") }
        knownTeams.forEach { t ->
            if (t.sourceUrl.isNotBlank()) teamPagesToCrawl.putIfAbsent(t.sourceUrl, t.name to t.divisionName)
        }
        if (teamPagesToCrawl.isNotEmpty()) {
            val (rosterPlayers, headerTeams) = fetchRostersFromTeamPages(teamPagesToCrawl)
            collected.addAll(rosterPlayers)
            knownTeams.addAll(headerTeams)
        }

        val unique = parser.mergePlayers(collected, knownTeams.distinctBy { it.id })
        if (unique.isEmpty()) {
            Result.failure(IOException("На сайте $resolvedBase не удалось найти статистику игроков"))
        } else {
            Result.success(unique)
        }
    }

    override suspend fun fetchMatchDetail(match: HockeyMatch): Result<HockeyMatch> = withContext(Dispatchers.IO) {
        if (match.sourceUrl.isBlank()) return@withContext Result.success(match)
        fetchHtml(match.sourceUrl).map { html ->
            parser.parseMatchDetail(html, match.sourceUrl, match)
        }
    }

    override suspend fun fetchPlayerDetail(player: Player): Result<Player> = withContext(Dispatchers.IO) {
        if (player.sourceUrl.isBlank()) return@withContext Result.success(player)
        fetchHtml(player.sourceUrl).map { html ->
            parser.parsePlayerProfile(html, player.sourceUrl, player) ?: player
        }
    }

    override suspend fun fetchTeamDetail(team: Team, baseUrl: String): Result<Pair<Team, List<Player>>> =
        withContext(Dispatchers.IO) {
            val normalizedTarget = parser.normalizeLookupKey(team.name)
            var resolvedTeamUrl = team.sourceUrl.trim()
            var updatedTeam = team
            val playersCollected = mutableListOf<Player>()
            var resolvedBase = baseUrl.trim().trimEnd('/').ifBlank { ChlhlSiteConfig.DEFAULT_BASE_URL }

            // Если прямого URL команды ещё нет, ищем его в справочнике команд или в дивизионе
            if (resolvedTeamUrl.isBlank()) {
                val homeResult = fetchHomePage(resolvedBase)
                if (homeResult.isSuccess) {
                    val (liveBase, homeHtml) = homeResult.getOrThrow()
                    resolvedBase = liveBase
                    val discovered = parser.discoverNavigationLinks(homeHtml, resolvedBase)
                    val (dirPages, dirTeams) = collectTeamDirectory(resolvedBase, homeHtml, discovered.teamsUrls)
                    val matchedDir = dirTeams.firstOrNull { parser.normalizeLookupKey(it.name) == normalizedTarget }
                    resolvedTeamUrl = matchedDir?.sourceUrl.orEmpty().ifBlank {
                        dirPages.firstOrNull { parser.normalizeLookupKey(it.second) == normalizedTarget }?.first.orEmpty()
                    }
                    if (resolvedTeamUrl.isBlank()) {
                        val divLinks = expandDivisionLinksFromTournaments(resolvedBase, discovered)
                        val matchingDivs = divLinks.filter {
                            ChlhlSiteConfig.isGenericDivisionName(team.divisionName) ||
                                parser.normalizeLookupKey(it.name) == parser.normalizeLookupKey(team.divisionName)
                        }.ifEmpty { divLinks.take(8) }
                        for (divLink in matchingDivs) {
                            val divHtml = fetchHtml(divLink.url).getOrNull() ?: continue
                            val divTeams = parser.parseTeamsFromCards(divHtml, divLink.url, divLink.name)
                            val found = divTeams.firstOrNull {
                                parser.normalizeLookupKey(it.name) == normalizedTarget && it.sourceUrl.isNotBlank()
                            }
                            if (found != null) {
                                resolvedTeamUrl = found.sourceUrl
                                updatedTeam = updatedTeam.copy(
                                    sourceUrl = found.sourceUrl,
                                    logoUrl = updatedTeam.logoUrl ?: found.logoUrl
                                )
                                break
                            }
                            val subLinks = parser.discoverTournamentSubLinks(divHtml, divLink.url)
                            for (teamsSubUrl in subLinks.teamsUrls) {
                                val subHtml = fetchHtml(teamsSubUrl).getOrNull() ?: continue
                                val subTeams = parser.parseTeamsFromCards(subHtml, teamsSubUrl, divLink.name)
                                val subFound = subTeams.firstOrNull {
                                    parser.normalizeLookupKey(it.name) == normalizedTarget && it.sourceUrl.isNotBlank()
                                }
                                if (subFound != null) {
                                    resolvedTeamUrl = subFound.sourceUrl
                                    updatedTeam = updatedTeam.copy(
                                        sourceUrl = subFound.sourceUrl,
                                        logoUrl = updatedTeam.logoUrl ?: subFound.logoUrl
                                    )
                                    break
                                }
                            }
                            if (resolvedTeamUrl.isNotBlank()) break
                        }
                    }
                }
            }

            if (resolvedTeamUrl.isNotBlank()) {
                updatedTeam = updatedTeam.copy(sourceUrl = resolvedTeamUrl)
                val teamHtml = fetchHtml(resolvedTeamUrl).getOrNull()
                if (teamHtml != null) {
                    val divName = team.divisionName.ifBlank { "ЧЛХЛ" }
                    playersCollected.addAll(
                        parser.parsePlayersList(
                            html = teamHtml,
                            baseUrl = resolvedTeamUrl,
                            defaultTeamName = team.name,
                            defaultDivisionName = divName
                        )
                    )
                    val subLinks = parser.discoverTeamSubLinks(teamHtml, resolvedTeamUrl)
                    val extraTeamPages = (subLinks.rosterUrls + subLinks.statsUrls).distinct()
                    if (extraTeamPages.isNotEmpty()) {
                        coroutineScope {
                            val sem = Semaphore(permits = 4)
                            extraTeamPages.map { subUrl ->
                                async(Dispatchers.IO) {
                                    sem.withPermit {
                                        val subHtml = fetchHtml(subUrl).getOrNull() ?: return@withPermit emptyList()
                                        parser.parsePlayersList(
                                            html = subHtml,
                                            baseUrl = subUrl,
                                            defaultTeamName = team.name,
                                            defaultDivisionName = divName
                                        )
                                    }
                                }
                            }.awaitAll().flatten().let { playersCollected.addAll(it) }
                        }
                    }
                }
            }

            // Если статистика игроков команды всё ещё нулевая (на странице команды только ФИО без Г/П/О), подтягиваем статистику из дивизиона
            val mergedSoFar = parser.mergePlayers(playersCollected, listOf(updatedTeam))
            val needsDivisionStats = mergedSoFar.isEmpty() || mergedSoFar.all { it.gamesPlayed == 0 && it.points == 0 && it.penaltyMinutes == 0 }
            if (needsDivisionStats) {
                val homeResult = fetchHomePage(resolvedBase)
                if (homeResult.isSuccess) {
                    val (liveBase, homeHtml) = homeResult.getOrThrow()
                    val discovered = parser.discoverNavigationLinks(homeHtml, liveBase)
                    val divLinks = expandDivisionLinksFromTournaments(liveBase, discovered)
                    val matchingDivs = divLinks.filter {
                        ChlhlSiteConfig.isGenericDivisionName(team.divisionName) ||
                            parser.normalizeLookupKey(it.name) == parser.normalizeLookupKey(team.divisionName)
                    }.ifEmpty { emptyList() }
                    matchingDivs.take(2).forEach { divLink ->
                        val divHtml = fetchHtml(divLink.url).getOrNull() ?: return@forEach
                        playersCollected.addAll(
                            parser.parsePlayersList(divHtml, divLink.url, defaultDivisionName = divLink.name)
                                .filter { parser.normalizeLookupKey(it.currentTeamName) == normalizedTarget }
                        )
                        val subLinks = parser.discoverTournamentSubLinks(divHtml, divLink.url)
                        subLinks.statsUrls.take(3).forEach { statsUrl ->
                            val statsHtml = fetchHtml(statsUrl).getOrNull() ?: return@forEach
                            playersCollected.addAll(
                                parser.parsePlayersList(statsHtml, statsUrl, defaultDivisionName = divLink.name)
                                    .filter {
                                        val pTeam = parser.normalizeLookupKey(it.currentTeamName)
                                        pTeam == normalizedTarget || pTeam == "команда не указана"
                                    }
                            )
                        }
                    }
                }
            }

            val finalPlayers = parser.mergePlayers(playersCollected, listOf(updatedTeam))
                .filter { it.currentTeamId == updatedTeam.id || parser.normalizeLookupKey(it.currentTeamName) == normalizedTarget }

            if (resolvedTeamUrl.isBlank() && finalPlayers.isEmpty()) {
                Result.failure(IOException("На $resolvedBase не удалось найти страницу состава команды «${team.name}»"))
            } else {
                Result.success(updatedTeam to finalPlayers)
            }
        }

    private suspend fun expandDivisionLinksFromTournaments(
        resolvedBase: String,
        discovered: DiscoveredLinks
    ): List<DivisionLink> = coroutineScope {
        val byUrl = linkedMapOf<String, DivisionLink>()
        discovered.divisionLinks.forEach { byUrl[it.url] = it }
        if (byUrl.size >= 4) return@coroutineScope byUrl.values.toList()

        val tournamentCandidates = (
            discovered.tournamentsUrls +
                ChlhlSiteConfig.TOURNAMENTS_PATH_CANDIDATES.map { "$resolvedBase$it" }
            ).distinct().take(4)

        val semaphore = Semaphore(permits = 4)
        tournamentCandidates.map { url ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(url).getOrNull() ?: return@withPermit emptyList()
                    parser.discoverDivisionLinks(html, url)
                }
            }
        }.awaitAll().flatten().forEach { link ->
            byUrl.putIfAbsent(link.url, link)
        }
        byUrl.values.toList()
    }

    /**
     * Двухэтапный обход турнирных таблиц и страниц дивизионов:
     * 1) Загружает /tournaments и индексные страницы таблиц, собирая все ссылки section.blk-tarchive / меню / select.
     * 2) Параллельно загружает каждую страницу дивизиона /tournament/{id} (и при необходимости её вкладки).
     */
    private suspend fun crawlAllStandingsAndDivisionPages(
        resolvedBase: String,
        discovered: DiscoveredLinks
    ): CrawledDivisionData = coroutineScope {
        val visited = mutableSetOf(resolvedBase, resolvedBase.trimEnd('/'), "$resolvedBase/")
        val divisionLinksByUrl = linkedMapOf<String, String>()
        discovered.divisionLinks.forEach { link ->
            divisionLinksByUrl.putIfAbsent(link.url, link.name)
        }

        val divisions = linkedMapOf<String, Division>()
        val standings = mutableListOf<StandingRow>()
        val matches = mutableListOf<HockeyMatch>()
        val players = mutableListOf<Player>()
        val teams = mutableListOf<Team>()

        val indexCandidates = (
            discovered.tournamentsUrls +
                ChlhlSiteConfig.TOURNAMENTS_PATH_CANDIDATES.map { "$resolvedBase$it" } +
                discovered.standingsUrls +
                ChlhlSiteConfig.STANDINGS_PATH_CANDIDATES.map { "$resolvedBase$it" }
            )
            .distinct()
            .filter { it !in visited && it !in divisionLinksByUrl }
            .take(12)

        val semaphore = Semaphore(permits = 4)
        val hop1Results = indexCandidates.map { url ->
            visited.add(url)
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(url).getOrNull() ?: return@withPermit null
                    url to html
                }
            }
        }.awaitAll().filterNotNull()

        hop1Results.forEach { (url, html) ->
            val (pageDivs, pageRows) = parser.parseStandings(html, url)
            pageDivs.forEach { divisions[it.id] = it }
            standings.addAll(pageRows)
            matches.addAll(parser.parseMatches(html, url))
            players.addAll(parser.parsePlayersList(html, url))
            teams.addAll(parser.parseTeamsFromCards(html, url))

            parser.discoverDivisionLinks(html, url).forEach { link ->
                divisionLinksByUrl.putIfAbsent(link.url, link.name)
            }
        }

        val pendingDivisionLinks = divisionLinksByUrl.entries
            .filter { (url, _) -> url !in visited }
            .take(32)
            .map { (url, name) -> DivisionLink(url = url, name = name) }

        if (pendingDivisionLinks.isNotEmpty()) {
            val hop2Data = crawlDivisionPagesOnly(pendingDivisionLinks)
            hop2Data.divisions.forEach { divisions[it.id] = it }
            standings.addAll(hop2Data.standings)
            matches.addAll(hop2Data.matches)
            players.addAll(hop2Data.players)
            teams.addAll(hop2Data.teams)
        }

        CrawledDivisionData(
            divisions = divisions.values.toList(),
            standings = standings,
            matches = matches,
            players = players,
            teams = teams
        )
    }

    private suspend fun crawlDivisionPagesOnly(links: List<DivisionLink>): CrawledDivisionData = coroutineScope {
        val semaphore = Semaphore(permits = 4)
        val pages = links.distinctBy { it.url }.take(32).map { link ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(link.url).getOrNull() ?: return@withPermit null
                    link to html
                }
            }
        }.awaitAll().filterNotNull()

        val divisions = linkedMapOf<String, Division>()
        val standings = mutableListOf<StandingRow>()
        val matches = mutableListOf<HockeyMatch>()
        val players = mutableListOf<Player>()
        val teams = mutableListOf<Team>()

        val subFetches = mutableListOf<Pair<String, suspend () -> Unit>>()

        pages.forEach { (link, html) ->
            val resolvedName = parser.resolveTournamentTitle(html)
                ?: ChlhlSiteConfig.normalizeDivisionName(link.name)
            if (!ChlhlSiteConfig.isGenericDivisionName(resolvedName)) {
                val divId = parser.stableId("div", resolvedName)
                divisions.putIfAbsent(divId, Division(id = divId, name = resolvedName))
            }

            val (divs, rows) = parser.parseStandings(html, link.url, defaultDivisionName = resolvedName)
            divs.forEach { divisions[it.id] = it }
            standings.addAll(rows)

            val pageMatches = parser.parseMatches(html, link.url, defaultDivision = resolvedName)
            matches.addAll(pageMatches)

            val pagePlayers = parser.parsePlayersList(html, link.url, defaultDivisionName = resolvedName)
            players.addAll(pagePlayers)

            val pageTeams = parser.parseTeamsFromCards(html, link.url, defaultDivisionName = resolvedName)
            teams.addAll(pageTeams)

            val subLinks = parser.discoverTournamentSubLinks(html, link.url)
            if (rows.isEmpty() && subLinks.tablesUrl != null) {
                val subUrl = subLinks.tablesUrl
                subFetches.add(subUrl to {
                    val subHtml = fetchHtml(subUrl).getOrNull()
                    if (subHtml != null) {
                        val (subDivs, subRows) = parser.parseStandings(subHtml, subUrl, defaultDivisionName = resolvedName)
                        val subTeams = parser.parseTeamsFromCards(subHtml, subUrl, defaultDivisionName = resolvedName)
                        synchronized(divisions) { subDivs.forEach { divisions[it.id] = it } }
                        synchronized(standings) { standings.addAll(subRows) }
                        synchronized(teams) { teams.addAll(subTeams) }
                    }
                })
            }
            if (pageMatches.isEmpty() && subLinks.calendarUrl != null) {
                val subUrl = subLinks.calendarUrl
                subFetches.add(subUrl to {
                    val subHtml = fetchHtml(subUrl).getOrNull()
                    if (subHtml != null) {
                        val subMatches = parser.parseMatches(subHtml, subUrl, defaultDivision = resolvedName)
                        synchronized(matches) { matches.addAll(subMatches) }
                    }
                })
            }
            // Всегда загружаем вкладки статистики/бомбардиров и команд, даже если на обзорной странице есть мини-виджет лидеров
            subLinks.statsUrls.forEach { subUrl ->
                subFetches.add(subUrl to {
                    val subHtml = fetchHtml(subUrl).getOrNull()
                    if (subHtml != null) {
                        val subPlayers = parser.parsePlayersList(subHtml, subUrl, defaultDivisionName = resolvedName)
                        synchronized(players) { players.addAll(subPlayers) }
                    }
                })
            }
            subLinks.teamsUrls.forEach { subUrl ->
                subFetches.add(subUrl to {
                    val subHtml = fetchHtml(subUrl).getOrNull()
                    if (subHtml != null) {
                        val subTeams = parser.parseTeamsFromCards(subHtml, subUrl, defaultDivisionName = resolvedName)
                        val subPlayers = parser.parsePlayersList(subHtml, subUrl, defaultDivisionName = resolvedName)
                        synchronized(teams) { teams.addAll(subTeams) }
                        synchronized(players) { players.addAll(subPlayers) }
                    }
                })
            }
        }

        if (subFetches.isNotEmpty()) {
            subFetches.distinctBy { it.first }.take(48).map { (_, task) ->
                async(Dispatchers.IO) {
                    semaphore.withPermit { task() }
                }
            }.awaitAll()
        }

        CrawledDivisionData(
            divisions = divisions.values.toList(),
            standings = standings,
            matches = matches,
            players = players,
            teams = teams
        )
    }

    private suspend fun fetchMatchesFromCandidates(
        resolvedBase: String,
        discoveredUrls: List<String>
    ): List<HockeyMatch> = coroutineScope {
        val urls = (discoveredUrls + ChlhlSiteConfig.CALENDAR_PATH_CANDIDATES.map { "$resolvedBase$it" })
            .distinct()
            .take(8)
        val semaphore = Semaphore(permits = 4)
        urls.map { url ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(url).getOrNull() ?: return@withPermit emptyList()
                    val defaultDiv = ChlhlSiteConfig.matchCanonicalDivisionName(url) ?: "ЧЛХЛ"
                    parser.parseMatches(html, url, defaultDivision = defaultDiv)
                }
            }
        }.awaitAll().flatten().distinctBy { it.id }
    }

    private suspend fun fetchPlayersFromCandidates(
        resolvedBase: String,
        discoveredUrls: List<String>
    ): List<Player> = coroutineScope {
        val urls = (discoveredUrls + ChlhlSiteConfig.PLAYERS_PATH_CANDIDATES.map { "$resolvedBase$it" })
            .distinct()
            .take(10)
        val semaphore = Semaphore(permits = 5)
        val paginationUrls = linkedSetOf<String>()
        val firstPass = urls.map { url ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(url).getOrNull() ?: return@withPermit emptyList()
                    val defaultDiv = ChlhlSiteConfig.matchCanonicalDivisionName(url) ?: "ЧЛХЛ"
                    synchronized(paginationUrls) {
                        paginationUrls.addAll(parser.discoverPaginationUrls(html, url, maxPages = 6))
                    }
                    parser.parsePlayersList(html, url, defaultDivisionName = defaultDiv)
                }
            }
        }.awaitAll().flatten().toMutableList()

        val remainingPages = paginationUrls.filterNot { it in urls }.take(10)
        if (remainingPages.isNotEmpty()) {
            remainingPages.map { url ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val html = fetchHtml(url).getOrNull() ?: return@withPermit emptyList()
                        val defaultDiv = ChlhlSiteConfig.matchCanonicalDivisionName(url) ?: "ЧЛХЛ"
                        parser.parsePlayersList(html, url, defaultDivisionName = defaultDiv)
                    }
                }
            }.awaitAll().flatten().let { firstPass.addAll(it) }
        }
        parser.mergePlayers(firstPass)
    }

    private suspend fun collectTeamDirectory(
        resolvedBase: String,
        homeHtml: String,
        discoveredTeamsUrls: List<String>
    ): Pair<List<Pair<String, String>>, List<Team>> = coroutineScope {
        val teamPages = linkedMapOf<String, String>()
        val cardTeams = mutableListOf<Team>()

        parser.discoverTeamPageUrls(homeHtml, resolvedBase).forEach { (url, name) ->
            teamPages[url] = name
        }
        val indexUrls = (discoveredTeamsUrls + ChlhlSiteConfig.TEAMS_PATH_CANDIDATES.map { "$resolvedBase$it" })
            .distinct()
            .take(6)

        val paginationCandidates = linkedSetOf<String>()
        val semaphore = Semaphore(permits = 4)
        indexUrls.map { indexUrl ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(indexUrl).getOrNull() ?: return@withPermit
                    val parsedCards = parser.parseTeamsFromCards(html, indexUrl)
                    val parsedLinks = parser.discoverTeamPageUrls(html, indexUrl)
                    val pages = parser.discoverPaginationUrls(html, indexUrl, maxPages = 6)
                    synchronized(cardTeams) { cardTeams.addAll(parsedCards) }
                    synchronized(teamPages) {
                        parsedLinks.forEach { (url, name) -> teamPages.putIfAbsent(url, name) }
                    }
                    synchronized(paginationCandidates) { paginationCandidates.addAll(pages) }
                }
            }
        }.awaitAll()

        val extraPages = paginationCandidates.filterNot { it in indexUrls }.take(8)
        if (extraPages.isNotEmpty()) {
            extraPages.map { pageUrl ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val html = fetchHtml(pageUrl).getOrNull() ?: return@withPermit
                        val parsedCards = parser.parseTeamsFromCards(html, pageUrl)
                        val parsedLinks = parser.discoverTeamPageUrls(html, pageUrl)
                        synchronized(cardTeams) { cardTeams.addAll(parsedCards) }
                        synchronized(teamPages) {
                            parsedLinks.forEach { (url, name) -> teamPages.putIfAbsent(url, name) }
                        }
                    }
                }
            }.awaitAll()
        }

        teamPages.entries.map { it.key to it.value } to cardTeams.distinctBy { it.id }
    }

    private suspend fun fetchRostersFromTeamPages(
        teamPages: Map<String, Pair<String, String>>
    ): Pair<List<Player>, List<Team>> = coroutineScope {
        val semaphore = Semaphore(permits = 6)
        val subTabUrls = linkedMapOf<String, Triple<String, String, String>>()

        val firstPassResults = teamPages.entries.take(120).map { (teamUrl, meta) ->
            val (teamName, divisionName) = meta
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(teamUrl).getOrNull()
                        ?: return@withPermit emptyList<Player>() to null
                    val headerTeam = parser.parseTeamHeader(html, teamUrl, defaultDivisionName = divisionName)
                    val parsed = parser.parsePlayersList(
                        html = html,
                        baseUrl = teamUrl,
                        defaultTeamName = teamName,
                        defaultDivisionName = divisionName
                    )
                    val subLinks = parser.discoverTeamSubLinks(html, teamUrl)
                    val extraTabs = (subLinks.rosterUrls + subLinks.statsUrls).distinct()
                    if (extraTabs.isNotEmpty()) {
                        synchronized(subTabUrls) {
                            extraTabs.forEach { subUrl ->
                                subTabUrls.putIfAbsent(subUrl, Triple(teamName, divisionName, teamUrl))
                            }
                        }
                    }
                    parsed to headerTeam
                }
            }
        }.awaitAll()

        val firstPass = firstPassResults.flatMap { it.first }.toMutableList()
        val headerTeams = firstPassResults.mapNotNull { it.second }

        if (subTabUrls.isNotEmpty()) {
            subTabUrls.entries.take(120).map { (subUrl, meta) ->
                val (teamName, divisionName, _) = meta
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val html = fetchHtml(subUrl).getOrNull() ?: return@withPermit emptyList()
                        parser.parsePlayersList(
                            html = html,
                            baseUrl = subUrl,
                            defaultTeamName = teamName,
                            defaultDivisionName = divisionName
                        )
                    }
                }
            }.awaitAll().flatten().let { firstPass.addAll(it) }
        }

        firstPass to headerTeams.distinctBy { it.id }
    }

    private fun mergeTeams(primary: List<Team>, extraCards: List<Team>): List<Team> {
        val map = linkedMapOf<String, Team>()
        primary.forEach { map[it.id] = it }
        extraCards.forEach { card ->
            val existing = map[card.id]
            if (existing == null) {
                map[card.id] = card
            } else {
                map[card.id] = existing.copy(
                    logoUrl = existing.logoUrl ?: card.logoUrl,
                    sourceUrl = existing.sourceUrl.ifBlank { card.sourceUrl },
                    rank = existing.rank ?: card.rank,
                    points = existing.points ?: card.points,
                    recentForm = existing.recentForm.ifEmpty { card.recentForm },
                    divisionId = if (ChlhlSiteConfig.isGenericDivisionName(existing.divisionName) &&
                        !ChlhlSiteConfig.isGenericDivisionName(card.divisionName)
                    ) card.divisionId else existing.divisionId,
                    divisionName = if (ChlhlSiteConfig.isGenericDivisionName(existing.divisionName) &&
                        !ChlhlSiteConfig.isGenericDivisionName(card.divisionName)
                    ) card.divisionName else existing.divisionName
                )
            }
        }
        return map.values.toList()
    }

    private fun mergePlayersById(players: List<Player>): List<Player> = parser.mergePlayers(players)

    private fun fetchHomePage(baseUrl: String): Result<Pair<String, String>> {
        val normalized = baseUrl.trim().trimEnd('/').ifBlank { ChlhlSiteConfig.DEFAULT_BASE_URL }
        val primary = fetchHtml(normalized)
        if (primary.isSuccess) return Result.success(normalized to primary.getOrThrow())
        if (normalized.startsWith("https://")) {
            val httpUrl = "http://" + normalized.removePrefix("https://")
            val fallback = fetchHtml(httpUrl)
            if (fallback.isSuccess) return Result.success(httpUrl to fallback.getOrThrow())
        }
        return Result.failure(primary.exceptionOrNull() ?: IOException("Не удалось подключиться к $normalized"))
    }

    private fun fetchHtml(url: String): Result<String> {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", ChlhlSiteConfig.USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ru-RU,ru;q=0.9")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} при загрузке $url")
                }
                val body = response.body ?: throw IOException("Пустой ответ от $url")
                val bytes = body.bytes()
                val charset = body.contentType()?.charset() ?: detectHtmlCharset(bytes)
                String(bytes, charset)
            }
        }
    }

    private fun detectHtmlCharset(bytes: ByteArray): Charset {
        val headSample = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1).lowercase()
        return if (headSample.contains("windows-1251") || headSample.contains("cp1251")) {
            runCatching { Charset.forName("windows-1251") }.getOrDefault(Charsets.UTF_8)
        } else {
            Charsets.UTF_8
        }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(ChlhlSiteConfig.CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
                .readTimeout(ChlhlSiteConfig.READ_TIMEOUT_SEC, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
