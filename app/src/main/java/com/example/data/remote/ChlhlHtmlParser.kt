package com.example.data.remote

import com.example.data.model.Division
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchEvent
import com.example.data.model.MatchEventType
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
import com.example.data.repository.CachePolicy
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DivisionLink(
    val url: String,
    val name: String
)

data class DiscoveredLinks(
    val calendarUrls: List<String> = emptyList(),
    val standingsUrls: List<String> = emptyList(),
    val teamsUrls: List<String> = emptyList(),
    val playersUrls: List<String> = emptyList(),
    val divisionLinks: List<DivisionLink> = emptyList()
)

class ChlhlHtmlParser {

    private val dateRegex = Regex("""(\d{1,2})\.(\d{1,2})\.(\d{2,4})""")
    private val russianMonthDateRegex = Regex(
        """(\d{1,2})\s+(янв\p{L}*|фев\p{L}*|мар\p{L}*|апр\p{L}*|ма[йя]\p{L}*|июн\p{L}*|июл\p{L}*|авг\p{L}*|сен\p{L}*|окт\p{L}*|ноя\p{L}*|дек\p{L}*)(?:\s+(\d{4}))?""",
        RegexOption.IGNORE_CASE
    )
    private val timeRegex = Regex("""(\d{1,2}):(\d{2})""")
    private val scoreRegex = Regex("""(\d{1,2})\s*[:\-–]\s*(\d{1,2})""")
    private val jerseyRegex = Regex("""#?\s*(\d{1,2})""")
    private val displayDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru", "RU"))
    private val displayTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale("ru", "RU"))

    fun discoverNavigationLinks(html: String, baseUrl: String): DiscoveredLinks {
        val doc = Jsoup.parse(html, baseUrl)
        val calendar = linkedSetOf<String>()
        val standings = linkedSetOf<String>()
        val teams = linkedSetOf<String>()
        val players = linkedSetOf<String>()
        val divisionLinks = discoverDivisionLinks(doc, baseUrl)
        val baseHost = baseUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)

        doc.select("a[href]").forEach { anchor ->
            val rawHref = anchor.attr("href").trim()
            if (rawHref.isBlank() || rawHref.startsWith("#") ||
                rawHref.startsWith("mailto:", ignoreCase = true) ||
                rawHref.startsWith("tel:", ignoreCase = true) ||
                rawHref.startsWith("javascript:", ignoreCase = true)
            ) {
                return@forEach
            }
            val href = anchor.absUrl("href").trim()
            if (href.isBlank() || !isSameHostOrUnchecked(href, baseHost)) {
                return@forEach
            }
            val combined = "${anchor.text()} $href".lowercase(Locale.ROOT)
            if (ChlhlSiteConfig.CALENDAR_LINK_KEYWORDS.any { combined.contains(it) }) {
                calendar.add(href)
            }
            if (ChlhlSiteConfig.STANDINGS_LINK_KEYWORDS.any { combined.contains(it) }) {
                standings.add(href)
            }
            if (ChlhlSiteConfig.TEAMS_LINK_KEYWORDS.any { combined.contains(it) }) {
                teams.add(href)
            }
            if (ChlhlSiteConfig.PLAYERS_LINK_KEYWORDS.any { combined.contains(it) }) {
                players.add(href)
            }
        }

        divisionLinks.forEach { standings.add(it.url) }

        return DiscoveredLinks(
            calendarUrls = calendar.take(12),
            standingsUrls = standings.take(20),
            teamsUrls = teams.take(12),
            playersUrls = players.take(12),
            divisionLinks = divisionLinks.take(24)
        )
    }

    fun discoverDivisionLinks(html: String, baseUrl: String): List<DivisionLink> {
        val doc = Jsoup.parse(html, baseUrl)
        return discoverDivisionLinks(doc, baseUrl)
    }

    private fun discoverDivisionLinks(doc: Document, baseUrl: String): List<DivisionLink> {
        val byUrl = linkedMapOf<String, DivisionLink>()
        val baseHost = baseUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)
        val nonDivisionNavTexts = setOf(
            "главная", "новости", "контакты", "фото", "видео", "документы", "регламент",
            "правила", "календарь", "расписание", "игроки", "команды", "таблица",
            "турнирная таблица", "турнирные таблицы", "статистика", "бомбардиры",
            "снайперы", "ассистенты", "штрафники", "вратари", "арены", "катки", "архив",
            "все дивизионы", "все", "показать все"
        )

        fun addCandidate(rawUrl: String, rawLabel: String, requireCanonical: Boolean = false) {
            val resolved = resolveUrl(baseUrl, rawUrl) ?: return
            if (!isSameHostOrUnchecked(resolved, baseHost)) return
            val labelText = rawLabel.replace(Regex("""\s+"""), " ").trim()
            if (labelText.length !in 2..50) return
            val lowerLabel = labelText.lowercase(Locale.ROOT)
            if (lowerLabel in nonDivisionNavTexts) return

            val canonical = ChlhlSiteConfig.matchCanonicalDivisionName(labelText)
                ?: ChlhlSiteConfig.matchCanonicalDivisionName(resolved)
            val resolvedName = canonical ?: if (!requireCanonical) labelText else return
            byUrl.putIfAbsent(resolved, DivisionLink(url = resolved, name = resolvedName))
        }

        // 1. Обычные ссылки <a href="..."> (меню, выпадающие списки, переключатели дивизионов)
        doc.select("a[href]").forEach { anchor ->
            val rawHref = anchor.attr("href").trim()
            if (rawHref.isBlank() || rawHref.startsWith("#") ||
                rawHref.startsWith("mailto:", ignoreCase = true) ||
                rawHref.startsWith("tel:", ignoreCase = true) ||
                rawHref.startsWith("javascript:", ignoreCase = true)
            ) {
                return@forEach
            }
            val absHref = anchor.absUrl("href").trim().ifBlank { rawHref }
            val text = anchor.text().trim()
            val canonical = ChlhlSiteConfig.matchCanonicalDivisionName(text)
            if (canonical != null) {
                addCandidate(absHref, canonical, requireCanonical = false)
            } else {
                val lowerHref = absHref.lowercase(Locale.ROOT)
                val looksLikeDivisionUrl = lowerHref.contains("division") ||
                    lowerHref.contains("div=") ||
                    lowerHref.contains("div_id=") ||
                    lowerHref.contains("tournament") ||
                    lowerHref.contains("turnir") ||
                    lowerHref.contains("group=") ||
                    lowerHref.contains("league=")
                if (looksLikeDivisionUrl && text.length in 2..40) {
                    addCandidate(absHref, text, requireCanonical = false)
                }
            }
        }

        // 2. Выпадающие списки <select><option> (URL в value либо GET-параметр формы)
        doc.select("select").forEach { select ->
            val selectMeta = "${select.attr("name")} ${select.attr("id")} ${select.className()}".lowercase(Locale.ROOT)
            val options = select.select("option")
            val canonicalMatches = options.count { ChlhlSiteConfig.matchCanonicalDivisionName(it.text()) != null }
            val isDivisionSelect = canonicalMatches >= 2 ||
                selectMeta.contains("div") ||
                selectMeta.contains("turnir") ||
                selectMeta.contains("tournament") ||
                selectMeta.contains("league") ||
                selectMeta.contains("group")
            if (!isDivisionSelect) return@forEach

            val selectName = select.attr("name").trim()
            val formAction = select.parents().firstOrNull { it.tagName() == "form" }
                ?.absUrl("action")?.ifBlank { null }
                ?: baseUrl

            options.forEach { option ->
                val optValue = option.attr("value").trim()
                val optText = option.text().trim()
                if (optValue.isBlank() || optValue == "0" || optValue == "#") return@forEach
                val resolvedUrl = when {
                    optValue.startsWith("http://", ignoreCase = true) ||
                        optValue.startsWith("https://", ignoreCase = true) ||
                        optValue.startsWith("/") ||
                        optValue.startsWith("?") ||
                        optValue.contains(".php", ignoreCase = true) ||
                        optValue.contains(".html", ignoreCase = true) -> resolveUrl(baseUrl, optValue)
                    selectName.isNotBlank() -> buildUrlWithQueryParam(formAction, selectName, optValue)
                    else -> null
                } ?: return@forEach
                addCandidate(resolvedUrl, optText, requireCanonical = canonicalMatches > 0 && ChlhlSiteConfig.matchCanonicalDivisionName(optText) == null)
            }
        }

        // 3. Кнопки и вкладки с data-url / data-href / data-ajax / onclick
        val onclickUrlRegex = Regex("""(?:location(?:\.href)?\s*=\s*|window\.open\(\s*)['"]([^'"]+)['"]""")
        doc.select("[data-url], [data-href], [data-ajax], [onclick]").forEach { el ->
            val label = el.text().trim()
            if (ChlhlSiteConfig.matchCanonicalDivisionName(label) == null) return@forEach
            val candidateUrl = el.attr("data-url").ifBlank {
                el.attr("data-href").ifBlank {
                    el.attr("data-ajax").ifBlank {
                        onclickUrlRegex.find(el.attr("onclick"))?.groupValues?.getOrNull(1).orEmpty()
                    }
                }
            }
            if (candidateUrl.isNotBlank()) {
                addCandidate(candidateUrl, label, requireCanonical = true)
            }
        }

        return byUrl.values.sortedWith(
            compareBy<DivisionLink> { ChlhlSiteConfig.divisionSortOrder(it.name) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    fun discoverTeamPageUrls(html: String, baseUrl: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(html, baseUrl)
        val links = linkedMapOf<String, String>()
        doc.select("a[href]").forEach { anchor ->
            val href = anchor.absUrl("href").trim()
            val name = anchor.text().trim()
            val lowerHref = href.lowercase(Locale.ROOT)
            if (name.length >= 2 && (lowerHref.contains("team") || lowerHref.contains("club") || lowerHref.contains("komand"))) {
                links.putIfAbsent(href, name)
            }
        }
        return links.entries.map { it.key to it.value }.take(16)
    }

    fun parseMatches(html: String, baseUrl: String, defaultDivision: String = "ЧЛХЛ"): List<HockeyMatch> {
        val doc = Jsoup.parse(html, baseUrl)
        val parsed = mutableListOf<HockeyMatch>()

        val cards = doc.select(ChlhlSiteConfig.Selectors.MATCH_CARD)
        for (card in cards) {
            parseMatchElement(card, defaultDivision)?.let { parsed.add(it) }
        }

        if (parsed.isEmpty()) {
            doc.select("table").forEach { table ->
                val headers = table.select("thead th, tr:first-child th").map { it.text().lowercase(Locale.ROOT) }
                val looksLikeSchedule = headers.any { it.contains("дата") || it.contains("матч") || it.contains("арена") || it.contains("каток") }
                if (looksLikeSchedule) {
                    val rows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
                    rows.forEach { row ->
                        parseMatchTableRow(row, headers, defaultDivision)?.let { parsed.add(it) }
                    }
                }
            }
        }

        return parsed.distinctBy { it.id }
    }

    private fun parseMatchElement(element: Element, defaultDivision: String): HockeyMatch? {
        val homeEl = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_HOME_TEAM)
        val awayEl = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_AWAY_TEAM)
        val homeName = homeEl?.text()?.trim().orEmpty()
        val awayName = awayEl?.text()?.trim().orEmpty()
        if (homeName.isBlank() || awayName.isBlank()) return null

        val rawDivision = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_DIVISION)
            ?.text()?.trim()?.ifBlank { null } ?: defaultDivision
        val divisionName = ChlhlSiteConfig.normalizeDivisionName(rawDivision)
        val dateText = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_DATE)?.text()?.trim().orEmpty()
        val timeText = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_TIME)?.text()?.trim().orEmpty()
        val combinedDateTime = "$dateText $timeText ${element.text()}"

        val (epochMillis, dateLabel, timeLabel) = extractDateTime(combinedDateTime)
        val arenaName = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_ARENA)
            ?.text()?.trim()?.ifBlank { "Арена уточняется" } ?: "Арена уточняется"
        val arenaAddress = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_ADDRESS)
            ?.text()?.trim().orEmpty()

        val scoreText = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_SCORE)?.text()?.trim().orEmpty()
        val scoreMatch = scoreRegex.find(scoreText)
        val homeScore = scoreMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val awayScore = scoreMatch?.groupValues?.getOrNull(2)?.toIntOrNull()

        val statusRaw = element.selectFirst(ChlhlSiteConfig.Selectors.MATCH_STATUS)?.text()?.trim().orEmpty()
        val status = resolveMatchStatus(statusRaw, homeScore, awayScore, epochMillis)

        val homeLogo = homeEl?.selectFirst("img")?.absUrl("src")?.ifBlank { null }
        val awayLogo = awayEl?.selectFirst("img")?.absUrl("src")?.ifBlank { null }
        val sourceUrl = element.selectFirst("a[href]")?.absUrl("href").orEmpty()
        val explicitId = element.attr("data-match-id").ifBlank {
            stableId("match", "$divisionName|$dateLabel|$timeLabel|$homeName|$awayName")
        }

        val periodScores = parsePeriodScores(element)
        val events = parseProtocolEvents(element)

        return HockeyMatch(
            id = explicitId,
            divisionId = stableId("div", divisionName),
            divisionName = divisionName,
            homeTeamId = stableId("team", homeName),
            homeTeamName = homeName,
            homeTeamLogoUrl = homeLogo,
            awayTeamId = stableId("team", awayName),
            awayTeamName = awayName,
            awayTeamLogoUrl = awayLogo,
            startEpochMillis = epochMillis,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            arenaName = arenaName,
            arenaAddress = arenaAddress,
            status = status,
            homeScore = homeScore,
            awayScore = awayScore,
            periodScores = periodScores,
            events = events,
            sourceUrl = sourceUrl
        )
    }

    private fun parseMatchTableRow(row: Element, headers: List<String>, defaultDivision: String): HockeyMatch? {
        val cells = row.select("td")
        if (cells.size < 3) return null

        fun cellByKeyword(vararg keywords: String): String {
            val idx = headers.indexOfFirst { h -> keywords.any { h.contains(it) } }
            return if (idx in cells.indices) cells[idx].text().trim() else ""
        }

        val dateRaw = cellByKeyword("дата", "день")
        val timeRaw = cellByKeyword("время", "начал")
        val arenaRaw = cellByKeyword("арена", "каток", "место", "лед")
        val rawDivision = cellByKeyword("дивизион", "лига").ifBlank { defaultDivision }
        val divisionRaw = ChlhlSiteConfig.normalizeDivisionName(rawDivision)
        val scoreRaw = cellByKeyword("счёт", "счет", "результат")

        var homeName = cellByKeyword("хозяева", "команда 1")
        var awayName = cellByKeyword("гости", "команда 2")
        if (homeName.isBlank() || awayName.isBlank()) {
            val matchCell = cellByKeyword("матч", "команды", "игра")
            val parts = matchCell.split("—", "-", "–", " vs ", ":")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (parts.size >= 2) {
                homeName = parts[0]
                awayName = parts[1]
            }
        }
        if (homeName.isBlank() || awayName.isBlank()) return null

        val (epochMillis, dateLabel, timeLabel) = extractDateTime("$dateRaw $timeRaw")
        val scoreMatch = scoreRegex.find(scoreRaw)
        val homeScore = scoreMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val awayScore = scoreMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
        val status = resolveMatchStatus(row.text(), homeScore, awayScore, epochMillis)
        val sourceUrl = row.selectFirst("a[href]")?.absUrl("href").orEmpty()

        return HockeyMatch(
            id = stableId("match", "$divisionRaw|$dateLabel|$timeLabel|$homeName|$awayName"),
            divisionId = stableId("div", divisionRaw),
            divisionName = divisionRaw,
            homeTeamId = stableId("team", homeName),
            homeTeamName = homeName,
            awayTeamId = stableId("team", awayName),
            awayTeamName = awayName,
            startEpochMillis = epochMillis,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            arenaName = arenaRaw.ifBlank { "Арена уточняется" },
            status = status,
            homeScore = homeScore,
            awayScore = awayScore,
            sourceUrl = sourceUrl
        )
    }

    fun parseMatchDetail(html: String, baseUrl: String, existing: HockeyMatch): HockeyMatch {
        val doc = Jsoup.parse(html, baseUrl)
        val periodScores = parsePeriodScores(doc).ifEmpty { existing.periodScores }
        val events = parseProtocolEvents(doc).ifEmpty { existing.events }
        val arenaAddress = doc.selectFirst(ChlhlSiteConfig.Selectors.MATCH_ADDRESS)
            ?.text()?.trim()?.ifBlank { null } ?: existing.arenaAddress
        return existing.copy(
            arenaAddress = arenaAddress,
            periodScores = periodScores,
            events = events
        )
    }

    private fun parsePeriodScores(root: Element): List<PeriodScore> {
        val results = mutableListOf<PeriodScore>()
        root.select(ChlhlSiteConfig.Selectors.PROTOCOL_PERIOD).forEachIndexed { index, el ->
            val label = el.attr("data-period").ifBlank {
                el.selectFirst(".period-label")?.text()?.trim() ?: "${index + 1}П"
            }
            val match = scoreRegex.find(el.text())
            if (match != null) {
                val h = match.groupValues[1].toIntOrNull() ?: return@forEachIndexed
                val a = match.groupValues[2].toIntOrNull() ?: return@forEachIndexed
                results.add(PeriodScore(label = label, homeGoals = h, awayGoals = a))
            }
        }
        return results
    }

    private fun parseProtocolEvents(root: Element): List<MatchEvent> {
        val events = mutableListOf<MatchEvent>()
        root.select(ChlhlSiteConfig.Selectors.PROTOCOL_EVENT).forEach { el ->
            val period = el.selectFirst(".period, td.period")?.text()?.trim().orEmpty().ifBlank { "1П" }
            val time = timeRegex.find(el.selectFirst(".time, td.time")?.text() ?: el.text())?.value ?: "00:00"
            val team = el.selectFirst(".team, td.team")?.text()?.trim().orEmpty()
            val playerEl = el.selectFirst(".player, td.player, a[href*='player']")
            val playerName = playerEl?.text()?.trim().orEmpty()
            if (playerName.isBlank()) return@forEach

            val assists = el.select(".assist, .assists a").map { it.text().trim() }.filter { it.isNotBlank() }
            val strength = el.selectFirst(".strength, .badge")?.text()?.trim().orEmpty()
            val rawLower = "${el.className()} ${el.text()}".lowercase(Locale.ROOT)
            val isPenalty = rawLower.contains("penalty") || rawLower.contains("удален") || rawLower.contains("штр")
            val penaltyMinutes = if (isPenalty) {
                Regex("""(\d+)\s*мин""").find(rawLower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 2
            } else {
                null
            }
            val desc = el.selectFirst(".reason, .description, td.reason")?.text()?.trim().orEmpty()

            events.add(
                MatchEvent(
                    period = period,
                    time = time,
                    type = if (isPenalty) MatchEventType.PENALTY else MatchEventType.GOAL,
                    teamName = team,
                    primaryPlayerName = playerName,
                    primaryPlayerId = stableId("player", playerName),
                    assistPlayerNames = assists,
                    strengthTag = strength,
                    penaltyMinutes = penaltyMinutes,
                    description = desc
                )
            )
        }
        return events
    }

    fun parseStandings(
        html: String,
        baseUrl: String,
        defaultDivisionName: String? = null
    ): Pair<List<Division>, List<StandingRow>> {
        val doc = Jsoup.parse(html, baseUrl)
        val divisions = linkedMapOf<String, Division>()
        val standings = mutableListOf<StandingRow>()
        val tabLabelsById = extractTabLabelsById(doc)
        val orderedTabLabels = extractOrderedDivisionTabLabels(doc)

        data class MatchedStandingsTable(
            val table: Element,
            val headers: List<String>,
            val teamIdx: Int,
            val pointsIdx: Int,
            val headerFromBodyFirstRow: Boolean
        )

        val matchedTables = doc.select(ChlhlSiteConfig.Selectors.STANDINGS_TABLE).mapNotNull { table ->
            val thHeaders = table.select("thead th, tr:first-child th").map { it.text().trim().lowercase(Locale.ROOT) }
            val usedFirstRowTd = thHeaders.isEmpty()
            val headers = if (usedFirstRowTd) {
                table.select("tr:first-child td").map { it.text().trim().lowercase(Locale.ROOT) }
            } else {
                thHeaders
            }
            val teamIdx = headers.indexOfFirst { it.contains("команд") || it.contains("клуб") || it.contains("назван") }
            val pointsIdx = headers.indexOfFirst {
                it == "о" || it == "оч" || it == "pts" || it.contains("очк")
            }
            if (teamIdx == -1 || pointsIdx == -1) return@mapNotNull null
            MatchedStandingsTable(
                table = table,
                headers = headers,
                teamIdx = teamIdx,
                pointsIdx = pointsIdx,
                headerFromBodyFirstRow = usedFirstRowTd
            )
        }

        matchedTables.forEachIndexed { tableIdx, matched ->
            val table = matched.table
            val headers = matched.headers
            val teamIdx = matched.teamIdx
            val pointsIdx = matched.pointsIdx

            val divisionName = resolveTableDivisionName(
                doc = doc,
                table = table,
                standingsTableIndex = tableIdx,
                totalStandingsTables = matchedTables.size,
                tabLabelsById = tabLabelsById,
                orderedTabLabels = orderedTabLabels,
                defaultDivisionName = defaultDivisionName,
                baseUrl = baseUrl
            )
            val divisionId = stableId("div", divisionName)
            divisions[divisionId] = Division(id = divisionId, name = divisionName)

            val gamesIdx = headers.indexOfFirst { it == "и" || it.contains("игр") }
            val winsIdx = headers.indexOfFirst { it == "в" || it.startsWith("выиг") || it.startsWith("побед") }
            val otWinsIdx = headers.indexOfFirst { it == "во" || it == "вб" || it.contains("во/вб") }
            val lossesIdx = headers.indexOfFirst { it == "п" || it.startsWith("пораж") }
            val otLossesIdx = headers.indexOfFirst { it == "по" || it == "пб" || it.contains("по/пб") }
            val goalsIdx = headers.indexOfFirst { it == "ш" || it.contains("шайб") || it.contains("з-п") }
            val goalsForIdx = headers.indexOfFirst { it == "зш" || it == "з" || it.contains("забит") }
            val goalsAgainstIdx = headers.indexOfFirst { it == "пш" || it.contains("пропущ") }
            val rankIdx = headers.indexOfFirst { it == "м" || it == "#" || it == "№" || it.contains("мест") }

            val rawRows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
            val rows = if (matched.headerFromBodyFirstRow && rawRows.isNotEmpty() && rawRows.first() == table.selectFirst("tr")) {
                rawRows.drop(1)
            } else {
                rawRows
            }

            rows.forEachIndexed { rowIdx, row ->
                val cells = row.select("td")
                if (teamIdx !in cells.indices || pointsIdx !in cells.indices) return@forEachIndexed

                val teamCell = cells[teamIdx]
                val teamName = teamCell.text().trim()
                if (teamName.isBlank()) return@forEachIndexed

                val rank = cells.getOrNull(rankIdx)?.text()?.trim()?.toIntOrNull() ?: (rowIdx + 1)
                val teamLogo = teamCell.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                val games = cells.getOrNull(gamesIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val wins = cells.getOrNull(winsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val otWins = cells.getOrNull(otWinsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val losses = cells.getOrNull(lossesIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val otLosses = cells.getOrNull(otLossesIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val points = cells.getOrNull(pointsIdx)?.text()?.trim()?.toIntOrNull() ?: 0

                val goalsText = cells.getOrNull(goalsIdx)?.text()?.trim().orEmpty()
                val goalsMatch = scoreRegex.find(goalsText)
                val goalsFor = goalsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?: cells.getOrNull(goalsForIdx)?.text()?.trim()?.toIntOrNull()
                    ?: 0
                val goalsAgainst = goalsMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                    ?: cells.getOrNull(goalsAgainstIdx)?.text()?.trim()?.toIntOrNull()
                    ?: 0
                val isPlayoff = row.hasClass("playoff") || rank <= 4

                val teamId = stableId("team", teamName)
                standings.add(
                    StandingRow(
                        id = "${divisionId}_$teamId",
                        divisionId = divisionId,
                        divisionName = divisionName,
                        rank = rank,
                        teamId = teamId,
                        teamName = teamName,
                        teamLogoUrl = teamLogo,
                        gamesPlayed = games,
                        wins = wins,
                        overtimeWins = otWins,
                        losses = losses,
                        overtimeLosses = otLosses,
                        goalsFor = goalsFor,
                        goalsAgainst = goalsAgainst,
                        points = points,
                        isPlayoffZone = isPlayoff
                    )
                )
            }
        }

        return ChlhlSiteConfig.sortDivisions(divisions.values.toList()) to standings
    }

    /**
     * Удаляет дубликаты вида «Дивизион 1» при наличии реальных именованных дивизионов
     * и гарантирует наличие всех официальных дивизионов ЧЛХЛ в правильном порядке.
     */
    fun reconcileOfficialDivisions(
        discoveredDivisions: List<Division>,
        standings: List<StandingRow>,
        includeAllOfficialDivisions: Boolean = true
    ): Pair<List<Division>, List<StandingRow>> {
        val realDivisions = discoveredDivisions.filterNot { ChlhlSiteConfig.isGenericDivisionName(it.name) }
        val teamIdsByRealDivision = standings
            .filterNot { ChlhlSiteConfig.isGenericDivisionName(it.divisionName) }
            .groupBy { it.divisionId }
            .mapValues { (_, rows) -> rows.map { it.teamId }.toSet() }

        val droppedGenericDivisionIds = mutableSetOf<String>()
        val standingsByDiv = standings.groupBy { it.divisionId }
        discoveredDivisions
            .filter { ChlhlSiteConfig.isGenericDivisionName(it.name) }
            .forEach { genericDiv ->
                val genericTeams = standingsByDiv[genericDiv.id].orEmpty().map { it.teamId }.toSet()
                val duplicatedInReal = genericTeams.isNotEmpty() && teamIdsByRealDivision.values.any { realTeams ->
                    val overlap = genericTeams.count { it in realTeams }
                    overlap * 2 >= genericTeams.size
                }
                if (duplicatedInReal || (genericTeams.isEmpty() && (realDivisions.isNotEmpty() || includeAllOfficialDivisions))) {
                    droppedGenericDivisionIds.add(genericDiv.id)
                }
            }

        val cleanedStandings = standings.filterNot { it.divisionId in droppedGenericDivisionIds }
        val mergedDivisions = linkedMapOf<String, Division>()
        if (includeAllOfficialDivisions) {
            ChlhlSiteConfig.officialDivisionModels { name -> stableId("div", name) }.forEach { div ->
                mergedDivisions[div.id] = div
            }
        }
        discoveredDivisions
            .filterNot { it.id in droppedGenericDivisionIds }
            .forEach { div ->
                mergedDivisions[div.id] = div
            }

        return ChlhlSiteConfig.sortDivisions(mergedDivisions.values.toList()) to cleanedStandings
    }

    fun parsePlayersList(html: String, baseUrl: String, defaultTeamName: String = "", defaultDivisionName: String = "ЧЛХЛ"): List<Player> {
        val doc = Jsoup.parse(html, baseUrl)
        val players = mutableListOf<Player>()

        doc.select("table").forEach { table ->
            val headers = table.select("thead th, tr:first-child th").map { it.text().trim().lowercase(Locale.ROOT) }
            val nameIdx = headers.indexOfFirst { it.contains("игрок") || it.contains("фио") || it.contains("хоккеист") }
            if (nameIdx == -1) return@forEach

            val numIdx = headers.indexOfFirst { it == "№" || it == "#" || it.contains("номер") }
            val teamIdx = headers.indexOfFirst { it.contains("команд") || it.contains("клуб") }
            val posIdx = headers.indexOfFirst { it.contains("амплуа") || it.contains("поз") }
            val gamesIdx = headers.indexOfFirst { it == "и" || it.contains("игр") || it.contains("матч") }
            val goalsIdx = headers.indexOfFirst { it == "г" || it.contains("гол") }
            val assistsIdx = headers.indexOfFirst { it == "п" || it.contains("перед") || it.contains("пас") }
            val pointsIdx = headers.indexOfFirst { it == "о" || it.contains("очк") }
            val pimIdx = headers.indexOfFirst { it.contains("штр") || it.contains("штраф") }
            val plusMinusIdx = headers.indexOfFirst { it.contains("+/-") || it.contains("полез") }
            val heightIdx = headers.indexOfFirst { it.contains("рост") }
            val weightIdx = headers.indexOfFirst { it.contains("вес") }
            val handIdx = headers.indexOfFirst { it.contains("хват") }

            val rows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
            rows.forEach { row ->
                val cells = row.select("td")
                if (nameIdx !in cells.indices) return@forEach
                val nameCell = cells[nameIdx]
                val fullName = nameCell.text().trim()
                if (fullName.isBlank()) return@forEach

                val teamName = cells.getOrNull(teamIdx)?.text()?.trim()?.ifBlank { defaultTeamName } ?: defaultTeamName
                val goals = cells.getOrNull(goalsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val assists = cells.getOrNull(assistsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                val points = cells.getOrNull(pointsIdx)?.text()?.trim()?.toIntOrNull() ?: (goals + assists)
                val sourceUrl = nameCell.selectFirst("a[href]")?.absUrl("href").orEmpty()
                val photoUrl = row.selectFirst("img")?.absUrl("src")?.ifBlank { null }

                players.add(
                    Player(
                        id = stableId("player", "$fullName|$teamName"),
                        fullName = fullName,
                        photoUrl = photoUrl,
                        jerseyNumber = cells.getOrNull(numIdx)?.text()?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() },
                        position = parsePosition(cells.getOrNull(posIdx)?.text()),
                        stickHand = parseStickHand(cells.getOrNull(handIdx)?.text()),
                        heightCm = cells.getOrNull(heightIdx)?.text()?.let { extractNumber(it) },
                        weightKg = cells.getOrNull(weightIdx)?.text()?.let { extractNumber(it) },
                        currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
                        currentTeamName = teamName.ifBlank { "Команда не указана" },
                        divisionId = stableId("div", defaultDivisionName),
                        divisionName = defaultDivisionName,
                        gamesPlayed = cells.getOrNull(gamesIdx)?.text()?.trim()?.toIntOrNull() ?: 0,
                        goals = goals,
                        assists = assists,
                        points = points,
                        penaltyMinutes = cells.getOrNull(pimIdx)?.text()?.trim()?.toIntOrNull() ?: 0,
                        plusMinus = cells.getOrNull(plusMinusIdx)?.text()?.trim()?.replace("+", "")?.toIntOrNull(),
                        sourceUrl = sourceUrl
                    )
                )
            }
        }

        return players.distinctBy { it.id }
    }

    fun parsePlayerProfile(html: String, baseUrl: String, existing: Player? = null): Player? {
        val doc = Jsoup.parse(html, baseUrl)
        val root = doc.selectFirst(ChlhlSiteConfig.Selectors.PLAYER_PROFILE_ROOT) ?: doc
        val fullName = root.selectFirst("h1, .player-name")?.text()?.trim()
            ?.ifBlank { existing?.fullName } ?: existing?.fullName ?: return null

        val fields = extractKeyValueFields(root)

        val number = root.selectFirst(".jersey-number, .player-number")?.text()
            ?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            ?: fields["номер"]?.let { extractNumber(it) }
            ?: existing?.jerseyNumber

        val teamName = root.selectFirst(".player-team, .current-team")?.text()?.trim()
            ?.ifBlank { null }
            ?: fields["команда"]
            ?: existing?.currentTeamName
            ?: "Команда не указана"

        val position = parsePosition(
            root.selectFirst(".player-position")?.text() ?: fields["амплуа"]
        ).takeIf { it != PlayerPosition.UNKNOWN } ?: existing?.position ?: PlayerPosition.UNKNOWN

        val stickHand = parseStickHand(
            root.selectFirst(".stick-hand")?.text() ?: fields["хват"] ?: fields["хват клюшки"]
        ).takeIf { it != StickHand.UNKNOWN } ?: existing?.stickHand ?: StickHand.UNKNOWN

        val heightCm = (root.selectFirst(".player-height")?.text() ?: fields["рост"])?.let { extractNumber(it) }
            ?: existing?.heightCm
        val weightKg = (root.selectFirst(".player-weight")?.text() ?: fields["вес"])?.let { extractNumber(it) }
            ?: existing?.weightKg
        val birthDate = (root.selectFirst(".birth-date")?.text() ?: fields["дата рождения"])?.trim()
            ?: existing?.birthDate
        val age = fields["возраст"]?.let { extractNumber(it) } ?: existing?.age
        val sportStatus = fields["статус"] ?: fields["разряд"] ?: existing?.sportStatus
        val photoUrl = root.selectFirst(".player-photo img, .avatar img")?.absUrl("src")?.ifBlank { null }
            ?: existing?.photoUrl

        val careerHistory = parseCareerHistory(root).ifEmpty { existing?.careerHistory.orEmpty() }
        val achievements = parseAchievements(root).ifEmpty { existing?.achievements.orEmpty() }
        val recentGames = parseRecentGames(root).ifEmpty { existing?.recentGames.orEmpty() }

        val gamesPlayed = fields["игры"]?.let { extractNumber(it) }
            ?: fields["матчи"]?.let { extractNumber(it) }
            ?: careerHistory.sumOf { it.gamesPlayed }.takeIf { it > 0 }
            ?: existing?.gamesPlayed ?: 0
        val goals = fields["голы"]?.let { extractNumber(it) }
            ?: careerHistory.sumOf { it.goals }.takeIf { it > 0 }
            ?: existing?.goals ?: 0
        val assists = fields["передачи"]?.let { extractNumber(it) }
            ?: careerHistory.sumOf { it.assists }.takeIf { it > 0 }
            ?: existing?.assists ?: 0
        val points = fields["очки"]?.let { extractNumber(it) }
            ?: (goals + assists).takeIf { it > 0 }
            ?: existing?.points ?: 0
        val penaltyMinutes = (fields["штраф"] ?: fields["штр"])?.let { extractNumber(it) }
            ?: careerHistory.sumOf { it.penaltyMinutes }.takeIf { it > 0 }
            ?: existing?.penaltyMinutes ?: 0
        val plusMinus = fields["+/-"]?.replace("+", "")?.trim()?.toIntOrNull() ?: existing?.plusMinus

        val goalsAgainst = fields["пропущено"]?.let { extractNumber(it) } ?: existing?.goalsAgainst
        val gaa = (fields["кн"] ?: fields["коэффициент надёжности"])?.replace(",", ".")?.toDoubleOrNull()
            ?: existing?.goalsAgainstAvg
        val savePct = (fields["%об"] ?: fields["% отражённых"])?.replace("%", "")?.replace(",", ".")?.trim()?.toDoubleOrNull()
            ?: existing?.savePercentage
        val shutouts = (fields["сухие"] ?: fields["игр на ноль"])?.let { extractNumber(it) } ?: existing?.shutouts

        return Player(
            id = existing?.id ?: stableId("player", "$fullName|$teamName"),
            fullName = fullName,
            photoUrl = photoUrl,
            jerseyNumber = number,
            position = position,
            stickHand = stickHand,
            heightCm = heightCm,
            weightKg = weightKg,
            birthDate = birthDate,
            age = age,
            sportStatus = sportStatus,
            currentTeamId = stableId("team", teamName),
            currentTeamName = teamName,
            divisionId = existing?.divisionId ?: stableId("div", "ЧЛХЛ"),
            divisionName = existing?.divisionName ?: "ЧЛХЛ",
            gamesPlayed = gamesPlayed,
            goals = goals,
            assists = assists,
            points = points,
            penaltyMinutes = penaltyMinutes,
            plusMinus = plusMinus,
            goalsAgainst = goalsAgainst,
            goalsAgainstAvg = gaa,
            savePercentage = savePct,
            shutouts = shutouts,
            careerHistory = careerHistory,
            achievements = achievements,
            recentGames = recentGames,
            sourceUrl = existing?.sourceUrl?.ifBlank { baseUrl } ?: baseUrl
        )
    }

    private fun extractKeyValueFields(root: Element): Map<String, String> {
        val map = mutableMapOf<String, String>()
        root.select("dl").forEach { dl ->
            val dts = dl.select("dt")
            val dds = dl.select("dd")
            dts.zip(dds).forEach { (dt, dd) ->
                val key = dt.text().trim().trimEnd(':').lowercase(Locale.ROOT)
                val value = dd.text().trim()
                if (key.isNotBlank() && value.isNotBlank()) map[key] = value
            }
        }
        root.select(".player-meta li, .bio-item, .stat-item, .info-row").forEach { item ->
            val label = item.selectFirst(".label, .meta-key, strong, span:first-child")?.text()?.trim()?.trimEnd(':')
            val value = item.selectFirst(".value, .meta-value, span:last-child")?.text()?.trim()
            if (!label.isNullOrBlank() && !value.isNullOrBlank() && label != value) {
                map[label.lowercase(Locale.ROOT)] = value
            } else {
                val parts = item.text().split(":", limit = 2)
                if (parts.size == 2) {
                    map[parts[0].trim().lowercase(Locale.ROOT)] = parts[1].trim()
                }
            }
        }
        return map
    }

    private fun parseCareerHistory(root: Element): List<PlayerCareerEntry> {
        val entries = mutableListOf<PlayerCareerEntry>()
        val table = root.selectFirst(ChlhlSiteConfig.Selectors.PLAYER_CAREER_TABLE) ?: return emptyList()
        val headers = table.select("thead th, tr:first-child th").map { it.text().trim().lowercase(Locale.ROOT) }
        val seasonIdx = headers.indexOfFirst { it.contains("сезон") }
        val teamIdx = headers.indexOfFirst { it.contains("команд") || it.contains("клуб") }
        if (teamIdx == -1) return emptyList()

        val divIdx = headers.indexOfFirst { it.contains("дивизион") || it.contains("турнир") }
        val gamesIdx = headers.indexOfFirst { it == "и" || it.contains("матч") || it.contains("игр") }
        val goalsIdx = headers.indexOfFirst { it == "г" || it.contains("гол") }
        val assistsIdx = headers.indexOfFirst { it == "п" || it.contains("перед") }
        val pointsIdx = headers.indexOfFirst { it == "о" || it.contains("очк") }
        val pimIdx = headers.indexOfFirst { it.contains("штр") }

        val rows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
        rows.forEach { row ->
            val cells = row.select("td")
            val teamName = cells.getOrNull(teamIdx)?.text()?.trim().orEmpty()
            if (teamName.isBlank()) return@forEach
            val goals = cells.getOrNull(goalsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
            val assists = cells.getOrNull(assistsIdx)?.text()?.trim()?.toIntOrNull() ?: 0
            entries.add(
                PlayerCareerEntry(
                    season = cells.getOrNull(seasonIdx)?.text()?.trim().orEmpty(),
                    teamName = teamName,
                    teamId = stableId("team", teamName),
                    divisionName = cells.getOrNull(divIdx)?.text()?.trim().orEmpty(),
                    gamesPlayed = cells.getOrNull(gamesIdx)?.text()?.trim()?.toIntOrNull() ?: 0,
                    goals = goals,
                    assists = assists,
                    points = cells.getOrNull(pointsIdx)?.text()?.trim()?.toIntOrNull() ?: (goals + assists),
                    penaltyMinutes = cells.getOrNull(pimIdx)?.text()?.trim()?.toIntOrNull() ?: 0
                )
            )
        }
        return entries
    }

    private fun parseAchievements(root: Element): List<PlayerAchievement> {
        return root.select(ChlhlSiteConfig.Selectors.PLAYER_ACHIEVEMENT_ITEM).mapNotNull { el ->
            val title = el.selectFirst(".title, strong")?.text()?.trim() ?: el.text().trim()
            if (title.isBlank()) return@mapNotNull null
            val season = el.selectFirst(".season, .year")?.text()?.trim().orEmpty()
            val detail = el.selectFirst(".detail, small")?.text()?.trim().orEmpty()
            PlayerAchievement(title = title, season = season, detail = detail)
        }
    }

    private fun parseRecentGames(root: Element): List<PlayerGameLog> {
        return root.select(ChlhlSiteConfig.Selectors.PLAYER_GAME_LOG_ROW).mapNotNull { row ->
            val cells = row.select("td")
            if (cells.size < 4) return@mapNotNull null
            val dateLabel = cells[0].text().trim()
            val opponent = cells[1].text().trim()
            if (opponent.isBlank()) return@mapNotNull null
            PlayerGameLog(
                dateLabel = dateLabel,
                opponentName = opponent,
                goals = cells.getOrNull(2)?.text()?.trim()?.toIntOrNull() ?: 0,
                assists = cells.getOrNull(3)?.text()?.trim()?.toIntOrNull() ?: 0,
                penaltyMinutes = cells.getOrNull(4)?.text()?.trim()?.toIntOrNull() ?: 0
            )
        }
    }

    fun buildTeamsFromStandingsAndMatches(
        standings: List<StandingRow>,
        matches: List<HockeyMatch>
    ): List<Team> {
        val teamsMap = linkedMapOf<String, Team>()
        standings.forEach { row ->
            teamsMap[row.teamId] = Team(
                id = row.teamId,
                name = row.teamName,
                logoUrl = row.teamLogoUrl,
                divisionId = row.divisionId,
                divisionName = row.divisionName,
                rank = row.rank,
                points = row.points,
                recentForm = computeRecentForm(row.teamId, matches)
            )
        }
        matches.forEach { m ->
            if (!teamsMap.containsKey(m.homeTeamId)) {
                teamsMap[m.homeTeamId] = Team(
                    id = m.homeTeamId,
                    name = m.homeTeamName,
                    logoUrl = m.homeTeamLogoUrl,
                    divisionId = m.divisionId,
                    divisionName = m.divisionName,
                    recentForm = computeRecentForm(m.homeTeamId, matches)
                )
            }
            if (!teamsMap.containsKey(m.awayTeamId)) {
                teamsMap[m.awayTeamId] = Team(
                    id = m.awayTeamId,
                    name = m.awayTeamName,
                    logoUrl = m.awayTeamLogoUrl,
                    divisionId = m.divisionId,
                    divisionName = m.divisionName,
                    recentForm = computeRecentForm(m.awayTeamId, matches)
                )
            }
        }
        return teamsMap.values.toList()
    }

    private fun computeRecentForm(teamId: String, matches: List<HockeyMatch>): List<String> {
        return matches
            .filter {
                it.status == MatchStatus.FINISHED &&
                    it.homeScore != null && it.awayScore != null &&
                    (it.homeTeamId == teamId || it.awayTeamId == teamId)
            }
            .sortedByDescending { it.startEpochMillis }
            .take(5)
            .map { m ->
                val isHome = m.homeTeamId == teamId
                val teamGoals = if (isHome) m.homeScore!! else m.awayScore!!
                val oppGoals = if (isHome) m.awayScore!! else m.homeScore!!
                when {
                    teamGoals > oppGoals -> "В"
                    teamGoals < oppGoals -> "П"
                    else -> "Н"
                }
            }
    }

    private fun extractDateTime(raw: String): Triple<Long, String, String> {
        val dateMatch = dateRegex.find(raw)
        val rusMonthMatch = if (dateMatch == null) russianMonthDateRegex.find(raw) else null
        val timeMatch = timeRegex.find(raw)
        val currentYear = LocalDate.now(CachePolicy.CHELYABINSK_ZONE).year

        val localDate = when {
            dateMatch != null -> {
                val day = dateMatch.groupValues[1].toIntOrNull() ?: 1
                val month = dateMatch.groupValues[2].toIntOrNull() ?: 1
                val rawYear = dateMatch.groupValues[3].toIntOrNull() ?: currentYear
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                runCatching { LocalDate.of(year, month, day) }
                    .getOrElse { LocalDate.now(CachePolicy.CHELYABINSK_ZONE) }
            }
            rusMonthMatch != null -> {
                val day = rusMonthMatch.groupValues[1].toIntOrNull() ?: 1
                val month = parseRussianMonth(rusMonthMatch.groupValues[2]) ?: 1
                val year = rusMonthMatch.groupValues.getOrNull(3)?.toIntOrNull() ?: currentYear
                runCatching { LocalDate.of(year, month, day) }
                    .getOrElse { LocalDate.now(CachePolicy.CHELYABINSK_ZONE) }
            }
            else -> LocalDate.now(CachePolicy.CHELYABINSK_ZONE)
        }

        val localTime = if (timeMatch != null) {
            val hour = timeMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 19
            val minute = timeMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            LocalTime.of(hour, minute)
        } else {
            LocalTime.of(0, 0)
        }

        val zoned = LocalDateTime.of(localDate, localTime).atZone(CachePolicy.CHELYABINSK_ZONE)
        val dateLabel = localDate.format(displayDateFormatter)
        val timeLabel = if (timeMatch != null) localTime.format(displayTimeFormatter) else "—"
        return Triple(zoned.toInstant().toEpochMilli(), dateLabel, timeLabel)
    }

    private fun parseRussianMonth(token: String): Int? {
        val lower = token.lowercase(Locale.ROOT)
        return when {
            lower.startsWith("янв") -> 1
            lower.startsWith("фев") -> 2
            lower.startsWith("мар") -> 3
            lower.startsWith("апр") -> 4
            lower.startsWith("май") || lower.startsWith("мая") -> 5
            lower.startsWith("июн") -> 6
            lower.startsWith("июл") -> 7
            lower.startsWith("авг") -> 8
            lower.startsWith("сен") -> 9
            lower.startsWith("окт") -> 10
            lower.startsWith("ноя") -> 11
            lower.startsWith("дек") -> 12
            else -> null
        }
    }

    private fun resolveMatchStatus(
        rawText: String,
        homeScore: Int?,
        awayScore: Int?,
        epochMillis: Long
    ): MatchStatus {
        val lower = rawText.lowercase(Locale.ROOT)
        return when {
            lower.contains("live") || lower.contains("идёт") || lower.contains("идет") || lower.contains("онлайн") -> MatchStatus.LIVE
            lower.contains("перенес") || lower.contains("отмен") -> MatchStatus.POSTPONED
            lower.contains("заверш") || lower.contains("оконч") || lower.contains("итог") -> MatchStatus.FINISHED
            homeScore != null && awayScore != null -> MatchStatus.FINISHED
            epochMillis < System.currentTimeMillis() - 3L * 60L * 60L * 1000L -> MatchStatus.FINISHED
            else -> MatchStatus.UPCOMING
        }
    }

    private fun parsePosition(raw: String?): PlayerPosition {
        val lower = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            lower.contains("врат") || lower == "вр" || lower == "g" -> PlayerPosition.GOALIE
            lower.contains("защит") || lower == "зщ" || lower == "з" || lower == "d" -> PlayerPosition.DEFENSEMAN
            lower.contains("напад") || lower == "нп" || lower == "н" || lower == "f" || lower.contains("форвард") -> PlayerPosition.FORWARD
            else -> PlayerPosition.UNKNOWN
        }
    }

    private fun parseStickHand(raw: String?): StickHand {
        val lower = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            lower.contains("лев") || lower == "л" || lower == "l" || lower.contains("left") -> StickHand.LEFT
            lower.contains("прав") || lower == "п" || lower == "r" || lower.contains("right") -> StickHand.RIGHT
            else -> StickHand.UNKNOWN
        }
    }

    private fun extractNumber(raw: String): Int? = Regex("""(\d+)""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun resolveTableDivisionName(
        doc: Document,
        table: Element,
        standingsTableIndex: Int,
        totalStandingsTables: Int,
        tabLabelsById: Map<String, String>,
        orderedTabLabels: List<String>,
        defaultDivisionName: String?,
        baseUrl: String
    ): String {
        // 1. Явные атрибуты таблицы и <caption>
        val directAttr = listOf(
            table.attr("data-division"),
            table.attr("data-league"),
            table.attr("data-title"),
            table.attr("aria-label"),
            table.selectFirst("caption")?.text().orEmpty()
        ).firstOrNull { it.isNotBlank() }
        if (!directAttr.isNullOrBlank()) {
            return ChlhlSiteConfig.normalizeDivisionName(directAttr)
        }

        // 2. Привязка к tab-pane / aria-labelledby / data-tab через предков
        var ancestor: Element? = table
        var depth = 0
        while (ancestor != null && depth < 5) {
            val id = ancestor.id().trim()
            if (id.isNotBlank() && id in tabLabelsById) {
                return ChlhlSiteConfig.normalizeDivisionName(tabLabelsById.getValue(id))
            }
            val labelledBy = ancestor.attr("aria-labelledby").trim()
            if (labelledBy.isNotBlank()) {
                val labelText = doc.getElementById(labelledBy)?.text()?.trim()
                if (!labelText.isNullOrBlank()) {
                    return ChlhlSiteConfig.normalizeDivisionName(labelText)
                }
            }
            val dataTab = ancestor.attr("data-tab").ifBlank { ancestor.attr("data-division") }.trim()
            if (dataTab.isNotBlank()) {
                val mapped = tabLabelsById[dataTab] ?: dataTab
                return ChlhlSiteConfig.normalizeDivisionName(mapped)
            }
            ancestor = ancestor.parent()
            depth++
        }

        // 3. Ближайший заголовок таблицы (с подъёмом через обёрточные div/section, игнорируя header/nav)
        val nearestHeading = findNearestHeading(table)
        val canonicalHeading = nearestHeading?.let { ChlhlSiteConfig.matchCanonicalDivisionName(it) }
        if (canonicalHeading != null) {
            return canonicalHeading
        }

        // 4. Позиционное сопоставление вкладок дивизионов с несколькими таблицами на странице
        if (totalStandingsTables > 1 && orderedTabLabels.size >= totalStandingsTables) {
            val positional = orderedTabLabels.getOrNull(standingsTableIndex)
            if (!positional.isNullOrBlank()) {
                return ChlhlSiteConfig.normalizeDivisionName(positional)
            }
        }

        // 5. Явно переданный дивизион (например, из ссылки меню/выпадающего списка)
        if (!defaultDivisionName.isNullOrBlank() && !ChlhlSiteConfig.isGenericDivisionName(defaultDivisionName)) {
            return ChlhlSiteConfig.normalizeDivisionName(defaultDivisionName)
        }

        // 6. Неканонический, но осмысленный заголовок рядом с таблицей (например, «Дивизион Мастер»)
        if (!nearestHeading.isNullOrBlank()) {
            return ChlhlSiteConfig.normalizeDivisionName(nearestHeading)
        }

        // 7. Активный пункт меню / selected <option> / <h1> / <title> / URL-слаг / первая вкладка
        val pageHint = findPageActiveDivisionHint(doc, baseUrl)
            ?: orderedTabLabels.firstOrNull().takeIf { totalStandingsTables == 1 }
        if (!pageHint.isNullOrBlank()) {
            return pageHint
        }

        return "Дивизион ${standingsTableIndex + 1}"
    }

    private fun extractTabLabelsById(doc: Document): Map<String, String> {
        val map = linkedMapOf<String, String>()
        doc.select("a[href^='#'], [data-target^='#'], [data-bs-target^='#'], [aria-controls], [data-tab]").forEach { el ->
            val label = el.text().trim()
            if (label.length !in 2..50) return@forEach
            val targetId = listOf(
                el.attr("href").removePrefix("#"),
                el.attr("data-target").removePrefix("#"),
                el.attr("data-bs-target").removePrefix("#"),
                el.attr("aria-controls"),
                el.attr("data-tab")
            ).firstOrNull { it.isNotBlank() && !it.contains('/') && !it.contains(' ') } ?: return@forEach
            map.putIfAbsent(targetId, label)
        }
        return map
    }

    private fun extractOrderedDivisionTabLabels(doc: Document): List<String> {
        val containers = doc.select("ul.nav-tabs, ul.tabs, .tabs, .nav-pills, [role='tablist'], .division-tabs, .divisions-nav, .tournament-tabs")
        for (container in containers) {
            val labels = container.select("li, a, button, [role='tab']")
                .mapNotNull { ChlhlSiteConfig.matchCanonicalDivisionName(it.text()) }
                .distinct()
            if (labels.size >= 2) return labels
        }
        return emptyList()
    }

    private fun findPageActiveDivisionHint(doc: Document, baseUrl: String): String? {
        val activeCandidates = doc.select(
            "option[selected], [aria-selected='true'], a.active, li.active > a, .nav-link.active, .tab.active, .tabs .active, .current"
        )
        activeCandidates.forEach { el ->
            ChlhlSiteConfig.matchCanonicalDivisionName(el.text())?.let { return it }
        }
        doc.select("h1, h2").forEach { heading ->
            ChlhlSiteConfig.matchCanonicalDivisionName(heading.text())?.let { return it }
        }
        ChlhlSiteConfig.matchCanonicalDivisionName(doc.title())?.let { return it }
        ChlhlSiteConfig.matchCanonicalDivisionName(baseUrl)?.let { return it }
        return null
    }

    private fun findNearestHeading(element: Element): String? {
        val genericHeadings = setOf(
            "турнирная таблица", "турнирные таблицы", "таблица", "результаты", "статистика", "члхл"
        )
        val ignoredTags = setOf("header", "nav", "footer", "aside", "script", "style")
        val headingTags = setOf("h1", "h2", "h3", "h4", "h5")
        val titleSelectors = "h1, h2, h3, h4, h5, .division-title, .section-title, .table-title, .card-header, .panel-heading, .block-title, .title, .heading"

        var current: Element? = element
        var upSteps = 0
        while (current != null && upSteps < 4) {
            var prev = current.previousElementSibling()
            var siblingSteps = 0
            while (prev != null && siblingSteps < 4) {
                if (prev.tagName().lowercase(Locale.ROOT) in ignoredTags) {
                    prev = prev.previousElementSibling()
                    siblingSteps++
                    continue
                }
                val candidateText = when {
                    prev.tagName() in headingTags -> prev.text().trim()
                    prev.hasClass("division-title") || prev.hasClass("section-title") ||
                        prev.hasClass("table-title") || prev.hasClass("card-header") ||
                        prev.hasClass("panel-heading") || prev.hasClass("block-title") -> prev.text().trim()
                    else -> prev.selectFirst(titleSelectors)?.text()?.trim().orEmpty()
                }
                if (candidateText.isNotBlank()) {
                    val canonical = ChlhlSiteConfig.matchCanonicalDivisionName(candidateText)
                    if (canonical != null) return canonical
                    if (candidateText.lowercase(Locale.ROOT) !in genericHeadings && candidateText.length <= 60) {
                        return candidateText
                    }
                }
                prev = prev.previousElementSibling()
                siblingSteps++
            }
            current = current.parent()
            upSteps++
        }
        return null
    }

    private fun resolveUrl(baseUrl: String, raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.startsWith("#") ||
            trimmed.startsWith("mailto:", ignoreCase = true) ||
            trimmed.startsWith("tel:", ignoreCase = true) ||
            trimmed.startsWith("javascript:", ignoreCase = true)
        ) {
            return null
        }
        val base = baseUrl.toHttpUrlOrNull() ?: return trimmed.takeIf { it.startsWith("http") }
        return base.resolve(trimmed)?.toString()
    }

    private fun buildUrlWithQueryParam(baseUrl: String, paramName: String, paramValue: String): String? {
        val parsed = baseUrl.toHttpUrlOrNull() ?: return null
        return parsed.newBuilder()
            .setQueryParameter(paramName, paramValue)
            .build()
            .toString()
    }

    private fun isSameHostOrUnchecked(url: String, baseHost: String?): Boolean {
        if (baseHost.isNullOrBlank()) return true
        val host = url.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT) ?: return false
        val cleanBase = baseHost.removePrefix("www.")
        val cleanHost = host.removePrefix("www.")
        return cleanHost == cleanBase || cleanHost.endsWith(".$cleanBase")
    }

    fun stableId(prefix: String, raw: String): String {
        val normalized = raw.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        return "${prefix}_${normalized.hashCode().toUInt().toString(16)}"
    }
}
