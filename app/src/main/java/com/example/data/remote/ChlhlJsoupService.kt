package com.example.data.remote

import com.example.data.model.Division
import com.example.data.model.HockeyMatch
import com.example.data.model.LeagueDataset
import com.example.data.model.Player
import com.example.data.model.StandingRow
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
}

private data class CrawledDivisionData(
    val divisions: List<Division>,
    val standings: List<StandingRow>,
    val matches: List<HockeyMatch>,
    val players: List<Player>
)

/**
 * Сервис парсинга актуальных данных матчей, турнирных таблиц, составов и статистики игроков
 * с сайта www.chlhl.ru на базе OkHttp + Jsoup.
 * Поддерживает двухэтапный обход всех дивизионов ЧЛХЛ (главная -> разделы/меню/select -> страницы дивизионов).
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

        // 1. Первичный разбор данных с главной страницы
        matchesList.addAll(parser.parseMatches(homeHtml, resolvedBase))
        val (homeDivs, homeStandings) = parser.parseStandings(homeHtml, resolvedBase)
        homeDivs.forEach { divisionsMap[it.id] = it }
        standingsList.addAll(homeStandings)
        playersList.addAll(parser.parsePlayersList(homeHtml, resolvedBase))

        // 2. Параллельная загрузка всех дивизионов, календаря, статистики игроков и составов команд
        coroutineScope {
            val matchesDeferred = async { fetchMatchesFromCandidates(resolvedBase, discovered.calendarUrls) }
            val divisionCrawlDeferred = async { crawlAllStandingsAndDivisionPages(resolvedBase, discovered) }
            val playersDeferred = async { fetchPlayersFromCandidates(resolvedBase, discovered.playersUrls) }
            val teamRosterPlayersDeferred = async {
                fetchTeamRosterPlayers(resolvedBase, homeHtml, discovered.teamsUrls)
            }

            matchesList.addAll(matchesDeferred.await())
            val crawled = divisionCrawlDeferred.await()
            crawled.divisions.forEach { divisionsMap[it.id] = it }
            standingsList.addAll(crawled.standings)
            matchesList.addAll(crawled.matches)
            playersList.addAll(crawled.players)
            playersList.addAll(playersDeferred.await())
            playersList.addAll(teamRosterPlayersDeferred.await())
        }

        val uniqueMatches = matchesList.distinctBy { it.id }
        val uniqueStandings = standingsList.distinctBy { it.id }
        val uniquePlayers = mergePlayersById(playersList)

        uniqueMatches.forEach { m ->
            if (!ChlhlSiteConfig.isGenericDivisionName(m.divisionName)) {
                divisionsMap.putIfAbsent(m.divisionId, Division(id = m.divisionId, name = m.divisionName))
            }
        }

        val (finalDivisions, cleanedStandings) = parser.reconcileOfficialDivisions(
            discoveredDivisions = divisionsMap.values.toList(),
            standings = uniqueStandings,
            includeAllOfficialDivisions = true
        )
        val teams = parser.buildTeamsFromStandingsAndMatches(cleanedStandings, uniqueMatches)

        if (uniqueMatches.isEmpty() && cleanedStandings.isEmpty() && uniquePlayers.isEmpty()) {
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

        val collected = mutableListOf<HockeyMatch>()
        collected.addAll(parser.parseMatches(homeHtml, resolvedBase))
        collected.addAll(fetchMatchesFromCandidates(resolvedBase, discovered.calendarUrls))

        if (discovered.divisionLinks.isNotEmpty()) {
            val crawled = crawlDivisionPagesOnly(discovered.divisionLinks)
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
                includeAllOfficialDivisions = true
            )
            if (cleanedRows.isEmpty()) {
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

        val collected = mutableListOf<Player>()
        collected.addAll(parser.parsePlayersList(homeHtml, resolvedBase))
        collected.addAll(fetchPlayersFromCandidates(resolvedBase, discovered.playersUrls))
        collected.addAll(fetchTeamRosterPlayers(resolvedBase, homeHtml, discovered.teamsUrls))

        val unique = mergePlayersById(collected)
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

    /**
     * Двухэтапный обход турнирных таблиц:
     * 1) Загружает индексные страницы таблиц и ищет на них ссылки/вкладки/select всех дивизионов.
     * 2) Параллельно загружает каждую обнаруженную страницу дивизиона, передавая её название парсеру.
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

        val indexCandidates = (discovered.standingsUrls + ChlhlSiteConfig.STANDINGS_PATH_CANDIDATES.map { "$resolvedBase$it" })
            .distinct()
            .filter { it !in visited && it !in divisionLinksByUrl }
            .take(8)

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

            parser.discoverDivisionLinks(html, url).forEach { link ->
                divisionLinksByUrl.putIfAbsent(link.url, link.name)
            }
        }

        val pendingDivisionLinks = divisionLinksByUrl.entries
            .filter { (url, _) -> url !in visited }
            .take(16)
            .map { (url, name) -> DivisionLink(url = url, name = name) }

        if (pendingDivisionLinks.isNotEmpty()) {
            val hop2Data = crawlDivisionPagesOnly(pendingDivisionLinks)
            hop2Data.divisions.forEach { divisions[it.id] = it }
            standings.addAll(hop2Data.standings)
            matches.addAll(hop2Data.matches)
            players.addAll(hop2Data.players)
        }

        CrawledDivisionData(
            divisions = divisions.values.toList(),
            standings = standings,
            matches = matches,
            players = players
        )
    }

    private suspend fun crawlDivisionPagesOnly(links: List<DivisionLink>): CrawledDivisionData = coroutineScope {
        val semaphore = Semaphore(permits = 4)
        val pages = links.distinctBy { it.url }.take(16).map { link ->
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

        pages.forEach { (link, html) ->
            val (divs, rows) = parser.parseStandings(html, link.url, defaultDivisionName = link.name)
            divs.forEach { divisions[it.id] = it }
            standings.addAll(rows)
            matches.addAll(parser.parseMatches(html, link.url, defaultDivision = link.name))
            players.addAll(parser.parsePlayersList(html, link.url, defaultDivisionName = link.name))
        }

        CrawledDivisionData(
            divisions = divisions.values.toList(),
            standings = standings,
            matches = matches,
            players = players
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
            .take(8)
        val semaphore = Semaphore(permits = 4)
        val results = urls.map { url ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(url).getOrNull() ?: return@withPermit emptyList()
                    val defaultDiv = ChlhlSiteConfig.matchCanonicalDivisionName(url) ?: "ЧЛХЛ"
                    parser.parsePlayersList(html, url, defaultDivisionName = defaultDiv)
                }
            }
        }.awaitAll().flatten()
        mergePlayersById(results)
    }

    private suspend fun fetchTeamRosterPlayers(
        resolvedBase: String,
        homeHtml: String,
        discoveredTeamsUrls: List<String>
    ): List<Player> = coroutineScope {
        val teamPages = linkedMapOf<String, String>()
        parser.discoverTeamPageUrls(homeHtml, resolvedBase).forEach { (url, name) ->
            teamPages[url] = name
        }
        val indexUrls = (discoveredTeamsUrls + ChlhlSiteConfig.TEAMS_PATH_CANDIDATES.map { "$resolvedBase$it" }).distinct()
        for (indexUrl in indexUrls.take(3)) {
            val html = fetchHtml(indexUrl).getOrNull() ?: continue
            parser.discoverTeamPageUrls(html, indexUrl).forEach { (url, name) ->
                teamPages.putIfAbsent(url, name)
            }
            if (teamPages.size >= 8) break
        }

        if (teamPages.isEmpty()) return@coroutineScope emptyList()

        val semaphore = Semaphore(permits = 4)
        teamPages.entries.take(12).map { (teamUrl, teamName) ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val html = fetchHtml(teamUrl).getOrNull() ?: return@withPermit emptyList()
                    parser.parsePlayersList(html, teamUrl, defaultTeamName = teamName)
                }
            }
        }.awaitAll().flatten()
    }

    private fun mergePlayersById(players: List<Player>): List<Player> {
        val map = linkedMapOf<String, Player>()
        for (candidate in players) {
            val existing = map[candidate.id]
            if (existing == null) {
                map[candidate.id] = candidate
            } else {
                map[candidate.id] = existing.copy(
                    photoUrl = existing.photoUrl ?: candidate.photoUrl,
                    jerseyNumber = existing.jerseyNumber ?: candidate.jerseyNumber,
                    heightCm = existing.heightCm ?: candidate.heightCm,
                    weightKg = existing.weightKg ?: candidate.weightKg,
                    birthDate = existing.birthDate ?: candidate.birthDate,
                    gamesPlayed = maxOf(existing.gamesPlayed, candidate.gamesPlayed),
                    goals = maxOf(existing.goals, candidate.goals),
                    assists = maxOf(existing.assists, candidate.assists),
                    points = maxOf(existing.points, candidate.points),
                    penaltyMinutes = maxOf(existing.penaltyMinutes, candidate.penaltyMinutes),
                    careerHistory = existing.careerHistory.ifEmpty { candidate.careerHistory },
                    achievements = existing.achievements.ifEmpty { candidate.achievements },
                    sourceUrl = existing.sourceUrl.ifBlank { candidate.sourceUrl }
                )
            }
        }
        return map.values.toList()
    }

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
