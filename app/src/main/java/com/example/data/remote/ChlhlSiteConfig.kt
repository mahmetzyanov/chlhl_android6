package com.example.data.remote

/**
 * Централизованная конфигурация URL-путей и CSS-селекторов для сайта www.chlhl.ru.
 * Вынесена в отдельный объект, чтобы при изменении вёрстки сайта не приходилось
 * переписывать экраны, ViewModel или слой Room.
 */
object ChlhlSiteConfig {
    const val DEFAULT_BASE_URL = "https://www.chlhl.ru"
    const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) CHLHLApp/1.0 Mobile Safari/537.36"
    const val CONNECT_TIMEOUT_SEC = 12L
    const val READ_TIMEOUT_SEC = 18L

    val TOURNAMENTS_PATH_CANDIDATES = listOf(
        "/tournaments",
        "/championship"
    )

    val CALENDAR_PATH_CANDIDATES = listOf(
        "/calendar",
        "/schedule",
        "/matches",
        "/games",
        "/raspisanie"
    )

    val STANDINGS_PATH_CANDIDATES = listOf(
        "/tournaments",
        "/standings",
        "/tables",
        "/table",
        "/turnirnaya-tablica",
        "/championship"
    )

    val TEAMS_PATH_CANDIDATES = listOf(
        "/participants/teams",
        "/teams",
        "/komandy",
        "/clubs"
    )

    val PLAYERS_PATH_CANDIDATES = listOf(
        "/participants/players",
        "/players",
        "/stats",
        "/statistics",
        "/leaders",
        "/igroki"
    )

    val TOURNAMENTS_LINK_KEYWORDS = listOf("все дивизионы", "чемпионат", "турнир", "tournaments")
    val CALENDAR_LINK_KEYWORDS = listOf("календар", "расписан", "матч", "игр", "calendar", "schedule", "match")
    val STANDINGS_LINK_KEYWORDS = listOf("таблиц", "турнир", "дивизион", "standing", "table")
    val TEAMS_LINK_KEYWORDS = listOf("команд", "клуб", "состав", "team")
    val PLAYERS_LINK_KEYWORDS = listOf("игрок", "статистик", "бомбардир", "снайпер", "player", "stat", "leader")

    object Selectors {
        const val TOURNAMENT_ARCHIVE_LINK = "section.blk-tarchive a.blk-tarchive__link[href*=/tournament/]"
        const val TOURNAMENT_HEADER_TITLE = ".blk-tournamentheader__title"
        const val TEAM_HEADER_TITLE = ".blk-teamheader__title, .team-header__title, .team-header h1, .blk-head__title"
        const val JOINSPORT_CALENDAR_UNIT = "section.blk-tcalendar .blk-tcalendar__unit"
        const val JOINSPORT_STATS_TABLE = ".custom-table-stats, .custom-table, .custom-table--stats"
        const val JOINSPORT_STATS_ROW = ".custom-table-stats .custom-table__line, .custom-table .custom-table__line"
        const val JOINSPORT_STATS_CARD = ".players-cards__item"

        const val MATCH_CARD = ".match-card, .game-card, .match-item, .schedule-item, article.match, tr.match-row"
        const val MATCH_DIVISION = ".division, .league, .match-division, [data-division]"
        const val MATCH_DATE = ".date, .match-date, .game-date, time"
        const val MATCH_TIME = ".time, .match-time, .game-time"
        const val MATCH_ARENA = ".arena, .rink, .venue, .location, .match-arena"
        const val MATCH_ADDRESS = ".arena-address, .address, [data-address]"
        const val MATCH_HOME_TEAM = ".home-team, .team-home, .team-left, .host"
        const val MATCH_AWAY_TEAM = ".away-team, .team-away, .team-right, .guest"
        const val MATCH_SCORE = ".score, .match-score, .game-score, .result"
        const val MATCH_STATUS = ".status, .match-status, .live-badge"

        const val PROTOCOL_PERIOD = ".period-score, .periods td, [data-period]"
        const val PROTOCOL_EVENT = ".protocol-event, .match-event, .goal-row, .penalty-row, table.protocol tbody tr"

        const val STANDINGS_TABLE = "table.table--table, table.standings, table.tournament-table, table.league-table, table"
        const val TEAM_CARD = ".team-card, .club-card, .team-item, .blk-tteams__item, .blk-tteams a, a.blk-tteams__item, .team-list__item, .teams-card, .blk-tteams__unit, .teams-list__item"
        const val PLAYER_CARD = ".player-card, .roster-player, .player-row, .blk-tplayers__item, .blk-players__item, .team-players__item, .squad__item, .roster__item"
        const val PLAYER_PROFILE_ROOT = ".player-profile, .player-dossier, .blk-player, main, body"
        const val PLAYER_CAREER_TABLE = "table.career, table.career-history, .career table"
        const val PLAYER_ACHIEVEMENT_ITEM = ".achievement, .award-item, .achievements li, .awards li"
        const val PLAYER_GAME_LOG_ROW = "table.game-log tbody tr, .recent-games tbody tr"
    }

    /**
     * Официальная иерархия базовых дивизионов ЧЛХЛ (используется для распознавания и сортировки
     * реальных дивизионов, загруженных с www.chlhl.ru).
     */
    val OFFICIAL_DIVISIONS = listOf(
        "Дебютант",
        "Прогресс-Б",
        "Прогресс-А",
        "Прогресс",
        "Любитель-Б",
        "Любитель-А",
        "Разрядник & Мастер",
        "Ветеран"
    )

    private val GENERIC_DIVISION_REGEX = Regex("""^(?:дивизион|лига|группа)\s*\d+$""")
    private val SEASON_SUFFIX_REGEX = Regex(
        """(?:\s*[·•|/,-]?\s*(?:сезон|season)?\s*20\d{2}\s*[/\-–]\s*20?\d{2}\b.*$)""",
        RegexOption.IGNORE_CASE
    )
    private val EXTRA_TOURNAMENT_PREFIX_REGEX = Regex(
        """^(?:открытый\s+чемпионат\s+члхл|чемпионат\s+члхл|регулярный\s+чемпионат\s+члхл)\s*[.:«"]?\s*""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Сопоставляет произвольный текст (заголовок, пункт меню, URL-слаг, option) с каноническим
     * названием дивизиона ЧЛХЛ, если он является одним из основных дивизионов чемпионата.
     * Названия кубков и плей-офф сохраняются отдельно и не схлопываются с регулярным дивизионом.
     */
    fun matchCanonicalDivisionName(raw: String): String? {
        val cleaned = normalizeLatinLookalikes(
            raw.lowercase()
                .replace('ё', 'е')
                .replace("&amp;", "&")
                .replace(Regex("""[«»"'()]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        )
        if (cleaned.isBlank()) return null

        // Отдельные кубки и стадии плей-офф оставляем под их собственным названием
        if (cleaned.contains("кубок") ||
            cleaned.contains("суперкубок") ||
            cleaned.contains("плей-офф") ||
            cleaned.contains("playoff") ||
            cleaned.contains("play-off")
        ) {
            return null
        }

        val compact = cleaned.replace("—", "-").replace("–", "-")

        return when {
            compact.contains("разрядник") ||
                compact.contains("razryadnik") ||
                (compact.contains("мастер") && (compact.contains("&") || compact.contains(" и ") || compact.contains("разряд"))) ->
                "Разрядник & Мастер"

            compact.contains("дебютант") || compact.contains("debutant") ->
                "Дебютант"

            Regex("""(?:прогресс|progress)[\s\-_]*б(?![а-яa-z0-9])""").containsMatchIn(compact) ->
                "Прогресс-Б"

            Regex("""(?:прогресс|progress)[\s\-_]*а(?![а-яa-z0-9])""").containsMatchIn(compact) ->
                "Прогресс-А"

            Regex("""(?<![а-яa-z0-9])(?:прогресс|progress)(?![а-яa-z0-9])""").containsMatchIn(compact) ->
                "Прогресс"

            Regex("""(?:любитель|lubitel|lyubitel)[\s\-_]*б(?![а-яa-z0-9])""").containsMatchIn(compact) ->
                "Любитель-Б"

            Regex("""(?:любитель|lubitel|lyubitel)[\s\-_]*а(?![а-яa-z0-9])""").containsMatchIn(compact) ->
                "Любитель-А"

            compact.contains("ветеран") || compact.contains("veteran") ->
                "Ветеран"

            else -> null
        }
    }

    fun normalizeDivisionName(raw: String): String {
        val trimmed = raw
            .replace("&amp;", "&")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (trimmed.isBlank()) return "ЧЛХЛ"

        val withoutSeason = trimmed
            .replace(SEASON_SUFFIX_REGEX, "")
            .trim()
            .trimEnd('.', ',', '-', '·', '»', '"')
            .trim()

        val candidate = withoutSeason.ifBlank { trimmed }
        matchCanonicalDivisionName(candidate)?.let { return it }

        val strippedPrefix = candidate
            .replace(EXTRA_TOURNAMENT_PREFIX_REGEX, "")
            .trim()
            .trim('«', '»', '"', '.', ' ')
        if (strippedPrefix.isNotBlank()) {
            matchCanonicalDivisionName(strippedPrefix)?.let { return it }
            return strippedPrefix
        }
        return candidate
    }

    fun isGenericDivisionName(raw: String): Boolean {
        val normalized = raw.trim().lowercase().replace('ё', 'е')
        if (normalized.isBlank()) return true
        return normalized == "члхл" ||
            normalized == "все дивизионы" ||
            normalized == "турнирная таблица" ||
            normalized == "турнирные таблицы" ||
            normalized == "общая таблица" ||
            normalized == "таблица" ||
            GENERIC_DIVISION_REGEX.matches(normalized)
    }

    fun divisionSortOrder(name: String): Int {
        val canonical = matchCanonicalDivisionName(name)
        val idx = canonical?.let { OFFICIAL_DIVISIONS.indexOf(it) } ?: -1
        return if (idx >= 0) idx else OFFICIAL_DIVISIONS.size
    }

    fun sortDivisions(divisions: List<com.example.data.model.Division>): List<com.example.data.model.Division> {
        return divisions
            .distinctBy { it.id }
            .sortedWith(
                compareBy<com.example.data.model.Division> { divisionSortOrder(it.name) }
                    .thenBy { it.name.lowercase() }
            )
    }

    fun officialDivisionModels(idFactory: (String) -> String): List<com.example.data.model.Division> {
        return OFFICIAL_DIVISIONS.map { name ->
            com.example.data.model.Division(
                id = idFactory(name),
                name = name
            )
        }
    }

    fun cleanTeamName(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace('ё', 'е')
            .replace('Ё', 'Е')
            .replace(Regex("""[«»"'“”]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun normalizeTeamIdKey(raw: String): String {
        val cleaned = cleanTeamName(raw).lowercase()
        val stripped = cleaned
            .replace(Regex("""^(?:хк|нхк|мхк|фк|хоккейный\s+клуб)\s+"""), "")
            .trim()
        return stripped.ifBlank { cleaned }
    }

    private fun normalizeLatinLookalikes(text: String): String {
        // Заменяем латинские A/B после дефиса или пробела в суффиксах дивизионов («Прогресс-A», «Любитель-B»)
        return text
            .replace(Regex("""([\s\-_])a(?![а-яa-z0-9])"""), "$1а")
            .replace(Regex("""([\s\-_])b(?![а-яa-z0-9])"""), "$1б")
    }
}

