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

/**
 * Сервис парсинга актуальных данных матчей, турнирных таблиц, составов и статистики игроков
 * с сайта www.chlhl.ru на базе OkHttp + Jsoup.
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

        // 2. Параллельная загрузка основных разделов (календарь, таблицы, статистика игроков, команды)
        coroutineScope {
            val matchesDeferred = async { fetchMatchesFromCandidates(resolvedBase, discovered.calendarUrls) }
            val standingsDeferred = async { fetchStandingsFromCandidates(resolvedBase, discovered.standingsUrls) }
            val playersDeferred = async { fetchPlayersFromCandidates(resolvedBase, discovered.playersUrls) }
            val teamRosterPlayersDeferred = async {
                fetchTeamRosterPlayers(resolvedBase, homeHtml, discovered.teamsUrls)
            }

            matchesList.addAll(matchesDeferred.await())
            val (divs, rows) = standingsDeferred.await()
            divs.forEach { divisionsMap[it.id] = it }
            standingsList.addAll(rows)
            playersList.addAll(playersDeferred.await())
            playersList.addAll(teamRosterPlayersDeferred.await())
        }

        val uniqueMatches = matchesList.distinctBy { it.id }
        val uniqueStandings = standingsList.distinctBy { it.id }
        val uniquePlayers = mergePlayersById(playersList)

        uniqueMatches.forEach { m ->
            divisionsMap.putIfAbsent(m.divisionId, Division(id = m.divisionId, name = m.divisionName))
        }
        val teams = parser.buildTeamsFromStandingsAndMatches(uniqueStandings, uniqueMatches)

        if (uniqueMatches.isEmpty() && uniqueStandings.isEmpty() && uniquePlayers.isEmpty()) {
            return@withContext Result.failure(
                IOException("Сайт $resolvedBase ответил, но таблицы матчей и статистики не обнаружены")
            )
        }

        Result.success(
            LeagueDataset(
                divisions = divisionsMap.values.toList(),
                teams = teams,
                standings = uniqueStandings,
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

            val (pageDivs, pageRows) = fetchStandingsFromCandidates(resolvedBase, discovered.standingsUrls)
            pageDivs.forEach { divisionsMap[it.id] = it }
            rows.addAll(pageRows)

            val uniqueRows = rows.distinctBy { it.id }
            if (uniqueRows.isEmpty()) {
                Result.failure(IOException("На сайте $resolvedBase не удалось найти турнирную таблицу"))
            } else {
                Result.success(divisionsMap.values.toList() to uniqueRows)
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

    private fun fetchMatchesFromCandidates(resolvedBase: String, discoveredUrls: List<String>): List<HockeyMatch> {
        val urls = (discoveredUrls + ChlhlSiteConfig.CALENDAR_PATH_CANDIDATES.map { "$resolvedBase$it" }).distinct()
        for (url in urls) {
            val html = fetchHtml(url).getOrNull() ?: continue
            val parsed = parser.parseMatches(html, url)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun fetchStandingsFromCandidates(
        resolvedBase: String,
        discoveredUrls: List<String>
    ): Pair<List<Division>, List<StandingRow>> {
        val urls = (discoveredUrls + ChlhlSiteConfig.STANDINGS_PATH_CANDIDATES.map { "$resolvedBase$it" }).distinct()
        for (url in urls) {
            val html = fetchHtml(url).getOrNull() ?: continue
            val result = parser.parseStandings(html, url)
            if (result.second.isNotEmpty()) return result
        }
        return emptyList<Division>() to emptyList()
    }

    private fun fetchPlayersFromCandidates(resolvedBase: String, discoveredUrls: List<String>): List<Player> {
        val urls = (discoveredUrls + ChlhlSiteConfig.PLAYERS_PATH_CANDIDATES.map { "$resolvedBase$it" }).distinct()
        for (url in urls) {
            val html = fetchHtml(url).getOrNull() ?: continue
            val parsed = parser.parsePlayersList(html, url)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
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
