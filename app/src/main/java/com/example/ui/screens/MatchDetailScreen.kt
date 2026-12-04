package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SportsHockey
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchEvent
import com.example.data.model.MatchEventType
import com.example.data.model.MatchStatus
import com.example.data.model.StandingRow
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.FlashscoreMatchRow
import com.example.ui.components.FormBadgeStrip
import com.example.ui.components.MatchStatusChip
import com.example.ui.components.ScrollableEmptyContainer
import com.example.ui.components.TeamLogoBadge
import com.example.ui.components.openArenaOnMap
import com.example.ui.theme.FlashscoreNavy
import com.example.ui.theme.FlashscoreNavyDark
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularScoreStyle
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimeStyle

private enum class MatchCenterTab(val titleRu: String) {
    OVERVIEW("Обзор"),
    H2H("H2H"),
    STANDINGS("Таблица")
}

@Composable
fun MatchDetailScreen(
    match: HockeyMatch?,
    divisionStandings: List<StandingRow> = emptyList(),
    headToHeadMatches: List<HockeyMatch> = emptyList(),
    homeForm: List<String> = emptyList(),
    awayForm: List<String> = emptyList(),
    favoriteTeamIds: Set<String> = emptySet(),
    isRefreshing: Boolean = false,
    onBackClick: () -> Unit,
    onRefreshDetail: (HockeyMatch) -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onMatchClick: (String) -> Unit = {},
    onToggleFavoriteTeam: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalChlhlColors.current
    var selectedTab by rememberSaveable { mutableStateOf(MatchCenterTab.OVERVIEW) }

    LaunchedEffect(match?.id) {
        if (match != null) {
            onRefreshDetail(match)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopAppBar(
                title = "Матч-центр",
                subtitle = match?.divisionName,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        ChlhlPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { match?.let(onRefreshDetail) },
            testTag = "match_detail_pull_to_refresh",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (match == null) {
                ScrollableEmptyContainer(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Матч не найден в локальном кэше",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val tabs = MatchCenterTab.entries
                val selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

                Column(modifier = Modifier.fillMaxSize()) {
                    // Flashscore Deep Navy Scoreboard Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(FlashscoreNavy, FlashscoreNavyDark)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ЧЛХЛ · ${match.divisionName.ifBlank { "Регулярный сезон" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA6BBC6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                MatchStatusChip(status = match.status)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Home side
                                ScoreboardTeamColumn(
                                    teamName = match.homeTeamName,
                                    logoUrl = match.homeTeamLogoUrl,
                                    isFavorite = match.homeTeamId in favoriteTeamIds,
                                    onTeamClick = { onTeamClick(match.homeTeamId) },
                                    onToggleFavorite = { onToggleFavoriteTeam(match.homeTeamId) },
                                    buttonTag = "match_home_team_button",
                                    modifier = Modifier.weight(1f)
                                )

                                // Center score & date
                                Column(
                                    modifier = Modifier.width(108.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val scoreText = if (match.homeScore != null && match.awayScore != null) {
                                        "${match.homeScore} : ${match.awayScore}"
                                    } else {
                                        match.timeLabel
                                    }
                                    Text(
                                        text = scoreText,
                                        style = TabularScoreStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
                                        color = if (match.status == MatchStatus.LIVE) extended.liveAccent else Color.White
                                    )
                                    Text(
                                        text = if (match.homeScore != null) {
                                            "${match.dateLabel} · ${match.timeLabel}"
                                        } else {
                                            match.dateLabel
                                        },
                                        style = TabularTimeStyle.copy(fontSize = 11.sp),
                                        color = Color(0xFF9EB3BE),
                                        textAlign = TextAlign.Center
                                    )
                                }

                                // Away side
                                ScoreboardTeamColumn(
                                    teamName = match.awayTeamName,
                                    logoUrl = match.awayTeamLogoUrl,
                                    isFavorite = match.awayTeamId in favoriteTeamIds,
                                    onTeamClick = { onTeamClick(match.awayTeamId) },
                                    onToggleFavorite = { onToggleFavoriteTeam(match.awayTeamId) },
                                    buttonTag = "match_away_team_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (match.periodScores.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    match.periodScores.forEach { period ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "${period.label}: ${period.homeGoals}-${period.awayGoals}",
                                                style = TabularStatStyle.copy(fontSize = 12.sp),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Flashscore 3-Tab Match Center Strip: Обзор | H2H | Таблица
                    TabRow(
                        selectedTabIndex = selectedTabIndex,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        indicator = { tabPositions ->
                            if (selectedTabIndex < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                    height = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        divider = { HorizontalDivider(color = extended.cardBorder) }
                    ) {
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab
                            Tab(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                modifier = Modifier.testTag("match_detail_tab_${tab.name.lowercase()}"),
                                text = {
                                    Text(
                                        text = tab.titleRu,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("match_detail_list"),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (selectedTab) {
                            MatchCenterTab.OVERVIEW -> {
                                item(key = "venue") {
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.8.dp, extended.cardBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Информация о матче",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AccessTime,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "${match.dateLabel} · начало в ${match.timeLabel} (Челябинск)",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.Top) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LocationOn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = match.arenaName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    if (match.arenaAddress.isNotBlank()) {
                                                        Text(
                                                            text = match.arenaAddress,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { openArenaOnMap(context, match.arenaName, match.arenaAddress) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("open_arena_map_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Map,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(stringResource(R.string.action_open_map))
                                            }
                                        }
                                    }
                                }

                                item(key = "protocol_header") {
                                    Text(
                                        text = "Хронология и протокол",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (match.events.isEmpty()) {
                                    item(key = "no_events") {
                                        Card(
                                            shape = MaterialTheme.shapes.medium,
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(0.8.dp, extended.cardBorder)
                                        ) {
                                            Text(
                                                text = "События протокола (голы, передачи, удаления) появятся после публикации протокола на сайте www.chlhl.ru.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                } else {
                                    val eventsByPeriod = match.events.groupBy {
                                        it.period.ifBlank { "Матч" }
                                    }
                                    eventsByPeriod.forEach { (periodLabel, periodEvents) ->
                                        item(key = "period_block_$periodLabel") {
                                            Card(
                                                shape = MaterialTheme.shapes.medium,
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = BorderStroke(0.8.dp, extended.cardBorder)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(extended.sectionHeaderBg)
                                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                                    ) {
                                                        Text(
                                                            text = periodLabel.uppercase(),
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = 0.4.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    periodEvents.forEach { event ->
                                                        HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                                        MatchEventRow(
                                                            event = event,
                                                            onPlayerClick = { event.primaryPlayerId?.let(onPlayerClick) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            MatchCenterTab.H2H -> {
                                item(key = "form_comparison") {
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.8.dp, extended.cardBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Последние 5 матчей команд",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            TeamFormRow(
                                                teamName = match.homeTeamName,
                                                logoUrl = match.homeTeamLogoUrl,
                                                form = homeForm,
                                                onClick = { onTeamClick(match.homeTeamId) }
                                            )
                                            HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                            TeamFormRow(
                                                teamName = match.awayTeamName,
                                                logoUrl = match.awayTeamLogoUrl,
                                                form = awayForm,
                                                onClick = { onTeamClick(match.awayTeamId) }
                                            )
                                        }
                                    }
                                }

                                item(key = "h2h_list_card") {
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.8.dp, extended.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(extended.sectionHeaderBg)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = "ОЧНЫЕ ВСТРЕЧИ (${headToHeadMatches.size})",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (headToHeadMatches.isEmpty()) {
                                                Text(
                                                    text = "Загруженных очных матчей между этими командами пока нет.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(14.dp)
                                                )
                                            } else {
                                                headToHeadMatches.take(10).forEach { prevMatch ->
                                                    HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                                    FlashscoreMatchRow(
                                                        match = prevMatch,
                                                        favoriteTeamIds = favoriteTeamIds,
                                                        showDateInTimeColumn = true,
                                                        onClick = { onMatchClick(prevMatch.id) },
                                                        onTeamClick = onTeamClick
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            MatchCenterTab.STANDINGS -> {
                                item(key = "match_standings_card") {
                                    Card(
                                        shape = MaterialTheme.shapes.medium,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(0.8.dp, extended.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(extended.sectionHeaderBg)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "#",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.width(26.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "Команда",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "И",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.width(30.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "Ш",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.width(46.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "О",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.width(34.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                            }

                                            if (divisionStandings.isEmpty()) {
                                                Text(
                                                    text = "Таблица этого дивизиона появится после полной синхронизации с chlhl.ru.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(14.dp)
                                                )
                                            } else {
                                                divisionStandings.forEach { row ->
                                                    HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                                    val isMatchTeam = row.teamId == match.homeTeamId || row.teamId == match.awayTeamId
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                if (isMatchTeam) {
                                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                                                } else {
                                                                    Color.Transparent
                                                                }
                                                            )
                                                            .clickable { onTeamClick(row.teamId) }
                                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(3.dp)
                                                                .height(18.dp)
                                                                .clip(RoundedCornerShape(2.dp))
                                                                .background(
                                                                    if (row.isPlayoffZone) extended.playoffAccent else Color.Transparent
                                                                )
                                                        )
                                                        Text(
                                                            text = row.rank.toString(),
                                                            style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                                            modifier = Modifier.width(23.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                        TeamLogoBadge(
                                                            teamName = row.teamName,
                                                            logoUrl = row.teamLogoUrl,
                                                            size = 20.dp
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = row.teamName,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = if (isMatchTeam) FontWeight.Bold else FontWeight.Medium
                                                            ),
                                                            color = if (isMatchTeam) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Text(
                                                            text = row.gamesPlayed.toString(),
                                                            style = TabularStatStyle,
                                                            modifier = Modifier.width(30.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = "${row.goalsFor}-${row.goalsAgainst}",
                                                            style = TabularStatStyle.copy(fontSize = 11.sp),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.width(46.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                        Text(
                                                            text = row.points.toString(),
                                                            style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.width(34.dp),
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreboardTeamColumn(
    teamName: String,
    logoUrl: String?,
    isFavorite: Boolean,
    onTeamClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    buttonTag: String,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTeamClick)
            .padding(vertical = 4.dp)
            .testTag(buttonTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            TeamLogoBadge(
                teamName = teamName,
                logoUrl = logoUrl,
                size = 50.dp
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFavorite) "Убрать $teamName" else "Добавить $teamName",
                    tint = if (isFavorite) extended.awardGold else Color(0xFF9EB3BE),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            text = teamName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TeamFormRow(
    teamName: String,
    logoUrl: String?,
    form: List<String>,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamLogoBadge(
            teamName = teamName,
            logoUrl = logoUrl,
            size = 24.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = teamName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (form.isEmpty()) {
            Text(
                text = "Нет данных",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FormBadgeStrip(form = form, badgeSize = 20.dp)
        }
    }
}

@Composable
private fun MatchEventRow(
    event: MatchEvent,
    onPlayerClick: () -> Unit
) {
    val extended = LocalChlhlColors.current
    val isPenalty = event.type == MatchEventType.PENALTY

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = event.primaryPlayerId != null, onClick = onPlayerClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.width(46.dp)
        ) {
            Text(
                text = event.time.ifBlank { "--:--" },
                style = TabularTimeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 3.dp, horizontal = 4.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = if (isPenalty) Icons.Outlined.WarningAmber else Icons.Outlined.SportsHockey,
            contentDescription = if (isPenalty) "Удаление" else "Гол",
            tint = if (isPenalty) extended.awardGold else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = event.primaryPlayerName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (event.strengthTag.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = event.strengthTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                if (isPenalty && event.penaltyMinutes != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${event.penaltyMinutes} мин",
                        style = TabularStatStyle,
                        color = extended.awardGold
                    )
                }
            }
            if (event.assistPlayerNames.isNotEmpty()) {
                Text(
                    text = "Передачи: ${event.assistPlayerNames.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (event.description.isNotBlank()) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (event.teamName.isNotBlank()) {
                Text(
                    text = event.teamName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
