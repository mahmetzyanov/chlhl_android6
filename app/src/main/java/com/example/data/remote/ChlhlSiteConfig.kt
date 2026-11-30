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
        const val JOINSPORT_CALENDAR_UNIT = "section.blk-tcalendar .blk-tcalendar__unit"
        const val JOINSPORT_STATS_ROW = ".custom-table-stats .custom-table__line"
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
        const val TEAM_CARD = ".team-card, .club-card, .team-item, .blk-tteams__item"
        const val PLAYER_CARD = ".player-card, .roster-player, .player-row"
        const val PLAYER_PROFILE_ROOT = ".player-profile, .player-dossier, main, body"
        const val PLAYER_CAREER_TABLE = "table.career, table.career-history, .career table"
        const val PLAYER_ACHIEVEMENT_ITEM = ".achievement, .award-item, .achievements li, .awards li"
        const val PLAYER_GAME_LOG_ROW = "table.game-log tbody tr, .recent-games tbody tr"
    }
}
