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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

private enum class StandingsSortColumn {
    RANK, GAMES, WINS, LOSSES, DIFF, POINTS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueScreen(
    state: MainUiState,
    onSelectDivision: (String?) -> Unit,
    onSelectSubTab: (LeagueSubTab) -> Unit,
    onRefresh: () -> Unit,
    onSyncStandings: () -> Unit,
    onToggleFavoriteTeam: (StandingRow) -> Unit,
    onOpenFavorites: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subTabs = LeagueSubTab.entries
    val selectedSubTabIndex = subTabs.indexOf(state.filters.selectedLeagueSubTab).coerceAtLeast(0)

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = if (state.filters.selectedLeagueSubTab == LeagueSubTab.STANDINGS) onSyncStandings else onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SyncErrorBanner(
                syncState = state.syncState,
                lastSyncMillis = state.preferences.lastSyncMillis,
                onRetry = if (state.filters.selectedLeagueSubTab == LeagueSubTab.STANDINGS) onSyncStandings else onRefresh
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
                        favoriteTeamIds = state.favoriteTeamIds,
                        totalFavoriteTeamsCount = state.favoriteTeamIds.size,
                        siteBaseUrl = state.preferences.siteBaseUrl,
                        isRefreshing = state.isRefreshing,
                        onSyncStandings = onSyncStandings,
                        onToggleFavoriteTeam = onToggleFavoriteTeam,
                        onOpenFavorites = onOpenFavorites,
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
    favoriteTeamIds: Set<String>,
    totalFavoriteTeamsCount: Int,
    siteBaseUrl: String,
    isRefreshing: Boolean,
    onSyncStandings: () -> Unit,
    onToggleFavoriteTeam: (StandingRow) -> Unit,
    onOpenFavorites: () -> Unit,
    onTeamClick: (String) -> Unit
) {
    if (rows.isEmpty()) {
        EmptyDataCard(
            title = "Турнирная таблица ЧЛХЛ",
            description = "Таблица с командами, играми, победами, поражениями и очками загружается с $siteBaseUrl через Jsoup и сохраняется в локальную базу Room.",
            siteBaseUrl = siteBaseUrl,
            isRefreshing = isRefreshing,
            onRefreshClick = onSyncStandings
        )
        return
    }

    val extended = LocalChlhlColors.current
    val horizontalScroll = rememberScrollState()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    var sortColumn by rememberSaveable { mutableStateOf(StandingsSortColumn.RANK) }
    var sortAscending by rememberSaveable { mutableStateOf(true) }

    fun onHeaderClick(column: StandingsSortColumn) {
        if (sortColumn == column) {
            sortAscending = !sortAscending
        } else {
            sortColumn = column
            sortAscending = column == StandingsSortColumn.RANK || column == StandingsSortColumn.LOSSES
        }
    }

    val divisionFavoritesCount = rows.count { it.teamId in favoriteTeamIds }

    val displayedRows = rows
        .filter { row ->
            queryMatch(row.teamName, searchQuery) && (!onlyFavorites || row.teamId in favoriteTeamIds)
        }
        .let { list ->
            val comparator = when (sortColumn) {
                StandingsSortColumn.RANK -> compareBy<StandingRow> { it.rank }
                StandingsSortColumn.GAMES -> compareBy<StandingRow> { it.gamesPlayed }
                StandingsSortColumn.WINS -> compareBy<StandingRow> { it.wins + it.overtimeWins }
                StandingsSortColumn.LOSSES -> compareBy<StandingRow> { it.losses + it.overtimeLosses }
                StandingsSortColumn.DIFF -> compareBy<StandingRow> { it.goalDiff }
                StandingsSortColumn.POINTS -> compareBy<StandingRow> { it.points }
            }
            if (sortAscending) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
        }

    val leader = rows.minByOrNull { it.rank }
    val bestAttack = rows.maxByOrNull { it.goalsFor }
    val bestDefense = rows.filter { it.gamesPlayed > 0 }.minByOrNull { it.goalsAgainst }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("standings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leader != null) {
            item(key = "standings_highlights") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HighlightMetricCard(
                        title = "Лидер",
                        teamName = leader.teamName,
                        metric = "${leader.points} очк.",
                        modifier = Modifier.weight(1f)
                    )
                    if (bestAttack != null) {
                        HighlightMetricCard(
                            title = "Атака",
                            teamName = bestAttack.teamName,
                            metric = "${bestAttack.goalsFor} шайб",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (bestDefense != null) {
                        HighlightMetricCard(
                            title = "Оборона",
                            teamName = bestDefense.teamName,
                            metric = "${bestDefense.goalsAgainst} проп.",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "standings_controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск команды") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("standings_search_input")
                )
                OutlinedButton(
                    onClick = onSyncStandings,
                    enabled = !isRefreshing,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("standings_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Обновить таблицу",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item(key = "standings_favorites_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = {
                        Text(
                            if (divisionFavoritesCount > 0) {
                                "Любимые ($divisionFavoritesCount)"
                            } else {
                                "Только любимые"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = if (onlyFavorites) extended.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("standings_favorites_filter_chip")
                )
                if (totalFavoriteTeamsCount > 0) {
                    AssistChip(
                        onClick = onOpenFavorites,
                        label = { Text("Мои команды ($totalFavoriteTeamsCount)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = extended.liveAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.testTag("standings_open_favorites_btn")
                    )
                }
            }
        }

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
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        SortableHeaderCell(
                            text = "М",
                            width = 28.dp,
                            active = sortColumn == StandingsSortColumn.RANK,
                            ascending = sortAscending,
                            onClick = { onHeaderClick(StandingsSortColumn.RANK) }
                        )
                        Text(
                            text = "Команда",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(126.dp)
                        )
                        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                            SortableHeaderCell(
                                text = "И",
                                width = 36.dp,
                                active = sortColumn == StandingsSortColumn.GAMES,
                                ascending = sortAscending,
                                onClick = { onHeaderClick(StandingsSortColumn.GAMES) }
                            )
                            SortableHeaderCell(
                                text = "В",
                                width = 36.dp,
                                active = sortColumn == StandingsSortColumn.WINS,
                                ascending = sortAscending,
                                onClick = { onHeaderClick(StandingsSortColumn.WINS) }
                            )
                            TableHeaderCell("ВО", 36.dp)
                            SortableHeaderCell(
                                text = "П",
                                width = 36.dp,
                                active = sortColumn == StandingsSortColumn.LOSSES,
                                ascending = sortAscending,
                                onClick = { onHeaderClick(StandingsSortColumn.LOSSES) }
                            )
                            TableHeaderCell("ПО", 36.dp)
                            TableHeaderCell("Ш", 58.dp)
                            SortableHeaderCell(
                                text = "+/-",
                                width = 44.dp,
                                active = sortColumn == StandingsSortColumn.DIFF,
                                ascending = sortAscending,
                                onClick = { onHeaderClick(StandingsSortColumn.DIFF) }
                            )
                            SortableHeaderCell(
                                text = "О",
                                width = 42.dp,
                                highlighted = true,
                                active = sortColumn == StandingsSortColumn.POINTS,
                                ascending = sortAscending,
                                onClick = { onHeaderClick(StandingsSortColumn.POINTS) }
                            )
                        }
                    }

                    if (displayedRows.isEmpty()) {
                        Text(
                            text = if (onlyFavorites) {
                                "В этом дивизионе нет отмеченных команд. Нажмите на сердечко рядом с командой, чтобы добавить её в избранное."
                            } else {
                                "Команды по запросу «$searchQuery» не найдены"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        displayedRows.forEachIndexed { index, row ->
                            if (index > 0) {
                                HorizontalDivider(color = extended.cardBorder)
                            }
                            val isFavorite = row.teamId in favoriteTeamIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTeamClick(row.teamId) }
                                    .padding(vertical = 4.dp, horizontal = 6.dp)
                                    .testTag("standing_row_${row.teamId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onToggleFavoriteTeam(row) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("standing_favorite_btn_${row.teamId}")
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (isFavorite) {
                                            "Убрать ${row.teamName} из избранного"
                                        } else {
                                            "Добавить ${row.teamName} в избранное"
                                        },
                                        tint = if (isFavorite) extended.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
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
                                    modifier = Modifier.width(25.dp),
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.width(126.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TeamLogoBadge(
                                        teamName = row.teamName,
                                        logoUrl = row.teamLogoUrl,
                                        size = 24.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = row.teamName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isFavorite) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                                    TableStatCell(row.gamesPlayed.toString(), 36.dp)
                                    TableStatCell(row.wins.toString(), 36.dp)
                                    TableStatCell(row.overtimeWins.toString(), 36.dp)
                                    TableStatCell(row.losses.toString(), 36.dp)
                                    TableStatCell(row.overtimeLosses.toString(), 36.dp)
                                    TableStatCell("${row.goalsFor}-${row.goalsAgainst}", 58.dp)
                                    val diffText = if (row.goalDiff > 0) "+${row.goalDiff}" else row.goalDiff.toString()
                                    TableStatCell(diffText, 44.dp)
                                    TableStatCell(row.points.toString(), 42.dp, highlighted = true)
                                }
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
                    text = "Зона плей-офф · Нажмите на сердечко, чтобы отслеживать команду в разделе «Избранное»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun queryMatch(name: String, query: String): Boolean {
    val q = query.trim().lowercase()
    return q.isBlank() || name.lowercase().contains(q)
}

@Composable
private fun HighlightMetricCard(
    title: String,
    teamName: String,
    metric: String,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = teamName,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metric,
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SortableHeaderCell(
    text: String,
    width: Dp,
    active: Boolean,
    ascending: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    val arrow = if (active) (if (ascending) "↑" else "↓") else ""
    Text(
        text = "$text$arrow",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (active || highlighted) FontWeight.Bold else FontWeight.Medium,
        color = if (active || highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick),
        textAlign = TextAlign.Center
    )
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
