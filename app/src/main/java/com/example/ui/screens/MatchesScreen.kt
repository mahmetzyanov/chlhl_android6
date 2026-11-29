package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.ui.components.EmptyDataCard
import com.example.ui.components.MatchStatusChip
import com.example.ui.components.ShimmerListSkeleton
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularScoreStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MatchTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
    state: MainUiState,
    onSelectTab: (MatchTab) -> Unit,
    onSelectDivision: (String?) -> Unit,
    onSelectArena: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = MatchTab.entries
    val matches = state.filteredMatches
    val hasActiveFilter = state.filters.selectedMatchDivisionId != null ||
        state.filters.selectedArena != null ||
        state.filters.selectedMatchTeamId != null

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("matches_list"),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "error_banner") {
                SyncErrorBanner(
                    syncState = state.syncState,
                    lastSyncMillis = state.preferences.lastSyncMillis,
                    onRetry = onRefresh
                )
            }

            item(key = "match_tabs") {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val label = if (tab == MatchTab.LIVE && state.liveMatchesCount > 0) {
                            "${tab.titleRu} (${state.liveMatchesCount})"
                        } else {
                            tab.titleRu
                        }
                        SegmentedButton(
                            selected = state.filters.selectedMatchTab == tab,
                            onClick = { onSelectTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            modifier = Modifier.testTag("match_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (state.divisions.isNotEmpty() || state.availableArenas.isNotEmpty()) {
                item(key = "match_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasActiveFilter) {
                            item(key = "clear_filters") {
                                FilterChip(
                                    selected = false,
                                    onClick = onClearFilters,
                                    label = { Text("Сбросить") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Clear,
                                            contentDescription = "Сбросить фильтры",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("clear_match_filters_chip")
                                )
                            }
                        }

                        items(state.divisions, key = { "div_${it.id}" }) { division ->
                            val selected = state.filters.selectedMatchDivisionId == division.id
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDivision(if (selected) null else division.id) },
                                label = { Text(division.name) }
                            )
                        }

                        items(state.availableArenas, key = { "arena_$it" }) { arena ->
                            val selected = state.filters.selectedArena == arena
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectArena(if (selected) null else arena) },
                                label = { Text(arena) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            when {
                state.isRefreshing && !state.hasAnyData -> {
                    item(key = "skeleton") {
                        ShimmerListSkeleton(count = 4)
                    }
                }

                !state.hasAnyData -> {
                    item(key = "empty_initial") {
                        EmptyDataCard(
                            title = "Расписание и результаты матчей",
                            description = "Данные загружаются напрямую с сайта ${state.preferences.siteBaseUrl}. Нажмите «Обновить» или потяните экран вниз для синхронизации.",
                            siteBaseUrl = state.preferences.siteBaseUrl,
                            isRefreshing = state.isRefreshing,
                            onRefreshClick = onRefresh
                        )
                    }
                }

                matches.isEmpty() -> {
                    item(key = "empty_filtered") {
                        EmptyDataCard(
                            title = when (state.filters.selectedMatchTab) {
                                MatchTab.UPCOMING -> "Предстоящих матчей не найдено"
                                MatchTab.LIVE -> "Сейчас активных матчей нет"
                                MatchTab.PAST -> "Прошедших матчей по фильтру нет"
                            },
                            description = if (hasActiveFilter) {
                                "Попробуйте сбросить выбранные фильтры по дивизиону или ледовой арене."
                            } else {
                                "Обновите данные, чтобы проверить актуальное расписание на ${state.preferences.siteBaseUrl}."
                            },
                            siteBaseUrl = state.preferences.siteBaseUrl,
                            isRefreshing = state.isRefreshing,
                            onRefreshClick = if (hasActiveFilter) onClearFilters else onRefresh
                        )
                    }
                }

                else -> {
                    items(matches, key = { it.id }) { match ->
                        MatchCard(
                            match = match,
                            onClick = { onMatchClick(match.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MatchCard(
    match: HockeyMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val showScore = match.status == MatchStatus.LIVE ||
        (match.status == MatchStatus.FINISHED && match.homeScore != null && match.awayScore != null)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("match_card_${match.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (match.status == MatchStatus.LIVE) 1.5.dp else 1.dp,
            color = if (match.status == MatchStatus.LIVE) extended.liveAccent.copy(alpha = 0.65f) else extended.cardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.divisionName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                MatchStatusChip(status = match.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TeamLogoBadge(
                        teamName = match.homeTeamName,
                        logoUrl = match.homeTeamLogoUrl,
                        size = 42.dp
                    )
                    Text(
                        text = match.homeTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.width(88.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showScore) {
                        Text(
                            text = "${match.homeScore ?: 0} : ${match.awayScore ?: 0}",
                            style = TabularScoreStyle,
                            color = if (match.status == MatchStatus.LIVE) extended.liveAccent else MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = match.timeLabel,
                            style = TabularScoreStyle.copy(fontSize = 20.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = match.dateLabel,
                        style = TabularTimeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TeamLogoBadge(
                        teamName = match.awayTeamName,
                        logoUrl = match.awayTeamLogoUrl,
                        size = 42.dp
                    )
                    Text(
                        text = match.awayTeamName,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = extended.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = match.arenaName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (showScore) Icons.Outlined.CalendarToday else Icons.Outlined.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${match.dateLabel}, ${match.timeLabel}",
                        style = TabularTimeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
