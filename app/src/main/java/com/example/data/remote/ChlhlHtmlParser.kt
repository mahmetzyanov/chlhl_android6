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

data class TournamentSubLinks(
    val tablesUrl: String? = null,
    val calendarUrl: String? = null,
    val statsUrl: String? = null,
    val teamsUrl: String? = null,
    val statsUrls: List<String> = listOfNotNull(statsUrl),
    val teamsUrls: List<String> = listOfNotNull(teamsUrl)
)

data class TeamSubLinks(
    val rosterUrls: List<String> = emptyList(),
    val statsUrls: List<String> = emptyList()
)

data class DiscoveredLinks(
    val tournamentsUrls: List<String> = emptyList(),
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
        val tournaments = linkedSetOf<String>()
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
            if (ChlhlSiteConfig.TOURNAMENTS_LINK_KEYWORDS.any { combined.contains(it) }) {
                tournaments.add(href)
                standings.add(href)
            }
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
            tournamentsUrls = tournaments.take(12),
            calendarUrls = calendar.take(12),
            standingsUrls = standings.take(30),
            teamsUrls = teams.take(12),
            playersUrls = players.take(12),
            divisionLinks = divisionLinks.take(40)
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
            "все дивизионы", "все турниры", "все", "показать все", "подробнее"
        )

        fun addCandidate(
            rawUrl: String,
            rawLabel: String,
            requireCanonical: Boolean = false,
            maxLength: Int = 60
        ): DivisionLink? {
            val resolved = resolveUrl(baseUrl, rawUrl) ?: return null
            if (!isSameHostOrUnchecked(resolved, baseHost)) return null
            val cleanedLabel = rawLabel.replace(Regex("""\s+"""), " ").trim()
            if (cleanedLabel.length !in 2..maxLength) return null
            val normalizedName = ChlhlSiteConfig.normalizeDivisionName(cleanedLabel)
            val lowerLabel = normalizedName.lowercase(Locale.ROOT)
            if (lowerLabel in nonDivisionNavTexts || ChlhlSiteConfig.isGenericDivisionName(normalizedName)) return null

            val canonical = ChlhlSiteConfig.matchCanonicalDivisionName(normalizedName)
                ?: ChlhlSiteConfig.matchCanonicalDivisionName(resolved)
            val resolvedName = canonical ?: if (!requireCanonical) normalizedName else return null
            val link = DivisionLink(url = resolved, name = resolvedName)
            byUrl.putIfAbsent(resolved, link)
            return link
        }

        // 0. JoinSport: карточки дивизионов/турниров в section.blk-tarchive
        val activeArchiveLinks = doc.select("section.blk-tarchive .tab-pane.active a.blk-tarchive__link[href*=/tournament/]")
        val archiveAnchors = if (activeArchiveLinks.isNotEmpty()) {
            activeArchiveLinks
        } else {
            doc.select(ChlhlSiteConfig.Selectors.TOURNAMENT_ARCHIVE_LINK)
        }
        val seenArchiveNames = mutableSetOf<String>()
        archiveAnchors.forEach { anchor ->
            val rawHref = anchor.attr("href").trim()
            val absHref = anchor.absUrl("href").trim().ifBlank { rawHref }
            val titleEl = anchor.selectFirst(
                ".blk-tarchive__title, .blk-tarchive__name, .blk-tarchive__header, .blk-tarchive__caption, h2, h3, h4, .title, strong"
            )
            val rawLabel = (titleEl?.text() ?: anchor.ownText().ifBlank { anchor.text() })
                .replace(Regex("""\s+"""), " ")
                .trim()
            val normalized = ChlhlSiteConfig.normalizeDivisionName(rawLabel)
            val key = normalized.lowercase(Locale.ROOT)
            if (key.isNotBlank() && key !in seenArchiveNames && !ChlhlSiteConfig.isGenericDivisionName(normalized)) {
                val added = addCandidate(absHref, rawLabel, requireCanonical = false, maxLength = 120)
                if (added != null) {
                    seenArchiveNames.add(added.name.lowercase(Locale.ROOT))
                }
            }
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
            val childTitle = anchor.selectFirst("h2, h3, h4, .title, strong, span")?.text()?.trim().orEmpty()
            val text = anchor.text().trim().let { full ->
                if (full.length <= 50 || childTitle.isBlank()) full else childTitle
            }
            val canonical = ChlhlSiteConfig.matchCanonicalDivisionName(text)
            if (canonical != null) {
                addCandidate(absHref, canonical, requireCanonical = false)
            } else {
                val lowerHref = absHref.lowercase(Locale.ROOT)
                val looksLikeDivisionUrl = lowerHref.contains("division") ||
                    lowerHref.contains("div=") ||
                    lowerHref.contains("div_id=") ||
                    lowerHref.contains("/tournament/") ||
                    lowerHref.contains("tournament") ||
                    lowerHref.contains("turnir") ||
                    lowerHref.contains("group=") ||
                    lowerHref.contains("league=")
                if (looksLikeDivisionUrl && text.length in 2..60 && !lowerHref.contains("/tournaments")) {
                    addCandidate(absHref, text, requireCanonical = false, maxLength = 60)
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

    private fun isTeamDetailHref(href: String): Boolean {
        val parsed = href.toHttpUrlOrNull() ?: return false
        val path = parsed.encodedPath.trimEnd('/').lowercase(Locale.ROOT)
        if (path == "/teams" || path == "/participants/teams" || path == "/clubs" || path == "/komandy") {
            return false
        }
        return path.contains("/team/") ||
            path.contains("/club/") ||
            path.contains("/komand/") ||
            path.contains("/teams/") ||
            parsed.queryParameter("team") != null ||
            parsed.queryParameter("team_id") != null ||
            parsed.queryParameter("club_id") != null
    }

    private fun isPlayerDetailHref(href: String): Boolean {
        val parsed = href.toHttpUrlOrNull() ?: return false
        val path = parsed.encodedPath.trimEnd('/').lowercase(Locale.ROOT)
        if (path == "/players" || path == "/participants/players" || path == "/igroki") {
            return false
        }
        return path.contains("/player/") ||
            path.contains("/players/") ||
            path.contains("/hockeyist") ||
            parsed.queryParameter("player") != null ||
            parsed.queryParameter("player_id") != null
    }

    fun discoverTeamPageUrls(html: String, baseUrl: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(html, baseUrl)
        val links = linkedMapOf<String, String>()
        val baseHost = baseUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)

        doc.select(ChlhlSiteConfig.Selectors.TEAM_CARD).forEach { card ->
            val anchor = if (card.tagName() == "a") card else card.selectFirst("a[href]") ?: return@forEach
            val href = anchor.absUrl("href").trim()
            if (href.isBlank() || !isSameHostOrUnchecked(href, baseHost)) return@forEach
            val name = card.selectFirst(".blk-tteams__name, .blk-tteams__title, .team-name, .title, h3, h4, span")
                ?.text()?.trim()
                ?.ifBlank { anchor.text().trim() }
                ?: anchor.text().trim()
            val imgAlt = card.selectFirst("img")?.attr("alt")?.trim().orEmpty()
            val resolvedName = name.ifBlank { imgAlt }
            if (resolvedName.length >= 2) {
                links.putIfAbsent(href, resolvedName)
            }
        }
        doc.select("a[href]").forEach { anchor ->
            val href = anchor.absUrl("href").trim()
            if (href.isBlank() || !isSameHostOrUnchecked(href, baseHost)) return@forEach
            if (!isTeamDetailHref(href)) return@forEach
            val rawName = anchor.text().trim().ifBlank {
                anchor.selectFirst("img")?.attr("alt")?.trim().orEmpty()
            }
            if (rawName.length >= 2) {
                links.putIfAbsent(href, rawName)
            }
        }
        return links.entries.map { it.key to it.value }.take(200)
    }

    fun discoverPaginationUrls(html: String, baseUrl: String, maxPages: Int = 8): List<String> {
        val doc = Jsoup.parse(html, baseUrl)
        val baseHost = baseUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)
        val normalizedSelf = baseUrl.substringBefore('#').trimEnd('/')
        val urls = linkedSetOf<String>()
        doc.select(".pagination a[href], ul.pager a[href], .blk-pagination a[href], a.page-link[href], a[href*='page=']").forEach { a ->
            val href = a.absUrl("href").substringBefore('#').trim()
            if (href.isNotBlank() &&
                isSameHostOrUnchecked(href, baseHost) &&
                href.trimEnd('/') != normalizedSelf
            ) {
                urls.add(href)
            }
        }
        return urls.take(maxPages)
    }

    fun discoverTeamSubLinks(html: String, teamUrl: String): TeamSubLinks {
        val doc = Jsoup.parse(html, teamUrl)
        val baseHost = teamUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)
        val teamParsed = teamUrl.toHttpUrlOrNull()
        val basePath = teamParsed?.encodedPath?.trimEnd('/').orEmpty().lowercase(Locale.ROOT)
        val selfNormalized = teamUrl.substringBefore('#').trimEnd('/')

        val rosterUrls = linkedSetOf<String>()
        val statsUrls = linkedSetOf<String>()

        doc.select("a[href]").forEach { anchor ->
            val absHref = anchor.absUrl("href").substringBefore('#').trim()
            if (absHref.isBlank() || absHref.trimEnd('/') == selfNormalized) return@forEach
            if (!isSameHostOrUnchecked(absHref, baseHost)) return@forEach

            val parsed = absHref.toHttpUrlOrNull() ?: return@forEach
            val path = parsed.encodedPath.trimEnd('/').lowercase(Locale.ROOT)
            val query = parsed.query?.lowercase(Locale.ROOT).orEmpty()
            val textLower = anchor.text().trim().lowercase(Locale.ROOT)
            val sameTeamScope = basePath.isBlank() ||
                path.startsWith(basePath) ||
                (teamParsed?.queryParameter("team_id") != null && parsed.queryParameter("team_id") == teamParsed.queryParameter("team_id"))
            if (!sameTeamScope) return@forEach

            val fullHint = "$path?$query $textLower"
            when {
                fullHint.contains("stat") || fullHint.contains("статист") || fullHint.contains("бомбард") ->
                    statsUrls.add(absHref)
                fullHint.contains("roster") || fullHint.contains("sostav") || fullHint.contains("squad") ||
                    fullHint.contains("player") || fullHint.contains("состав") || fullHint.contains("игрок") ||
                    fullHint.contains("заявк") ->
                    rosterUrls.add(absHref)
            }
        }

        return TeamSubLinks(
            rosterUrls = rosterUrls.take(4),
            statsUrls = statsUrls.take(4)
        )
    }

    fun parseTeamsFromCards(
        html: String,
        baseUrl: String,
        defaultDivisionName: String = "ЧЛХЛ"
    ): List<Team> {
        val doc = Jsoup.parse(html, baseUrl)
        val headerTitle = resolveTournamentTitle(doc)
        val resolvedDiv = when {
            !ChlhlSiteConfig.isGenericDivisionName(defaultDivisionName) -> ChlhlSiteConfig.normalizeDivisionName(defaultDivisionName)
            headerTitle != null -> headerTitle
            else -> "ЧЛХЛ"
        }
        val divisionId = stableId("div", resolvedDiv)
        val teams = linkedMapOf<String, Team>()

        fun addTeam(
            rawName: String,
            logoUrl: String?,
            sourceUrl: String,
            divName: String = resolvedDiv
        ) {
            val cleanedName = ChlhlSiteConfig.cleanTeamName(rawName)
            if (cleanedName.length < 2) return
            val divId = if (divName == resolvedDiv) divisionId else stableId("div", divName)
            val id = stableId("team", cleanedName)
            val existing = teams[id]
            if (existing == null) {
                teams[id] = Team(
                    id = id,
                    name = cleanedName,
                    logoUrl = logoUrl,
                    divisionId = divId,
                    divisionName = divName,
                    sourceUrl = sourceUrl
                )
            } else {
                teams[id] = existing.copy(
                    logoUrl = existing.logoUrl ?: logoUrl,
                    sourceUrl = existing.sourceUrl.ifBlank { sourceUrl },
                    divisionId = if (ChlhlSiteConfig.isGenericDivisionName(existing.divisionName) && !ChlhlSiteConfig.isGenericDivisionName(divName)) divId else existing.divisionId,
                    divisionName = if (ChlhlSiteConfig.isGenericDivisionName(existing.divisionName) && !ChlhlSiteConfig.isGenericDivisionName(divName)) divName else existing.divisionName
                )
            }
        }

        doc.select(ChlhlSiteConfig.Selectors.TEAM_CARD).forEach { card ->
            val anchor = if (card.tagName() == "a") card else card.selectFirst("a[href]")
            val name = card.selectFirst(".blk-tteams__name, .blk-tteams__title, .team-name, .title, h3, h4, span")
                ?.text()?.trim()
                ?.ifBlank { anchor?.text()?.trim().orEmpty() }
                ?: anchor?.text()?.trim()
                ?: card.selectFirst("img")?.attr("alt")?.trim()
                ?: card.text().trim()
            val logoUrl = card.selectFirst("img")?.absUrl("src")?.ifBlank { null }
            val sourceUrl = anchor?.absUrl("href")?.trim().orEmpty()
            val cardDivisionRaw = card.selectFirst(ChlhlSiteConfig.Selectors.MATCH_DIVISION)?.text()?.trim().orEmpty()
            val divName = if (cardDivisionRaw.isNotBlank() && !ChlhlSiteConfig.isGenericDivisionName(cardDivisionRaw)) {
                ChlhlSiteConfig.normalizeDivisionName(cardDivisionRaw)
            } else {
                resolvedDiv
            }
            addTeam(name, logoUrl, sourceUrl, divName)
        }

        // Также извлекаем ссылки на команды из турнирных таблиц (и календаря, если иных списков на странице нет)
        doc.select("table a[href]").forEach { anchor ->
            val href = anchor.absUrl("href").trim()
            if (!isTeamDetailHref(href)) return@forEach
            val name = anchor.text().trim().ifBlank {
                anchor.selectFirst("img")?.attr("alt")?.trim().orEmpty()
            }
            val logoUrl = anchor.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                ?: anchor.parent()?.selectFirst("img")?.absUrl("src")?.ifBlank { null }
            addTeam(name, logoUrl, href, resolvedDiv)
        }
        if (teams.isEmpty()) {
            doc.select(".blk-tcalendar a[href], .match-card a[href]").forEach { anchor ->
                val href = anchor.absUrl("href").trim()
                if (!isTeamDetailHref(href)) return@forEach
                val name = anchor.text().trim().ifBlank {
                    anchor.selectFirst("img")?.attr("alt")?.trim().orEmpty()
                }
                val logoUrl = anchor.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                    ?: anchor.parent()?.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                addTeam(name, logoUrl, href, resolvedDiv)
            }
        }

        return teams.values.toList()
    }

    fun resolveTeamTitle(html: String): String? {
        val doc = Jsoup.parse(html)
        return resolveTeamTitle(doc)
    }

    private fun resolveTeamTitle(doc: Document): String? {
        val explicit = doc.selectFirst(".blk-teamheader__title, .team-header__title, .team-header h1, .blk-teamheader h1")
            ?.text()?.trim()?.ifBlank { null }
        if (explicit != null) return explicit
        val h1 = doc.selectFirst("main h1, .content h1, h1")?.text()?.trim()?.ifBlank { null } ?: return null
        val lower = h1.lowercase(Locale.ROOT)
        val blocked = listOf("чемпионат", "дивизион", "турнир", "календар", "статистик", "игроки", "команды", "таблица")
        return h1.takeUnless { blocked.any { kw -> lower.contains(kw) } }
    }

    fun parseTeamHeader(
        html: String,
        baseUrl: String,
        defaultDivisionName: String = "ЧЛХЛ"
    ): Team? {
        val doc = Jsoup.parse(html, baseUrl)
        val rawName = resolveTeamTitle(doc) ?: return null
        val cleanName = ChlhlSiteConfig.cleanTeamName(rawName)
        if (cleanName.length < 2) return null

        val logoUrl = doc.selectFirst(".blk-teamheader__logo img, .team-logo img, .club-logo img, .avatar img")
            ?.absUrl("src")?.ifBlank { null }
        val divRaw = doc.selectFirst(".blk-teamheader__meta, .team-division, .division, [data-division]")
            ?.text()?.trim().orEmpty()
        val divName = if (divRaw.isNotBlank() && !ChlhlSiteConfig.isGenericDivisionName(divRaw)) {
            ChlhlSiteConfig.normalizeDivisionName(divRaw)
        } else {
            ChlhlSiteConfig.normalizeDivisionName(defaultDivisionName)
        }

        val id = stableId("team", cleanName)
        val divId = stableId("div", divName)
        return Team(
            id = id,
            name = cleanName,
            logoUrl = logoUrl,
            divisionId = divId,
            divisionName = divName,
            sourceUrl = baseUrl
        )
    }

    fun resolveTournamentTitle(html: String): String? {
        val doc = Jsoup.parse(html)
        return resolveTournamentTitle(doc)
    }

    private fun resolveTournamentTitle(doc: Document): String? {
        val raw = doc.selectFirst(ChlhlSiteConfig.Selectors.TOURNAMENT_HEADER_TITLE)
            ?.text()
            ?.trim()
            ?.ifBlank { null }
            ?: return null
        val normalized = ChlhlSiteConfig.normalizeDivisionName(raw)
        return normalized.takeUnless { ChlhlSiteConfig.isGenericDivisionName(it) }
    }

    fun discoverTournamentSubLinks(html: String, tournamentUrl: String): TournamentSubLinks {
        val doc = Jsoup.parse(html, tournamentUrl)
        val baseHost = tournamentUrl.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT)
        val baseParsed = tournamentUrl.toHttpUrlOrNull()
        val basePath = baseParsed?.encodedPath?.trimEnd('/').orEmpty().lowercase(Locale.ROOT)
        val selfNormalized = tournamentUrl.substringBefore('#').trimEnd('/')
        val tournamentIdToken = Regex("""/tournament/([^/?#]+)""", RegexOption.IGNORE_CASE)
            .find(basePath)?.groupValues?.getOrNull(1)

        var tablesUrl: String? = null
        var calendarUrl: String? = null
        val statsUrls = linkedSetOf<String>()
        val teamsUrls = linkedSetOf<String>()

        fun considerCandidate(absHrefRaw: String, labelText: String) {
            val absHref = absHrefRaw.substringBefore('#').trim()
            if (absHref.isBlank() || absHref.trimEnd('/') == selfNormalized) return
            if (!isSameHostOrUnchecked(absHref, baseHost)) return
            val parsed = absHref.toHttpUrlOrNull() ?: return
            val path = parsed.encodedPath.trimEnd('/').lowercase(Locale.ROOT)
            val query = parsed.query?.lowercase(Locale.ROOT).orEmpty()

            val sameBasePath = basePath.isBlank() || path.startsWith(basePath)
            val sameTournamentId = !tournamentIdToken.isNullOrBlank() &&
                (path.contains("/$tournamentIdToken") || query.contains(tournamentIdToken))
            if (!sameBasePath && !sameTournamentId) return

            // Пропускаем прямые ссылки на отдельные команды или игроков — они не вкладки турнира
            if (isTeamDetailHref(absHref) || isPlayerDetailHref(absHref)) return

            val textLower = labelText.trim().lowercase(Locale.ROOT)
            val hint = "$path?$query"
            when {
                tablesUrl == null && (hint.contains("table") || hint.contains("standing") || textLower.contains("таблиц")) ->
                    tablesUrl = absHref
                calendarUrl == null && (hint.contains("calendar") || hint.contains("schedule") || hint.contains("match") || textLower.contains("календар") || textLower.contains("матч") || textLower.contains("расписан")) ->
                    calendarUrl = absHref
                hint.contains("stat") || hint.contains("player") || hint.contains("leader") ||
                    hint.contains("bomber") || hint.contains("scorer") ||
                    textLower.contains("статист") || textLower.contains("игрок") ||
                    textLower.contains("бомбардир") || textLower.contains("снайпер") || textLower.contains("лидер") ->
                    statsUrls.add(absHref)
                hint.contains("team") || hint.contains("club") || hint.contains("komand") ||
                    textLower.contains("команд") || textLower.contains("участник") || textLower.contains("состав") ->
                    teamsUrls.add(absHref)
            }
        }

        doc.select("a[href]").forEach { anchor ->
            considerCandidate(anchor.absUrl("href"), anchor.text())
        }
        doc.select("[data-url], [data-href], [data-ajax]").forEach { el ->
            val raw = el.attr("data-url").ifBlank { el.attr("data-href").ifBlank { el.attr("data-ajax") } }
            val resolved = resolveUrl(tournamentUrl, raw) ?: return@forEach
            considerCandidate(resolved, el.text())
        }

        return TournamentSubLinks(
            tablesUrl = tablesUrl,
            calendarUrl = calendarUrl,
            statsUrl = statsUrls.firstOrNull(),
            teamsUrl = teamsUrls.firstOrNull(),
            statsUrls = statsUrls.take(5),
            teamsUrls = teamsUrls.take(4)
        )
    }

    fun parseMatches(html: String, baseUrl: String, defaultDivision: String = "ЧЛХЛ"): List<HockeyMatch> {
        val doc = Jsoup.parse(html, baseUrl)
        val headerTitle = resolveTournamentTitle(doc)
        val effectiveDefaultDivision = when {
            !ChlhlSiteConfig.isGenericDivisionName(defaultDivision) -> ChlhlSiteConfig.normalizeDivisionName(defaultDivision)
            headerTitle != null -> headerTitle
            else -> defaultDivision
        }
        val parsed = mutableListOf<HockeyMatch>()

        val cards = doc.select(ChlhlSiteConfig.Selectors.MATCH_CARD)
        for (card in cards) {
            parseMatchElement(card, effectiveDefaultDivision)?.let { parsed.add(it) }
        }

        // JoinSport: section.blk-tcalendar .blk-tcalendar__unit
        val calendarSections = doc.select("section.blk-tcalendar")
        if (calendarSections.isNotEmpty()) {
            calendarSections.forEach { section ->
                var currentDateHeader = section.selectFirst(".blk-tcalendar__date, .blk-tcalendar__day, .blk-tcalendar__header")
                    ?.text()?.trim().orEmpty()
                section.select(".blk-tcalendar__unit, .blk-tcalendar__date, .blk-tcalendar__day, .blk-tcalendar__header, .blk-tcalendar__group-title")
                    .forEach { node ->
                        if (node.hasClass("blk-tcalendar__unit")) {
                            val unitDateFallback = currentDateHeader.ifBlank {
                                findPrecedingCalendarDateText(node)
                            }
                            parseJoinSportCalendarUnit(node, unitDateFallback, effectiveDefaultDivision)?.let { parsed.add(it) }
                        } else {
                            val text = node.text().trim()
                            if (text.isNotBlank() && (dateRegex.containsMatchIn(text) || russianMonthDateRegex.containsMatchIn(text))) {
                                currentDateHeader = text
                            }
                        }
                    }
            }
        } else {
            doc.select(ChlhlSiteConfig.Selectors.JOINSPORT_CALENDAR_UNIT).forEach { unit ->
                parseJoinSportCalendarUnit(unit, findPrecedingCalendarDateText(unit), effectiveDefaultDivision)?.let { parsed.add(it) }
            }
        }

        if (parsed.isEmpty()) {
            doc.select("table").forEach { table ->
                val headers = table.select("thead th, tr:first-child th").map { it.text().lowercase(Locale.ROOT) }
                val looksLikeSchedule = headers.any { it.contains("дата") || it.contains("матч") || it.contains("арена") || it.contains("каток") }
                if (looksLikeSchedule) {
                    val rows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
                    rows.forEach { row ->
                        parseMatchTableRow(row, headers, effectiveDefaultDivision)?.let { parsed.add(it) }
                    }
                }
            }
        }

        return parsed.distinctBy { it.id }
    }

    private fun findPrecedingCalendarDateText(unit: Element): String {
        var prev = unit.previousElementSibling()
        var steps = 0
        while (prev != null && steps < 4) {
            val txt = prev.text().trim()
            if (txt.isNotBlank() && (dateRegex.containsMatchIn(txt) || russianMonthDateRegex.containsMatchIn(txt))) {
                return txt
            }
            prev = prev.previousElementSibling()
            steps++
        }
        return unit.parent()?.selectFirst(".blk-tcalendar__date, .blk-tcalendar__day, .date, h3, h4")?.text()?.trim().orEmpty()
    }

    private fun parseJoinSportCalendarUnit(
        unit: Element,
        fallbackDateText: String,
        defaultDivision: String
    ): HockeyMatch? {
        val explicitHomeEl = unit.selectFirst(ChlhlSiteConfig.Selectors.MATCH_HOME_TEAM)
        val explicitAwayEl = unit.selectFirst(ChlhlSiteConfig.Selectors.MATCH_AWAY_TEAM)

        val (homeEl, awayEl, homeName, awayName) = if (explicitHomeEl != null && explicitAwayEl != null) {
            listOf(explicitHomeEl, explicitAwayEl).let { (h, a) ->
                QuadTeamMatch(h, a, h.text().trim(), a.text().trim())
            }
        } else {
            val teamEls = unit.select(".blk-tcalendar__team, .blk-tcalendar__team-name, .team-name")
                .ifEmpty { unit.select("a[href*='/team/'], a[href*='/club/']") }
                .ifEmpty { unit.select(".team") }
                .filter { it.text().trim().isNotBlank() }
                .distinctBy { it.text().trim().lowercase(Locale.ROOT) }
            if (teamEls.size < 2) return null
            val h = teamEls[0]
            val a = teamEls[1]
            QuadTeamMatch(h, a, h.text().trim(), a.text().trim())
        }
        if (homeName.isBlank() || awayName.isBlank()) return null

        val rawDivision = unit.selectFirst(ChlhlSiteConfig.Selectors.MATCH_DIVISION)?.text()?.trim()?.ifBlank { null }
            ?: unit.selectFirst(".blk-tcalendar__tournament, .blk-tcalendar__division, .tournament-name")?.text()?.trim()?.ifBlank { null }
            ?: defaultDivision
        val divisionName = ChlhlSiteConfig.normalizeDivisionName(rawDivision)

        val unitDateText = unit.selectFirst(".blk-tcalendar__date, ${ChlhlSiteConfig.Selectors.MATCH_DATE}")?.text()?.trim().orEmpty()
        val unitTimeText = unit.selectFirst(".blk-tcalendar__time, ${ChlhlSiteConfig.Selectors.MATCH_TIME}")?.text()?.trim().orEmpty()
        val combinedDateTime = "$unitDateText $fallbackDateText $unitTimeText ${unit.text()}"
        val (epochMillis, dateLabel, timeLabel) = extractDateTime(combinedDateTime)

        val arenaName = unit.selectFirst(".blk-tcalendar__stadium, .blk-tcalendar__arena, .blk-tcalendar__place, .stadium, ${ChlhlSiteConfig.Selectors.MATCH_ARENA}")
            ?.text()?.trim()?.ifBlank { "Арена уточняется" } ?: "Арена уточняется"
        val arenaAddress = unit.selectFirst(ChlhlSiteConfig.Selectors.MATCH_ADDRESS)?.text()?.trim().orEmpty()

        val scoreEl = unit.selectFirst(".blk-tcalendar__score, .blk-tcalendar__result, ${ChlhlSiteConfig.Selectors.MATCH_SCORE}")
        val (homeScore, awayScore) = extractJoinSportScore(scoreEl)

        val statusRaw = unit.selectFirst(".blk-tcalendar__status, ${ChlhlSiteConfig.Selectors.MATCH_STATUS}")?.text()?.trim().orEmpty()
        val status = resolveMatchStatus(statusRaw, homeScore, awayScore, epochMillis)

        val imgs = unit.select("img")
        val homeLogo = homeEl.selectFirst("img")?.absUrl("src")?.ifBlank { null }
            ?: imgs.getOrNull(0)?.absUrl("src")?.ifBlank { null }
        val awayLogo = awayEl.selectFirst("img")?.absUrl("src")?.ifBlank { null }
            ?: imgs.getOrNull(1)?.absUrl("src")?.ifBlank { null }

        val sourceUrl = unit.selectFirst("a[href*='/match/'], a[href*='/game/'], a.blk-tcalendar__link[href]")?.absUrl("href")
            ?.ifBlank { null }
            ?: (if (unit.tagName() == "a") unit.absUrl("href") else unit.selectFirst("a[href]")?.absUrl("href"))
            ?: ""

        val explicitId = unit.attr("data-match-id").ifBlank {
            stableId("match", "$divisionName|$dateLabel|$timeLabel|$homeName|$awayName")
        }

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
            periodScores = parsePeriodScores(unit),
            events = parseProtocolEvents(unit),
            sourceUrl = sourceUrl
        )
    }

    private fun extractJoinSportScore(scoreEl: Element?): Pair<Int?, Int?> {
        if (scoreEl == null) return null to null
        val text = scoreEl.text().trim()
        val directMatch = scoreRegex.find(text)
        if (directMatch != null) {
            return directMatch.groupValues[1].toIntOrNull() to directMatch.groupValues[2].toIntOrNull()
        }
        val childNumbers = scoreEl.select("span, div, b, strong")
            .mapNotNull { it.ownText().trim().toIntOrNull() }
        if (childNumbers.size >= 2) {
            return childNumbers[0] to childNumbers[1]
        }
        return null to null
    }

    private data class QuadTeamMatch(
        val homeEl: Element,
        val awayEl: Element,
        val homeName: String,
        val awayName: String
    )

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

    private data class PlayerColumnMapping(
        val nameIdx: Int = -1,
        val numIdx: Int = -1,
        val teamIdx: Int = -1,
        val posIdx: Int = -1,
        val gamesIdx: Int = -1,
        val goalsIdx: Int = -1,
        val assistsIdx: Int = -1,
        val pointsIdx: Int = -1,
        val pimIdx: Int = -1,
        val plusMinusIdx: Int = -1,
        val heightIdx: Int = -1,
        val weightIdx: Int = -1,
        val handIdx: Int = -1
    )

    private fun resolvePlayerColumnMapping(headers: List<String>): PlayerColumnMapping {
        val clean = headers.map {
            it.replace('\u00A0', ' ').trim().lowercase(Locale.ROOT).replace('ё', 'е')
        }
        val nameIdx = clean.indexOfFirst {
            it.contains("игрок") || it.contains("фио") || it.contains("хоккеист") ||
                it.contains("спортсмен") || it.contains("участник") || it == "имя" ||
                it == "фамилия" || it.contains("player")
        }
        val numIdx = clean.indexOfFirst {
            it == "№" || it == "#" || it == "no" || it.contains("номер") || it == "ном"
        }
        val teamIdx = clean.indexOfFirst {
            it.contains("команд") || it.contains("клуб") || it.contains("team")
        }
        val posIdx = clean.indexOfFirst {
            it.contains("амплуа") || it.contains("поз") || it == "амп" || it.contains("pos")
        }
        val gamesIdx = clean.withIndex().firstOrNull { (idx, it) ->
            idx != nameIdx && !it.contains("игрок") && (
                it == "и" || it == "gp" || (it == "м" && idx > nameIdx && nameIdx >= 0) ||
                    it == "игр" || it == "игры" || it.contains("сыгр") || it.contains("матч") || it.contains("games")
                )
        }?.index ?: -1
        val hasExplicitGoals = clean.any {
            it == "г" || it.contains("гол") || it.contains("goal") || (it.contains("шайб") && !it.contains("пропущ"))
        }
        val hasExplicitPim = clean.any {
            it.contains("штр") || it.contains("штраф") || it.contains("шмин") ||
                it == "pim" || it == "шм" || it.contains("ш/м") || it == "мин" || it.contains("penalty")
        }
        val goalsIdx = clean.withIndex().firstOrNull { (idx, it) ->
            idx != nameIdx && (
                it == "г" || it.contains("гол") || it.contains("goal") ||
                    (it.contains("шайб") && !it.contains("пропущ")) ||
                    (it == "ш" && !hasExplicitGoals && hasExplicitPim)
                )
        }?.index ?: -1
        val assistsIdx = clean.withIndex().firstOrNull { (idx, it) ->
            idx != nameIdx && (
                it == "п" || it.contains("перед") || it.contains("пас") || it.contains("асс") || it.contains("assist")
                )
        }?.index ?: -1
        val pointsIdx = clean.withIndex().firstOrNull { (idx, it) ->
            idx != nameIdx && (
                it == "о" || it == "pts" || it.contains("очк") || it.contains("г+п") ||
                    it.contains("балл") || it.contains("points")
                )
        }?.index ?: -1
        val pimIdx = clean.withIndex().firstOrNull { (idx, it) ->
            idx != nameIdx && (
                it.contains("штр") || it.contains("штраф") || it.contains("шмин") ||
                    it == "pim" || it == "шм" || it.contains("ш/м") || it == "мин" ||
                    it.contains("penalty") || (it == "ш" && !hasExplicitPim && goalsIdx != -1 && idx != goalsIdx)
                )
        }?.index ?: -1
        val plusMinusIdx = clean.indexOfFirst {
            it.contains("+/-") || it.contains("полез") || it == "±"
        }
        val heightIdx = clean.indexOfFirst { it.contains("рост") }
        val weightIdx = clean.indexOfFirst { it.contains("вес") }
        val handIdx = clean.indexOfFirst { it.contains("хват") }

        return PlayerColumnMapping(
            nameIdx = nameIdx,
            numIdx = numIdx,
            teamIdx = teamIdx,
            posIdx = posIdx,
            gamesIdx = gamesIdx,
            goalsIdx = goalsIdx,
            assistsIdx = assistsIdx,
            pointsIdx = pointsIdx,
            pimIdx = pimIdx,
            plusMinusIdx = plusMinusIdx,
            heightIdx = heightIdx,
            weightIdx = weightIdx,
            handIdx = handIdx
        )
    }

    private fun parseStatInt(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace('\u00A0', ' ').trim()
        if (cleaned == "-" || cleaned == "—" || cleaned == "–") return 0
        return cleaned.toIntOrNull()
            ?: Regex("""^(-?\d+)""").find(cleaned)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun parseGoalsAssistsPair(raw: String?): Pair<Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("""(\d+)\s*\+\s*(\d+)""").find(raw) ?: return null
        val g = match.groupValues[1].toIntOrNull() ?: return null
        val a = match.groupValues[2].toIntOrNull() ?: return null
        return g to a
    }

    private fun cleanPlayerNameAndNumber(rawName: String, explicitNumber: Int?): Pair<String, Int?> {
        var name = rawName.replace('\u00A0', ' ').replace(Regex("""\s+"""), " ").trim()
        var num = explicitNumber
        val leadingNumMatch = Regex("""^(?:#|№)?\s*(\d{1,2})\s*[.)]?\s+([А-ЯЁA-Z].*)$""").find(name)
        if (leadingNumMatch != null) {
            if (num == null) {
                num = leadingNumMatch.groupValues[1].toIntOrNull()
            }
            name = leadingNumMatch.groupValues[2].trim()
        }
        // Отсекаем лишний суффикс позиции/номера в скобках, если это просто дубль
        return name to num
    }

    private fun extractTeamNameFromCellOrAnchor(cell: Element?, fallback: String): String {
        if (cell == null) return fallback
        val directText = cell.text().replace('\u00A0', ' ').trim()
        if (directText.isNotBlank()) return directText
        val imgAlt = cell.selectFirst("img")?.attr("alt")?.trim()?.ifBlank { null }
            ?: cell.selectFirst("img")?.attr("title")?.trim()?.ifBlank { null }
            ?: cell.attr("title").trim().ifBlank { null }
        return imgAlt ?: fallback
    }

    private fun inferPositionFromContext(element: Element): PlayerPosition {
        var cur: Element? = element
        var steps = 0
        while (cur != null && steps < 4) {
            var prev = cur.previousElementSibling()
            var sibSteps = 0
            while (prev != null && sibSteps < 4) {
                if (prev.tagName().lowercase(Locale.ROOT) in setOf("h1", "h2", "h3", "h4", "h5", "div", "p")) {
                    val pos = parsePosition(prev.text())
                    if (pos != PlayerPosition.UNKNOWN) return pos
                }
                prev = prev.previousElementSibling()
                sibSteps++
            }
            cur = cur.parent()
            steps++
        }
        return PlayerPosition.UNKNOWN
    }

    fun parsePlayersList(
        html: String,
        baseUrl: String,
        defaultTeamName: String = "",
        defaultDivisionName: String = "ЧЛХЛ"
    ): List<Player> {
        val doc = Jsoup.parse(html, baseUrl)
        val headerTitle = resolveTournamentTitle(doc)
        val effectiveDivision = when {
            !ChlhlSiteConfig.isGenericDivisionName(defaultDivisionName) -> ChlhlSiteConfig.normalizeDivisionName(defaultDivisionName)
            headerTitle != null -> headerTitle
            else -> defaultDivisionName
        }
        val effectiveTeam = defaultTeamName.ifBlank {
            if (isTeamDetailHref(baseUrl)) resolveTeamTitle(doc).orEmpty() else ""
        }
        val players = mutableListOf<Player>()

        // 1. Стандартные HTML-таблицы статистики и составов игроков
        doc.select("table").forEach { table ->
            val thHeaders = table.select("thead tr:first-child th, thead th, tr:first-child th")
                .map { it.text().trim() }
            val usedFirstRowTd = thHeaders.isEmpty()
            val rawHeaders = if (usedFirstRowTd) {
                table.select("thead tr:first-child td, tr:first-child td").map { it.text().trim() }
            } else {
                thHeaders
            }
            var mapping = resolvePlayerColumnMapping(rawHeaders)
            val rows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
            val actualRows = if (usedFirstRowTd && rows.isNotEmpty() && rows.first() == table.selectFirst("tr")) {
                rows.drop(1)
            } else {
                rows
            }
            if (mapping.nameIdx == -1) {
                // Фоллбэк: если заголовка нет или он нестандартный, ищем колонку со ссылкой /player/
                val probeRow = actualRows.firstOrNull { it.selectFirst("a[href]") != null }
                val probeCells = probeRow?.select("td").orEmpty()
                val inferredNameIdx = probeCells.indexOfFirst { cell ->
                    val a = cell.selectFirst("a[href]")
                    a != null && isPlayerDetailHref(a.absUrl("href"))
                }
                if (inferredNameIdx == -1) return@forEach
                mapping = mapping.copy(nameIdx = inferredNameIdx)
            }

            actualRows.forEach { row ->
                val cells = row.select("td")
                if (mapping.nameIdx !in cells.indices) return@forEach
                val nameCell = cells[mapping.nameIdx]
                val playerAnchor = nameCell.selectFirst("a[href]")
                val rawName = playerAnchor?.text()?.trim()?.ifBlank { nameCell.text().trim() }
                    ?: nameCell.text().trim()
                if (rawName.isBlank()) return@forEach

                val explicitNum = cells.getOrNull(mapping.numIdx)?.text()
                    ?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                val (fullName, jersey) = cleanPlayerNameAndNumber(rawName, explicitNum)
                if (fullName.length < 2) return@forEach

                val teamCell = cells.getOrNull(mapping.teamIdx)
                    ?: row.selectFirst("a[href*='/team/'], a[href*='/club/']")?.parent()
                val teamName = extractTeamNameFromCellOrAnchor(teamCell, effectiveTeam)

                var goals = parseStatInt(cells.getOrNull(mapping.goalsIdx)?.text()) ?: 0
                var assists = parseStatInt(cells.getOrNull(mapping.assistsIdx)?.text()) ?: 0
                val rawPointsCell = cells.getOrNull(mapping.pointsIdx)?.text()
                val pointsPair = if (goals == 0 && assists == 0) parseGoalsAssistsPair(rawPointsCell) else null
                if (pointsPair != null) {
                    goals = pointsPair.first
                    assists = pointsPair.second
                }
                val points = parseStatInt(rawPointsCell) ?: (goals + assists)
                val games = parseStatInt(cells.getOrNull(mapping.gamesIdx)?.text()) ?: 0
                val pim = parseStatInt(cells.getOrNull(mapping.pimIdx)?.text()) ?: 0

                val sourceUrl = playerAnchor?.absUrl("href").orEmpty()
                val photoUrl = row.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                val pos = parsePosition(cells.getOrNull(mapping.posIdx)?.text())
                    .takeIf { it != PlayerPosition.UNKNOWN }
                    ?: inferPositionFromContext(table)

                players.add(
                    Player(
                        id = stableId("player", "$fullName|$teamName"),
                        fullName = fullName,
                        photoUrl = photoUrl,
                        jerseyNumber = jersey,
                        position = pos,
                        stickHand = parseStickHand(cells.getOrNull(mapping.handIdx)?.text()),
                        heightCm = cells.getOrNull(mapping.heightIdx)?.text()?.let { extractNumber(it) },
                        weightKg = cells.getOrNull(mapping.weightIdx)?.text()?.let { extractNumber(it) },
                        currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
                        currentTeamName = teamName.ifBlank { "Команда не указана" },
                        divisionId = stableId("div", effectiveDivision),
                        divisionName = effectiveDivision,
                        gamesPlayed = games,
                        goals = goals,
                        assists = assists,
                        points = maxOf(points, goals + assists),
                        penaltyMinutes = pim,
                        plusMinus = cells.getOrNull(mapping.plusMinusIdx)?.text()?.trim()?.replace("+", "")?.toIntOrNull(),
                        sourceUrl = sourceUrl
                    )
                )
            }
        }

        // 2. JoinSport: div-таблицы статистики и составов (.custom-table-stats, .custom-table)
        doc.select(ChlhlSiteConfig.Selectors.JOINSPORT_STATS_TABLE).forEach { table ->
            // Избегаем повторного обхода вложенных .custom-table
            if (table.parents().any { it.hasClass("custom-table-stats") || it.hasClass("custom-table") }) {
                return@forEach
            }
            val allLines = table.select(".custom-table__line, .custom-table__row")
            val headDirectContainer = table.selectFirst(".custom-table__head")
            val headerLine = table.selectFirst(
                ".custom-table__head .custom-table__line, .custom-table__head .custom-table__row, .custom-table__line--head, .custom-table__row--head"
            ) ?: headDirectContainer?.takeIf {
                extractLineCellElements(it).isNotEmpty()
            } ?: allLines.firstOrNull { line ->
                val lineText = line.text().lowercase(Locale.ROOT)
                lineText.contains("игрок") || lineText.contains("фио") ||
                    lineText.contains("хоккеист") || lineText.contains("спортсмен") ||
                    lineText.contains("участник")
            }

            val headers = headerLine?.let { extractLineCellTexts(it) }.orEmpty()
            var mapping = resolvePlayerColumnMapping(headers)

            // Если заголовка нет, но строки содержат игроков или статистику — используем data-атрибуты / классы ячеек
            val bodyLines = allLines.filterNot { line ->
                line == headerLine ||
                    line.hasClass("custom-table__line--head") ||
                    line.hasClass("custom-table__row--head") ||
                    line.parents().any { it.hasClass("custom-table__head") }
            }

            bodyLines.forEach { line ->
                val cellEls = extractLineCellElements(line)
                val playerAnchor = line.selectFirst("a[href*='/player/'], a[href*='/players/'], .custom-table__player a, .player-name a")
                    ?: line.selectFirst("a[href]")?.takeIf { isPlayerDetailHref(it.absUrl("href")) }

                val rawName = when {
                    mapping.nameIdx in cellEls.indices -> {
                        cellEls[mapping.nameIdx].selectFirst("a[href]")?.text()?.trim()?.ifBlank { null }
                            ?: cellEls[mapping.nameIdx].selectFirst(".name, .player-name, span")?.text()?.trim()?.ifBlank { null }
                            ?: cellEls[mapping.nameIdx].text().trim()
                    }
                    playerAnchor != null -> playerAnchor.text().trim()
                    else -> {
                        cellEls.firstOrNull { cell ->
                            val cls = cell.className().lowercase(Locale.ROOT)
                            cls.contains("player") || cls.contains("name") || cls.contains("fio")
                        }?.text()?.trim().orEmpty()
                    }
                }
                if (rawName.isBlank()) return@forEach

                // Определяем ячейки по BEM-классам / data-атрибутам, если в шапке индекс не найден
                fun findCellByHints(explicitIdx: Int, vararg keywords: String): Element? {
                    if (explicitIdx in cellEls.indices) return cellEls[explicitIdx]
                    return cellEls.firstOrNull { cell ->
                        val meta = "${cell.className()} ${cell.attr("data-title")} ${cell.attr("data-label")} ${cell.attr("title")}"
                            .lowercase(Locale.ROOT)
                        keywords.any { meta.contains(it) }
                    }
                }

                val numCell = findCellByHints(mapping.numIdx, "--num", "--number", "номер")
                val explicitNum = numCell?.text()?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                    ?: line.selectFirst(".custom-table__num, .jersey-number, .number")?.text()
                        ?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                val (fullName, jersey) = cleanPlayerNameAndNumber(rawName, explicitNum)
                if (fullName.length < 2) return@forEach

                val teamAnchor = line.selectFirst("a[href*='/team/'], a[href*='/club/'], .team-name")
                val teamCell = findCellByHints(mapping.teamIdx, "--team", "--club", "команд", "клуб")
                    ?: teamAnchor?.parent()
                val teamName = extractTeamNameFromCellOrAnchor(teamCell, effectiveTeam)

                var games = parseStatInt(findCellByHints(mapping.gamesIdx, "--games", "--matches", "--gp", "игр", "матч")?.text())
                var goals = parseStatInt(findCellByHints(mapping.goalsIdx, "--goals", "--goal", "гол", "шайб")?.text())
                var assists = parseStatInt(findCellByHints(mapping.assistsIdx, "--assists", "--passes", "перед", "пас")?.text())
                var points = parseStatInt(findCellByHints(mapping.pointsIdx, "--points", "--pts", "очк")?.text())
                var pim = parseStatInt(findCellByHints(mapping.pimIdx, "--pim", "--penalty", "--foul", "штр", "штраф")?.text())

                // Фоллбэк для таблиц без шапки и BEM-суффиксов: числовые ячейки в конце строки [И, Г, П, О, ШТР]
                if (games == null && goals == null && assists == null && points == null) {
                    val nameCellEl = cellEls.getOrNull(mapping.nameIdx) ?: playerAnchor?.parent()
                    val nameCellPos = if (nameCellEl != null) cellEls.indexOf(nameCellEl) else -1
                    val numericTail = cellEls.drop((nameCellPos + 1).coerceAtLeast(0))
                        .mapNotNull { parseStatInt(it.text()) }
                    when {
                        numericTail.size >= 5 -> {
                            games = numericTail[0]
                            goals = numericTail[1]
                            assists = numericTail[2]
                            points = numericTail[3]
                            pim = numericTail[4]
                        }
                        numericTail.size == 4 -> {
                            games = numericTail[0]
                            goals = numericTail[1]
                            assists = numericTail[2]
                            points = numericTail[3]
                        }
                        numericTail.size == 3 -> {
                            if (numericTail[0] + numericTail[1] == numericTail[2]) {
                                goals = numericTail[0]
                                assists = numericTail[1]
                                points = numericTail[2]
                            } else {
                                games = numericTail[0]
                                goals = numericTail[1]
                                assists = numericTail[2]
                            }
                        }
                    }
                }

                val finalGoals = goals ?: 0
                val finalAssists = assists ?: 0
                val finalPoints = maxOf(points ?: (finalGoals + finalAssists), finalGoals + finalAssists)
                val sourceUrl = playerAnchor?.absUrl("href").orEmpty()
                val photoUrl = line.selectFirst("img")?.absUrl("src")?.ifBlank { null }
                val posCellText = findCellByHints(mapping.posIdx, "--pos", "--amp", "амплуа")?.text()
                val pos = parsePosition(posCellText)
                    .takeIf { it != PlayerPosition.UNKNOWN }
                    ?: inferPositionFromContext(table)

                players.add(
                    Player(
                        id = stableId("player", "$fullName|$teamName"),
                        fullName = fullName,
                        photoUrl = photoUrl,
                        jerseyNumber = jersey,
                        position = pos,
                        currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
                        currentTeamName = teamName.ifBlank { "Команда не указана" },
                        divisionId = stableId("div", effectiveDivision),
                        divisionName = effectiveDivision,
                        gamesPlayed = games ?: 0,
                        goals = finalGoals,
                        assists = finalAssists,
                        points = finalPoints,
                        penaltyMinutes = pim ?: 0,
                        sourceUrl = sourceUrl
                    )
                )
            }
        }

        // 3. JoinSport и стандартные карточки игроков (.players-cards__item, .blk-tplayers__item, .player-card и т.п.)
        val cardSelectors = "${ChlhlSiteConfig.Selectors.JOINSPORT_STATS_CARD}, ${ChlhlSiteConfig.Selectors.PLAYER_CARD}"
        doc.select(cardSelectors).forEach { card ->
            val nameEl = card.selectFirst(
                ".players-cards__name, .blk-tplayers__name, .player-name, a[href*='/player/'], a[href*='/players/'], h3, h4, .name, .title, strong"
            )
            val rawName = nameEl?.text()?.trim().orEmpty()
            if (rawName.isBlank()) return@forEach

            val explicitJersey = card.selectFirst(".players-cards__num, .players-cards__number, .blk-tplayers__num, .jersey-number, .jersey, .number, .num")
                ?.text()?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            val (fullName, jersey) = cleanPlayerNameAndNumber(rawName, explicitJersey)
            if (fullName.length < 2) return@forEach

            val teamEl = card.selectFirst(".players-cards__team, .team-name, a[href*='/team/'], a[href*='/club/']")
            val teamName = extractTeamNameFromCellOrAnchor(teamEl, effectiveTeam)

            val position = parsePosition(
                card.selectFirst(".players-cards__amp, .players-cards__pos, .blk-tplayers__amp, .blk-tplayers__pos, .position, .amp")?.text()
            ).takeIf { it != PlayerPosition.UNKNOWN } ?: inferPositionFromContext(card)

            val photoUrl = card.selectFirst("img")?.absUrl("src")?.ifBlank { null }
            val sourceUrl = card.selectFirst("a[href*='/player/'], a[href*='/players/']")?.absUrl("href")
                ?: if (card.tagName() == "a" && isPlayerDetailHref(card.absUrl("href"))) card.absUrl("href")
                else card.selectFirst("a[href]")?.absUrl("href")?.takeIf { isPlayerDetailHref(it) }
                ?: ""

            val statMap = mutableMapOf<String, Int>()
            card.select(".players-cards__stat, .stat-item, .player-stat, .players-cards__col, .players-cards__row, .players-cards__info > div, li, dl > div").forEach { statEl ->
                val text = statEl.text().trim()
                val label = (statEl.selectFirst(".label, .name, .title, dt, span:first-child")?.text()?.trim() ?: text)
                    .lowercase(Locale.ROOT)
                val value = parseStatInt(statEl.selectFirst(".value, .val, .count, dd, b, strong, span:last-child")?.text())
                    ?: extractNumber(text)
                    ?: return@forEach
                when {
                    label.contains("игр") || label.contains("матч") || label.startsWith("и ") || label == "и" || label.startsWith("и:") ->
                        statMap["g_played"] = value
                    label.contains("гол") || label.contains("шайб") || label.startsWith("г ") || label == "г" || label.startsWith("г:") ->
                        statMap["goals"] = value
                    label.contains("перед") || label.contains("пас") || label.startsWith("п ") || label == "п" || label.startsWith("п:") ->
                        statMap["assists"] = value
                    label.contains("очк") || label.startsWith("о ") || label == "о" || label.startsWith("о:") ->
                        statMap["points"] = value
                    label.contains("штр") || label.contains("штраф") || label == "ш" || label.startsWith("ш:") ->
                        statMap["pim"] = value
                }
            }
            val goals = statMap["goals"] ?: card.attr("data-goals").toIntOrNull() ?: 0
            val assists = statMap["assists"] ?: card.attr("data-assists").toIntOrNull() ?: 0
            val points = maxOf(
                statMap["points"] ?: card.attr("data-points").toIntOrNull() ?: (goals + assists),
                goals + assists
            )
            val games = statMap["g_played"] ?: card.attr("data-games").toIntOrNull() ?: 0
            val pim = statMap["pim"] ?: card.attr("data-pim").toIntOrNull() ?: 0

            players.add(
                Player(
                    id = stableId("player", "$fullName|$teamName"),
                    fullName = fullName,
                    photoUrl = photoUrl,
                    jerseyNumber = jersey,
                    position = position,
                    currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
                    currentTeamName = teamName.ifBlank { "Команда не указана" },
                    divisionId = stableId("div", effectiveDivision),
                    divisionName = effectiveDivision,
                    gamesPlayed = games,
                    goals = goals,
                    assists = assists,
                    points = points,
                    penaltyMinutes = pim,
                    sourceUrl = sourceUrl
                )
            )
        }

        // 4. Универсальный сбор ссылок на игроков в составах команд (любая кастомная вёрстка со ссылками /player/...)
        val existingSourceUrls = players.mapNotNull { it.sourceUrl.takeIf { url -> url.isNotBlank() }?.substringBefore('?')?.trimEnd('/') }.toMutableSet()
        doc.select("a[href]").forEach { anchor ->
            val href = anchor.absUrl("href").trim()
            if (href.isBlank() || !isPlayerDetailHref(href)) return@forEach
            val normHref = href.substringBefore('?').trimEnd('/')
            if (normHref in existingSourceUrls) return@forEach

            // Игнорируем навигацию, протоколы матчей и календарь
            val ignoredAncestor = anchor.parents().any { parent ->
                val tag = parent.tagName().lowercase(Locale.ROOT)
                val cls = parent.className().lowercase(Locale.ROOT)
                tag in setOf("nav", "header", "footer") ||
                    cls.contains("protocol") || cls.contains("match-event") ||
                    cls.contains("blk-tcalendar") || cls.contains("calendar")
            }
            if (ignoredAncestor) return@forEach

            val container = anchor.parents().firstOrNull { parent ->
                val tag = parent.tagName().lowercase(Locale.ROOT)
                val cls = parent.className().lowercase(Locale.ROOT)
                tag == "tr" || tag == "li" || cls.contains("item") || cls.contains("card") ||
                    cls.contains("player") || cls.contains("line") || cls.contains("row")
            } ?: anchor

            val rawText = anchor.text().trim().ifBlank {
                container.selectFirst(".name, .player-name, strong, h3, h4")?.text()?.trim().orEmpty()
            }
            val explicitJersey = container.selectFirst(".num, .number, .jersey, [class*='__num']")
                ?.text()?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            val (fullName, jersey) = cleanPlayerNameAndNumber(rawText, explicitJersey)
            if (fullName.length < 3 || fullName.all { it.isDigit() }) return@forEach

            val teamAnchor = container.selectFirst("a[href*='/team/'], a[href*='/club/']")
            val teamName = extractTeamNameFromCellOrAnchor(teamAnchor?.parent() ?: teamAnchor, effectiveTeam)
            val pos = parsePosition(
                container.selectFirst(".pos, .amp, [class*='__pos'], [class*='__amp']")?.text()
            ).takeIf { it != PlayerPosition.UNKNOWN } ?: inferPositionFromContext(container)
            val photoUrl = container.selectFirst("img")?.absUrl("src")?.ifBlank { null }

            existingSourceUrls.add(normHref)
            players.add(
                Player(
                    id = stableId("player", "$fullName|$teamName"),
                    fullName = fullName,
                    photoUrl = photoUrl,
                    jerseyNumber = jersey,
                    position = pos,
                    currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
                    currentTeamName = teamName.ifBlank { "Команда не указана" },
                    divisionId = stableId("div", effectiveDivision),
                    divisionName = effectiveDivision,
                    sourceUrl = href
                )
            )
        }

        return mergePlayers(players)
    }

    private fun extractLineCellElements(line: Element): List<Element> {
        val children = line.children()
        val explicitCells = children.filter {
            it.hasClass("custom-table__cell") || it.hasClass("custom-table__col")
        }
        if (explicitCells.isNotEmpty()) return explicitCells
        return children.toList()
    }

    private fun extractLineCellTexts(line: Element): List<String> {
        return extractLineCellElements(line).map { it.text().trim() }
    }

    fun parsePlayerProfile(html: String, baseUrl: String, existing: Player? = null): Player? {
        val doc = Jsoup.parse(html, baseUrl)
        val root = doc.selectFirst(ChlhlSiteConfig.Selectors.PLAYER_PROFILE_ROOT) ?: doc
        val fullName = root.selectFirst(".blk-playerheader__title, .player-header__title, h1, .player-name")
            ?.text()?.trim()
            ?.ifBlank { existing?.fullName } ?: existing?.fullName ?: return null

        val fields = extractKeyValueFields(root)

        val number = root.selectFirst(".jersey-number, .player-number, .blk-playerheader__num")?.text()
            ?.let { jerseyRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            ?: fields["номер"]?.let { extractNumber(it) }
            ?: fields["игровой номер"]?.let { extractNumber(it) }
            ?: existing?.jerseyNumber

        val teamName = root.selectFirst(".player-team, .current-team, .blk-playerheader__team, a[href*='/team/'], a[href*='/club/']")
            ?.text()?.trim()
            ?.ifBlank { null }
            ?: fields["команда"]
            ?: existing?.currentTeamName
            ?: "Команда не указана"

        val position = parsePosition(
            root.selectFirst(".player-position, .blk-playerheader__pos")?.text()
                ?: fields["амплуа"] ?: fields["позиция"]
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
        val sportStatus = fields["статус"] ?: fields["разряд"] ?: fields["спортивный статус"] ?: existing?.sportStatus
        val photoUrl = root.selectFirst(".player-photo img, .avatar img, .blk-playerheader img")?.absUrl("src")?.ifBlank { null }
            ?: existing?.photoUrl

        val careerHistory = parseCareerHistory(root, fallbackTeamName = teamName)
            .ifEmpty { existing?.careerHistory.orEmpty() }
        val achievements = parseAchievements(root).ifEmpty { existing?.achievements.orEmpty() }
        val recentGames = parseRecentGames(root).ifEmpty { existing?.recentGames.orEmpty() }

        // Также проверяем таблицы/блоки .custom-table-stats на странице игрока
        val statsFromCustomTables = parsePlayersList(
            html = html,
            baseUrl = baseUrl,
            defaultTeamName = teamName.takeUnless { it == "Команда не указана" }.orEmpty(),
            defaultDivisionName = existing?.divisionName ?: "ЧЛХЛ"
        )
        val selfStat = statsFromCustomTables.firstOrNull()

        val explicitGames = (fields["игры"] ?: fields["игр"] ?: fields["матчи"])?.let { extractNumber(it) }
        val gamesPlayed = explicitGames
            ?: selfStat?.gamesPlayed?.takeIf { it > 0 }
            ?: careerHistory.firstOrNull()?.gamesPlayed?.takeIf { it > 0 }
            ?: careerHistory.sumOf { it.gamesPlayed }.takeIf { it > 0 }
            ?: existing?.gamesPlayed
            ?: 0

        val explicitGoals = (fields["голы"] ?: fields["шайбы"])?.let { extractNumber(it) }
        val goals = explicitGoals
            ?: selfStat?.goals?.takeIf { it > 0 }
            ?: careerHistory.firstOrNull()?.goals?.takeIf { it > 0 }
            ?: careerHistory.sumOf { it.goals }.takeIf { it > 0 }
            ?: existing?.goals
            ?: 0

        val explicitAssists = (fields["передачи"] ?: fields["пасы"])?.let { extractNumber(it) }
        val assists = explicitAssists
            ?: selfStat?.assists?.takeIf { it > 0 }
            ?: careerHistory.firstOrNull()?.assists?.takeIf { it > 0 }
            ?: careerHistory.sumOf { it.assists }.takeIf { it > 0 }
            ?: existing?.assists
            ?: 0

        val explicitPoints = fields["очки"]?.let { extractNumber(it) }
        val points = explicitPoints
            ?: (goals + assists).takeIf { it > 0 }
            ?: selfStat?.points?.takeIf { it > 0 }
            ?: careerHistory.firstOrNull()?.points?.takeIf { it > 0 }
            ?: existing?.points
            ?: 0

        val explicitPim = (fields["штраф"] ?: fields["штр"] ?: fields["штрафные минуты"])?.let { extractNumber(it) }
        val penaltyMinutes = explicitPim
            ?: selfStat?.penaltyMinutes?.takeIf { it > 0 }
            ?: careerHistory.firstOrNull()?.penaltyMinutes?.takeIf { it > 0 }
            ?: careerHistory.sumOf { it.penaltyMinutes }.takeIf { it > 0 }
            ?: existing?.penaltyMinutes
            ?: 0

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
            currentTeamId = stableId("team", teamName.ifBlank { "unknown" }),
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
        root.select(
            ".player-meta li, .bio-item, .stat-item, .info-row, .blk-playerinfo__item, .player-info__item, .blk-playerstats__item, .player-stats__item"
        ).forEach { item ->
            val label = item.selectFirst(".label, .meta-key, .title, strong, span:first-child")?.text()?.trim()?.trimEnd(':')
            val value = item.selectFirst(".value, .meta-value, .val, span:last-child")?.text()?.trim()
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

    private fun parseCareerHistory(root: Element, fallbackTeamName: String = ""): List<PlayerCareerEntry> {
        val entries = mutableListOf<PlayerCareerEntry>()
        val candidateTables = root.select("${ChlhlSiteConfig.Selectors.PLAYER_CAREER_TABLE}, table")
            .distinct()
        for (table in candidateTables) {
            val thHeaders = table.select("thead th, tr:first-child th").map { it.text().trim().lowercase(Locale.ROOT) }
            val headers = thHeaders.ifEmpty {
                table.select("tr:first-child td").map { it.text().trim().lowercase(Locale.ROOT) }
            }
            val seasonIdx = headers.indexOfFirst { it.contains("сезон") }
            val teamIdx = headers.indexOfFirst { it.contains("команд") || it.contains("клуб") }
            val divIdx = headers.indexOfFirst { it.contains("дивизион") || it.contains("турнир") || it.contains("лига") }
            val gamesIdx = headers.indexOfFirst { it == "и" || it.contains("матч") || it.contains("игр") }
            val goalsIdx = headers.indexOfFirst { it == "г" || it.contains("гол") }
            val assistsIdx = headers.indexOfFirst { it == "п" || it.contains("перед") || it.contains("пас") }
            val pointsIdx = headers.indexOfFirst { it == "о" || it.contains("очк") }
            val pimIdx = headers.indexOfFirst { it.contains("штр") || it == "ш" }

            val isCareerOrStatTable = (teamIdx != -1 || seasonIdx != -1 || divIdx != -1) &&
                (gamesIdx != -1 || goalsIdx != -1 || pointsIdx != -1)
            if (!isCareerOrStatTable) continue

            val rawRows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
            val rows = if (thHeaders.isEmpty() && rawRows.isNotEmpty() && rawRows.first() == table.selectFirst("tr")) {
                rawRows.drop(1)
            } else {
                rawRows
            }
            rows.forEach { row ->
                val cells = row.select("td")
                val teamName = cells.getOrNull(teamIdx)?.text()?.trim()?.ifBlank { fallbackTeamName }
                    ?: fallbackTeamName
                if (teamName.isBlank() || teamName == "Команда не указана") return@forEach
                val goals = parseStatInt(cells.getOrNull(goalsIdx)?.text()) ?: 0
                val assists = parseStatInt(cells.getOrNull(assistsIdx)?.text()) ?: 0
                val points = parseStatInt(cells.getOrNull(pointsIdx)?.text()) ?: (goals + assists)
                entries.add(
                    PlayerCareerEntry(
                        season = cells.getOrNull(seasonIdx)?.text()?.trim().orEmpty(),
                        teamName = teamName,
                        teamId = stableId("team", teamName),
                        divisionName = cells.getOrNull(divIdx)?.text()?.trim().orEmpty(),
                        gamesPlayed = parseStatInt(cells.getOrNull(gamesIdx)?.text()) ?: 0,
                        goals = goals,
                        assists = assists,
                        points = maxOf(points, goals + assists),
                        penaltyMinutes = parseStatInt(cells.getOrNull(pimIdx)?.text()) ?: 0
                    )
                )
            }
            if (entries.isNotEmpty()) break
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

    /**
     * Объединяет записи игроков из разных источников (состав команды + таблицы статистики + профиль),
     * сопоставляя по ID, URL профиля и нормализованному ФИО (в т.ч. при отсутствии команды на странице /stats).
     */
    fun mergePlayers(players: List<Player>, knownTeams: List<Team> = emptyList()): List<Player> {
        if (players.isEmpty()) return emptyList()

        val teamById = knownTeams.associateBy { it.id }
        val teamByNormName = knownTeams.associateBy { normalizeLookupKey(it.name) }

        fun isUnknownTeam(teamName: String, teamId: String): Boolean {
            val clean = teamName.trim().lowercase(Locale.ROOT)
            return clean.isBlank() || clean == "команда не указана" || clean == "unknown" ||
                teamId == stableId("team", "unknown")
        }

        fun resolveKnownTeam(rawTeamName: String, rawTeamId: String): Team? {
            if (rawTeamId in teamById) return teamById[rawTeamId]
            val norm = normalizeLookupKey(rawTeamName)
            if (norm.isBlank()) return null
            teamByNormName[norm]?.let { return it }
            val withoutHk = norm.removePrefix("хк ").trim()
            return teamByNormName.values.firstOrNull { candidate ->
                val candNorm = normalizeLookupKey(candidate.name).removePrefix("хк ").trim()
                candNorm == withoutHk && candNorm.isNotBlank()
            }
        }

        fun normSourceUrl(url: String): String =
            url.trim().substringBefore('?').substringBefore('#').trimEnd('/').lowercase(Locale.ROOT)

        fun nameTokenSignature(fullName: String): String =
            normalizeLookupKey(fullName)
                .split(' ')
                .filter { it.isNotBlank() }
                .sorted()
                .joinToString(" ")

        // Индексируем нормализованных игроков
        val merged = mutableListOf<Player>()
        val indexById = hashMapOf<String, Int>()
        val indexBySourceUrl = hashMapOf<String, Int>()
        val indexByNameAndTeam = hashMapOf<String, Int>()
        val indicesByNameSig = hashMapOf<String, MutableList<Int>>()

        fun combinePlayerRecords(a: Player, b: Player): Player {
            val aHasTeam = !isUnknownTeam(a.currentTeamName, a.currentTeamId)
            val bHasTeam = !isUnknownTeam(b.currentTeamName, b.currentTeamId)
            val teamName = when {
                aHasTeam -> a.currentTeamName
                bHasTeam -> b.currentTeamName
                else -> "Команда не указана"
            }
            val teamId = when {
                aHasTeam -> a.currentTeamId
                bHasTeam -> b.currentTeamId
                else -> stableId("team", "unknown")
            }
            val fullName = if (a.fullName.length >= b.fullName.length) a.fullName else b.fullName
            val divName = if (!ChlhlSiteConfig.isGenericDivisionName(a.divisionName)) a.divisionName else b.divisionName
            val divId = if (!ChlhlSiteConfig.isGenericDivisionName(a.divisionName)) a.divisionId else b.divisionId
            val goals = maxOf(a.goals, b.goals)
            val assists = maxOf(a.assists, b.assists)
            val points = maxOf(maxOf(a.points, b.points), goals + assists)
            val finalId = if (teamName == "Команда не указана") {
                a.id
            } else {
                stableId("player", "$fullName|$teamName")
            }

            return a.copy(
                id = finalId,
                fullName = fullName,
                photoUrl = a.photoUrl ?: b.photoUrl,
                jerseyNumber = a.jerseyNumber ?: b.jerseyNumber,
                position = if (a.position != PlayerPosition.UNKNOWN) a.position else b.position,
                stickHand = if (a.stickHand != StickHand.UNKNOWN) a.stickHand else b.stickHand,
                heightCm = a.heightCm ?: b.heightCm,
                weightKg = a.weightKg ?: b.weightKg,
                birthDate = a.birthDate ?: b.birthDate,
                age = a.age ?: b.age,
                sportStatus = a.sportStatus ?: b.sportStatus,
                currentTeamId = teamId,
                currentTeamName = teamName,
                divisionId = divId,
                divisionName = divName,
                gamesPlayed = maxOf(a.gamesPlayed, b.gamesPlayed),
                goals = goals,
                assists = assists,
                points = points,
                penaltyMinutes = maxOf(a.penaltyMinutes, b.penaltyMinutes),
                plusMinus = a.plusMinus ?: b.plusMinus,
                goalsAgainst = a.goalsAgainst ?: b.goalsAgainst,
                goalsAgainstAvg = a.goalsAgainstAvg ?: b.goalsAgainstAvg,
                savePercentage = a.savePercentage ?: b.savePercentage,
                shutouts = a.shutouts ?: b.shutouts,
                careerHistory = a.careerHistory.ifEmpty { b.careerHistory },
                achievements = a.achievements.ifEmpty { b.achievements },
                recentGames = a.recentGames.ifEmpty { b.recentGames },
                sourceUrl = a.sourceUrl.ifBlank { b.sourceUrl }
            )
        }

        for (rawCandidate in players) {
            val resolvedTeam = resolveKnownTeam(rawCandidate.currentTeamName, rawCandidate.currentTeamId)
            val candidate = if (resolvedTeam != null) {
                rawCandidate.copy(
                    id = stableId("player", "${rawCandidate.fullName}|${resolvedTeam.name}"),
                    currentTeamId = resolvedTeam.id,
                    currentTeamName = resolvedTeam.name,
                    divisionId = if (ChlhlSiteConfig.isGenericDivisionName(rawCandidate.divisionName) &&
                        !ChlhlSiteConfig.isGenericDivisionName(resolvedTeam.divisionName)
                    ) resolvedTeam.divisionId else rawCandidate.divisionId,
                    divisionName = if (ChlhlSiteConfig.isGenericDivisionName(rawCandidate.divisionName) &&
                        !ChlhlSiteConfig.isGenericDivisionName(resolvedTeam.divisionName)
                    ) resolvedTeam.divisionName else rawCandidate.divisionName
                )
            } else {
                rawCandidate
            }

            val candUrl = normSourceUrl(candidate.sourceUrl)
            val candSig = nameTokenSignature(candidate.fullName)
            val candUnknownTeam = isUnknownTeam(candidate.currentTeamName, candidate.currentTeamId)
            val nameTeamKey = "$candSig|${candidate.currentTeamId}"

            var matchedIdx: Int? = indexById[candidate.id]
            if (matchedIdx == null && candUrl.isNotBlank()) {
                matchedIdx = indexBySourceUrl[candUrl]
            }
            if (matchedIdx == null && candSig.isNotBlank()) {
                matchedIdx = indexByNameAndTeam[nameTeamKey]
            }
            if (matchedIdx == null && candSig.isNotBlank()) {
                val sameNameIndices = indicesByNameSig[candSig].orEmpty()
                matchedIdx = if (candUnknownTeam) {
                    // Если у новой записи нет команды (например, общая статистика) — склеиваем с известным игроком команды,
                    // если он один с таким именем, либо у него тоже нет команды.
                    sameNameIndices.singleOrNull { !isUnknownTeam(merged[it].currentTeamName, merged[it].currentTeamId) }
                        ?: sameNameIndices.firstOrNull { isUnknownTeam(merged[it].currentTeamName, merged[it].currentTeamId) }
                } else {
                    // Если у новой записи есть команда — забираем статистику из записи без команды с тем же ФИО
                    sameNameIndices.firstOrNull { isUnknownTeam(merged[it].currentTeamName, merged[it].currentTeamId) }
                }
            }

            if (matchedIdx == null) {
                val newIdx = merged.size
                merged.add(candidate)
                indexById[candidate.id] = newIdx
                if (candUrl.isNotBlank()) indexBySourceUrl[candUrl] = newIdx
                if (candSig.isNotBlank()) {
                    indexByNameAndTeam[nameTeamKey] = newIdx
                    indicesByNameSig.getOrPut(candSig) { mutableListOf() }.add(newIdx)
                }
            } else {
                val updated = combinePlayerRecords(merged[matchedIdx], candidate)
                merged[matchedIdx] = updated
                indexById[updated.id] = matchedIdx
                indexById[candidate.id] = matchedIdx
                val updUrl = normSourceUrl(updated.sourceUrl)
                if (updUrl.isNotBlank()) indexBySourceUrl[updUrl] = matchedIdx
                if (candSig.isNotBlank()) {
                    indexByNameAndTeam["$candSig|${updated.currentTeamId}"] = matchedIdx
                }
            }
        }

        return merged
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

        // 7. Заголовок турнира JoinSport (.blk-tournamentheader__title), активный пункт меню / <h1> / <title> / URL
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
        resolveTournamentTitle(doc)?.let { return it }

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

    fun normalizeLookupKey(raw: String): String {
        return raw
            .replace('\u00A0', ' ')
            .lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace('«', ' ')
            .replace('»', ' ')
            .replace('"', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun stableId(prefix: String, raw: String): String {
        val normalized = when (prefix) {
            "team" -> ChlhlSiteConfig.normalizeTeamIdKey(normalizeLookupKey(raw))
            "player" -> raw
                .replace('\u00A0', ' ')
                .lowercase(Locale.ROOT)
                .replace('ё', 'е')
                .replace('«', ' ')
                .replace('»', ' ')
                .replace('"', ' ')
                .replace(Regex("""\s+"""), " ")
                .trim()
            else -> raw.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        }
        return "${prefix}_${normalized.hashCode().toUInt().toString(16)}"
    }
}
