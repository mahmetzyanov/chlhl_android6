package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.LeaderboardCategory
import com.example.data.model.Player
import com.example.data.model.StandingRow
import com.example.ui.components.EmptyDataCard
import com.example.ui.components.PositionBadge
import com.example.ui.components.ShimmerListSkeleton
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.viewmodel.LeagueSubTab
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueScreen(
    state: MainUiState,
    onSelectDivision: (String?) -> Unit,
    onSelectSubTab: (LeagueSubTab) -> Unit,
    onRefresh: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subTabs = LeagueSubTab.entries
    val selectedSubTabIndex = subTabs.indexOf(state.filters.selectedLeagueSubTab).coerceAtLeast(0)

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SyncErrorBanner(
                syncState = state.syncState,
                lastSyncMillis = state.preferences.lastSyncMillis,
                onRetry = onRefresh
            )

            if (state.divisions.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.divisions, key = { it.id }) { division ->
                        val selected = state.activeLeagueDivisionId == division.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDivision(division.id) },
                            label = { Text(division.name) },
                            modifier = Modifier.testTag("league_division_${division.id}")
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedSubTabIndex,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background,
                divider = { HorizontalDivider(color = LocalChlhlColors.current.cardBorder) }
            ) {
                subTabs.forEach { tab ->
                    Tab(
                        selected = state.filters.selectedLeagueSubTab == tab,
                        onClick = { onSelectSubTab(tab) },
                        text = { Text(tab.titleRu) },
                        modifier = Modifier.testTag("league_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when {
                state.isRefreshing && !state.hasAnyData -> {
                    ShimmerListSkeleton(count = 5)
                }

                state.filters.selectedLeagueSubTab == LeagueSubTab.STANDINGS -> {
                    StandingsTableContent(
                        rows = state.filteredStandings,
                        siteBaseUrl = state.preferences.siteBaseUrl,
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        onTeamClick = onTeamClick
                    )
                }

                else -> {
                    val category = when (state.filters.selectedLeagueSubTab) {
                        LeagueSubTab.SCORERS -> LeaderboardCategory.SCORERS
                        LeagueSubTab.SNIPERS -> LeaderboardCategory.SNIPERS
                        LeagueSubTab.ASSISTS -> LeaderboardCategory.ASSISTS
                        LeagueSubTab.PENALTIES -> LeaderboardCategory.PENALTIES
                        LeagueSubTab.STANDINGS -> LeaderboardCategory.SCORERS
                    }
                    LeaderboardContent(
                        category = category,
                        players = state.leaderboardPlayers(category),
                        siteBaseUrl = state.preferences.siteBaseUrl,
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        onPlayerClick = onPlayerClick
                    )
                }
            }
        }
    }
}

@Composable
private fun StandingsTableContent(
    rows: List<StandingRow>,
    siteBaseUrl: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onTeamClick: (String) -> Unit
) {
    if (rows.isEmpty()) {
        EmptyDataCard(
            title = "Турнирная таблица",
            description = "Таблицы по дивизионам появятся после синхронизации с $siteBaseUrl.",
            siteBaseUrl = siteBaseUrl,
            isRefreshing = isRefreshing,
            onRefreshClick = onRefresh
        )
        return
    }

    val extended = LocalChlhlColors.current
    val horizontalScroll = rememberScrollState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("standings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "table_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(vertical = 10.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "М",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(26.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Команда",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(138.dp)
                        )
                        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                            TableHeaderCell("И", 34.dp)
                            TableHeaderCell("В", 34.dp)
                            TableHeaderCell("ВО", 36.dp)
                            TableHeaderCell("П", 34.dp)
                            TableHeaderCell("ПО", 36.dp)
                            TableHeaderCell("Ш", 58.dp)
                            TableHeaderCell("+/-", 42.dp)
                            TableHeaderCell("О", 38.dp, highlighted = true)
                        }
                    }

                    rows.forEachIndexed { index, row ->
                        if (index > 0) {
                            HorizontalDivider(color = extended.cardBorder)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onTeamClick(row.teamId) }
                                .padding(vertical = 10.dp, horizontal = 10.dp)
                                .testTag("standing_row_${row.teamId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (row.isPlayoffZone) extended.playoffAccent else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                            Text(
                                text = row.rank.toString(),
                                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.width(23.dp),
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.width(138.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TeamLogoBadge(
                                    teamName = row.teamName,
                                    logoUrl = row.teamLogoUrl,
                                    size = 24.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = row.teamName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                                TableStatCell(row.gamesPlayed.toString(), 34.dp)
                                TableStatCell(row.wins.toString(), 34.dp)
                                TableStatCell(row.overtimeWins.toString(), 36.dp)
                                TableStatCell(row.losses.toString(), 34.dp)
                                TableStatCell(row.overtimeLosses.toString(), 36.dp)
                                TableStatCell("${row.goalsFor}-${row.goalsAgainst}", 58.dp)
                                val diffText = if (row.goalDiff > 0) "+${row.goalDiff}" else row.goalDiff.toString()
                                TableStatCell(diffText, 42.dp)
                                TableStatCell(row.points.toString(), 38.dp, highlighted = true)
                            }
                        }
                    }
                }
            }
        }

        item(key = "playoff_legend") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(extended.playoffAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Зона плей-офф · Нажмите на команду для просмотра состава",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: Dp, highlighted: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(width),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun TableStatCell(text: String, width: Dp, highlighted: Boolean = false) {
    Text(
        text = text,
        style = TabularStatStyle.copy(fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.width(width),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun LeaderboardContent(
    category: LeaderboardCategory,
    players: List<Player>,
    siteBaseUrl: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onPlayerClick: (String) -> Unit
) {
    if (players.isEmpty()) {
        EmptyDataCard(
            title = "Рейтинг: ${category.titleRu}",
            description = "Лидеры лиги появятся после загрузки статистики игроков с $siteBaseUrl.",
            siteBaseUrl = siteBaseUrl,
            isRefreshing = isRefreshing,
            onRefreshClick = onRefresh
        )
        return
    }

    val extended = LocalChlhlColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("leaderboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(players.take(50), key = { _, player -> player.id }) { index, player ->
            val rank = index + 1
            val primaryMetric = when (category) {
                LeaderboardCategory.SCORERS -> "${player.points} О"
                LeaderboardCategory.SNIPERS -> "${player.goals} Г"
                LeaderboardCategory.ASSISTS -> "${player.assists} П"
                LeaderboardCategory.PENALTIES -> "${player.penaltyMinutes} ШТР"
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayerClick(player.id) }
                    .testTag("leader_player_${player.id}"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rank.toString(),
                        style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (rank <= 3) extended.awardGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(28.dp),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = player.fullName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            PositionBadge(position = player.position)
                        }
                        Text(
                            text = "${player.currentTeamName} · И: ${player.gamesPlayed} · ${player.goals}+${player.assists}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = primaryMetric,
                        style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
