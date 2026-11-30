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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsHockey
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Team
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.EmptyDataCard
import com.example.ui.components.ScrollableEmptyContainer
import com.example.ui.components.ShimmerListSkeleton
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.TeamOverview
import com.example.ui.viewmodel.TeamSortMode
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectDivision: (String?) -> Unit,
    onSelectSort: (TeamSortMode) -> Unit,
    onToggleOnlyFavorites: () -> Unit,
    onClearFilters: () -> Unit,
    onToggleFavoriteTeam: (Team) -> Unit,
    onRefresh: () -> Unit,
    onTeamClick: (String) -> Unit,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val allTeams = state.allTeamOverviews
    val filteredTeams = state.filteredTeamOverviews
    val searchQuery = state.filters.teamSearchQuery
    val hasActiveFilters = searchQuery.isNotBlank() ||
        state.filters.selectedTeamDivisionId != null ||
        state.filters.onlyFavoriteTeamsInDirectory

    Column(modifier = modifier.fillMaxSize()) {
            SyncErrorBanner(
                syncState = state.syncState,
                lastSyncMillis = state.preferences.lastSyncMillis,
                onRetry = onRefresh
            )

            // Pinned real-time team search bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Поиск команды по названию или дивизиону...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Поиск команды"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("teams_search_clear_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teams_search_input")
                )

                if (hasActiveFilters && allTeams.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Показано команд: ${filteredTeams.size} из ${allTeams.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("teams_search_count")
                        )
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("teams_clear_filters_btn")
                        ) {
                            Text("Сбросить")
                        }
                    }
                }
            }

            // Division + Favorites filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "teams_fav_filter") {
                    val onlyFavs = state.filters.onlyFavoriteTeamsInDirectory
                    val favCount = state.favoriteTeamIds.size
                    FilterChip(
                        selected = onlyFavs,
                        onClick = onToggleOnlyFavorites,
                        label = {
                            Text(if (favCount > 0) "Любимые ($favCount)" else "Любимые")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (onlyFavs) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (onlyFavs) extended.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("teams_favorites_filter_chip")
                    )
                }

                if (state.divisions.isNotEmpty()) {
                    item(key = "teams_div_all") {
                        FilterChip(
                            selected = state.filters.selectedTeamDivisionId == null,
                            onClick = { onSelectDivision(null) },
                            label = { Text("Все дивизионы") },
                            modifier = Modifier.testTag("teams_division_all")
                        )
                    }
                    items(state.divisions, key = { it.id }) { division ->
                        FilterChip(
                            selected = state.filters.selectedTeamDivisionId == division.id,
                            onClick = { onSelectDivision(division.id) },
                            label = { Text(division.name) },
                            modifier = Modifier.testTag("teams_division_${division.id}")
                        )
                    }
                }
            }

            // Sort chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TeamSortMode.entries, key = { it.name }) { mode ->
                    FilterChip(
                        selected = state.filters.selectedTeamSort == mode,
                        onClick = { onSelectSort(mode) },
                        label = { Text(mode.titleRu) },
                        modifier = Modifier.testTag("teams_sort_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = extended.cardBorder)

            ChlhlPullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                testTag = "teams_pull_to_refresh",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isRefreshing && allTeams.isEmpty() -> {
                        ScrollableEmptyContainer {
                            ShimmerListSkeleton(count = 5)
                        }
                    }

                    allTeams.isEmpty() -> {
                        ScrollableEmptyContainer {
                            EmptyDataCard(
                                title = "Команды ЧЛХЛ",
                                description = "Список команд с полной статистикой (игры, победы, шайбы, очки, форма и расписание) загружается с ${state.preferences.siteBaseUrl} и сохраняется в локальную базу Room. Потяните экран вниз или нажмите «Обновить».",
                                siteBaseUrl = state.preferences.siteBaseUrl,
                                isRefreshing = state.isRefreshing,
                                onRefreshClick = onRefresh
                            )
                        }
                    }

                    filteredTeams.isEmpty() -> {
                        ScrollableEmptyContainer {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, extended.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Команды по выбранным условиям не найдены",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Попробуйте изменить поисковый запрос, выбрать другой дивизион или сбросить фильтры.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = onClearFilters,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Сбросить фильтры")
                                    }
                                }
                            }
                        }
                    }

                else -> {
                    val topPointsTeam = filteredTeams.maxByOrNull { it.points }
                    val topAttackTeam = filteredTeams.maxByOrNull { it.goalsFor }
                    val bestDefenseTeam = filteredTeams.filter { it.gamesPlayed > 0 }.minByOrNull { it.goalsAgainstPerGame }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("teams_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (searchQuery.isBlank() && topPointsTeam != null) {
                            item(key = "teams_kpi_summary") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TeamSummaryMetricCard(
                                        label = "Команд",
                                        primary = filteredTeams.size.toString(),
                                        secondary = "в списке",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (topAttackTeam != null && topAttackTeam.goalsFor > 0) {
                                        TeamSummaryMetricCard(
                                            label = "Лучшая атака",
                                            primary = "${topAttackTeam.goalsFor} ш.",
                                            secondary = topAttackTeam.team.name,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (bestDefenseTeam != null) {
                                        TeamSummaryMetricCard(
                                            label = "Оборона",
                                            primary = String.format(Locale.US, "%.1f/и", bestDefenseTeam.goalsAgainstPerGame),
                                            secondary = bestDefenseTeam.team.name,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredTeams, key = { it.team.id }) { overview ->
                            TeamOverviewCard(
                                overview = overview,
                                onTeamClick = { onTeamClick(overview.team.id) },
                                onToggleFavorite = { onToggleFavoriteTeam(overview.team) },
                                onMatchClick = onMatchClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamSummaryMetricCard(
    label: String,
    primary: String,
    secondary: String,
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
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primary,
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeamOverviewCard(
    overview: TeamOverview,
    onTeamClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMatchClick: (String) -> Unit
) {
    val extended = LocalChlhlColors.current
    val team = overview.team
    val standing = overview.standing

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTeamClick)
            .testTag("team_card_${team.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: Playoff indicator + Logo + Name/Division/Rank + Heart button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (overview.isPlayoffZone) {
                                extended.playoffAccent
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                TeamLogoBadge(
                    teamName = team.name,
                    logoUrl = team.logoUrl,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = team.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val divisionText = buildString {
                            append(team.divisionName.ifBlank { "ЧЛХЛ" })
                            if (overview.rank != null) append(" · #${overview.rank}")
                        }
                        Text(
                            text = divisionText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (overview.isPlayoffZone) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = extended.playoffAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Плей-офф",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.playoffAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("team_favorite_btn_${team.id}")
                ) {
                    Icon(
                        imageVector = if (overview.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (overview.isFavorite) {
                            "Убрать ${team.name} из избранного"
                        } else {
                            "Добавить ${team.name} в избранное"
                        },
                        tint = if (overview.isFavorite) extended.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Team statistics strip
            if (standing != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TeamMetricCell(label = "И", value = overview.gamesPlayed.toString())
                        TeamMetricCell(label = "В", value = overview.totalWins.toString())
                        TeamMetricCell(label = "П", value = overview.totalLosses.toString())
                        TeamMetricCell(label = "Ш", value = "${overview.goalsFor}-${overview.goalsAgainst}")
                        val diffLabel = if (overview.goalDiff > 0) "+${overview.goalDiff}" else overview.goalDiff.toString()
                        TeamMetricCell(label = "+/-", value = diffLabel)
                        TeamMetricCell(label = "% поб.", value = "${overview.winRatePercent}%")
                        TeamMetricCell(label = "О", value = overview.points.toString(), highlighted = true)
                    }
                }
            }

            // Secondary analytics row: Recent form + Goals avg + Roster size
            val hasForm = overview.recentForm.isNotEmpty()
            val hasAvg = overview.gamesPlayed > 0
            val hasRoster = overview.rosterCount > 0
            if (hasForm || hasAvg || hasRoster) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (hasForm) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Форма:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            overview.recentForm.forEach { res ->
                                val bg = when (res) {
                                    "В" -> extended.playoffAccent
                                    "П" -> extended.liveAccent
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = res,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    } else if (hasAvg) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Ср. за игру: %.1f заб. / %.1f проп.",
                                overview.goalsForPerGame,
                                overview.goalsAgainstPerGame
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasForm && hasAvg) {
                            Text(
                                text = String.format(Locale.US, "%.1f/%.1f ш/и", overview.goalsForPerGame, overview.goalsAgainstPerGame),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasRoster) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${overview.rosterCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming or last finished match preview
            val upcoming = overview.upcomingMatch
            val lastFinished = overview.lastFinishedMatch
            if (upcoming != null) {
                HorizontalDivider(color = extended.cardBorder)
                val opponent = if (upcoming.homeTeamId == team.id) upcoming.awayTeamName else upcoming.homeTeamName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onMatchClick(upcoming.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Следующий матч: vs $opponent · ${upcoming.dateLabel} ${upcoming.timeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (lastFinished != null && lastFinished.homeScore != null && lastFinished.awayScore != null) {
                HorizontalDivider(color = extended.cardBorder)
                val opponent = if (lastFinished.homeTeamId == team.id) lastFinished.awayTeamName else lastFinished.homeTeamName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onMatchClick(lastFinished.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SportsHockey,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Последний матч: vs $opponent (${lastFinished.homeScore}:${lastFinished.awayScore})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamMetricCell(
    label: String,
    value: String,
    highlighted: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
