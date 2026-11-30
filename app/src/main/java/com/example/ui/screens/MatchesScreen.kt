package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.EmptyDataCard
import com.example.ui.components.MatchStatusChip
import com.example.ui.components.ShimmerListSkeleton
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.components.openArenaOnMap
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularScoreStyle
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.MatchTab

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MatchesScreen(
    state: MainUiState,
    onSelectTab: (MatchTab) -> Unit,
    onSelectDivision: (String?) -> Unit,
    onSelectArena: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleFavoriteTeamsOnly: () -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (String) -> Unit,
    onTeamClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabs = MatchTab.entries
    val groupedMatches = state.groupedFilteredMatches
    val hasActiveFilter = state.filters.selectedMatchDivisionId != null ||
        state.filters.selectedArena != null ||
        state.filters.selectedMatchTeamId != null ||
        state.filters.selectedDateLabel != null ||
        state.filters.matchSearchQuery.isNotBlank() ||
        state.filters.onlyFavoriteTeamsInMatches

    ChlhlPullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        testTag = "matches_pull_to_refresh",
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
                        val count = when (tab) {
                            MatchTab.UPCOMING -> state.upcomingMatchesCount
                            MatchTab.LIVE -> state.liveMatchesCount
                            MatchTab.PAST -> state.finishedMatchesCount
                        }
                        val label = if (count > 0) "${tab.titleRu} ($count)" else tab.titleRu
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

            if (state.matches.isNotEmpty()) {
                item(key = "match_search") {
                    OutlinedTextField(
                        value = state.filters.matchSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Поиск по команде, арене или дивизиону") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (state.filters.matchSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Очистить поиск матчей"
                                    )
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("match_search_input")
                    )
                }
            }

            if (state.availableDatesForTab.size > 1) {
                item(key = "date_calendar_strip") {
                    DateCalendarStrip(
                        dates = state.availableDatesForTab,
                        selectedDateLabel = state.filters.selectedDateLabel,
                        onSelectDate = onSelectDate
                    )
                }
            }

            if (state.divisions.isNotEmpty() || state.availableArenas.isNotEmpty() || state.preferences.favoriteTeamIds.isNotEmpty()) {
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

                        if (state.preferences.favoriteTeamIds.isNotEmpty()) {
                            item(key = "fav_teams_filter") {
                                FilterChip(
                                    selected = state.filters.onlyFavoriteTeamsInMatches,
                                    onClick = onToggleFavoriteTeamsOnly,
                                    label = { Text("Мои команды") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (state.filters.onlyFavoriteTeamsInMatches) {
                                                Icons.Filled.Star
                                            } else {
                                                Icons.Outlined.StarOutline
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("match_favorites_filter_chip")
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
                            description = "Данные загружаются напрямую с сайта ${state.preferences.siteBaseUrl} и сохраняются в локальной базе Room. Нажмите «Обновить» или потяните экран вниз для синхронизации.",
                            siteBaseUrl = state.preferences.siteBaseUrl,
                            isRefreshing = state.isRefreshing,
                            onRefreshClick = onRefresh
                        )
                    }
                }

                groupedMatches.isEmpty() -> {
                    item(key = "empty_filtered") {
                        EmptyDataCard(
                            title = when (state.filters.selectedMatchTab) {
                                MatchTab.UPCOMING -> "Предстоящих матчей не найдено"
                                MatchTab.LIVE -> "Сейчас активных матчей нет"
                                MatchTab.PAST -> "Завершённых матчей по фильтру нет"
                            },
                            description = if (hasActiveFilter) {
                                "Попробуйте сбросить фильтры по дате, дивизиону, арене или поисковому запросу."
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
                    groupedMatches.forEach { (dateLabel, dayMatches) ->
                        stickyHeader(key = "date_header_$dateLabel") {
                            MatchDateSectionHeader(
                                dateLabel = dateLabel,
                                count = dayMatches.size
                            )
                        }
                        items(dayMatches, key = { it.id }) { match ->
                            MatchCard(
                                match = match,
                                favoriteTeamIds = state.preferences.favoriteTeamIds,
                                onClick = { onMatchClick(match.id) },
                                onTeamClick = onTeamClick,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateCalendarStrip(
    dates: List<Pair<String, Int>>,
    selectedDateLabel: String?,
    onSelectDate: (String?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("match_date_strip")
    ) {
        item(key = "all_dates") {
            DatePill(
                label = "Все даты",
                count = dates.sumOf { it.second },
                selected = selectedDateLabel == null,
                onClick = { onSelectDate(null) }
            )
        }
        items(dates, key = { it.first }) { (dateLabel, count) ->
            val shortDate = dateLabel.split(".").take(2).joinToString(".")
            DatePill(
                label = shortDate,
                count = count,
                selected = selectedDateLabel == dateLabel,
                onClick = { onSelectDate(if (selectedDateLabel == dateLabel) null else dateLabel) }
            )
        }
    }
}

@Composable
private fun DatePill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalChlhlColors.current
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.cardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = TabularTimeStyle.copy(fontSize = 13.sp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = count.toString(),
                    style = TabularStatStyle.copy(fontSize = 11.sp),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun MatchDateSectionHeader(
    dateLabel: String,
    count: Int
) {
    val gamesWord = when {
        count % 100 in 11..14 -> "матчей"
        count % 10 == 1 -> "матч"
        count % 10 in 2..4 -> "матча"
        else -> "матчей"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = dateLabel,
                style = TabularTimeStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = "$count $gamesWord",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MatchCard(
    match: HockeyMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteTeamIds: Set<String> = emptySet(),
    onTeamClick: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val extended = LocalChlhlColors.current
    val showScore = match.status == MatchStatus.LIVE ||
        (match.status == MatchStatus.FINISHED && match.homeScore != null && match.awayScore != null)
    val homeWon = match.status == MatchStatus.FINISHED &&
        match.homeScore != null && match.awayScore != null && match.homeScore > match.awayScore
    val awayWon = match.status == MatchStatus.FINISHED &&
        match.homeScore != null && match.awayScore != null && match.awayScore > match.homeScore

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
                TeamSideColumn(
                    teamName = match.homeTeamName,
                    logoUrl = match.homeTeamLogoUrl,
                    isWinner = homeWon,
                    isFavorite = match.homeTeamId in favoriteTeamIds,
                    onClick = onTeamClick?.let { cb -> { cb(match.homeTeamId) } },
                    modifier = Modifier.weight(1f)
                )

                Column(
                    modifier = Modifier.width(96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (showScore) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = (match.homeScore ?: 0).toString(),
                                style = TabularScoreStyle,
                                color = when {
                                    match.status == MatchStatus.LIVE -> extended.liveAccent
                                    homeWon -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = " : ",
                                style = TabularScoreStyle.copy(fontSize = 20.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = (match.awayScore ?: 0).toString(),
                                style = TabularScoreStyle,
                                color = when {
                                    match.status == MatchStatus.LIVE -> extended.liveAccent
                                    awayWon -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    } else {
                        Text(
                            text = match.timeLabel,
                            style = TabularScoreStyle.copy(fontSize = 21.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = match.dateLabel,
                        style = TabularTimeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TeamSideColumn(
                    teamName = match.awayTeamName,
                    logoUrl = match.awayTeamLogoUrl,
                    isWinner = awayWon,
                    isFavorite = match.awayTeamId in favoriteTeamIds,
                    onClick = onTeamClick?.let { cb -> { cb(match.awayTeamId) } },
                    modifier = Modifier.weight(1f)
                )
            }

            if (match.periodScores.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    match.periodScores.forEachIndexed { idx, period ->
                        if (idx > 0) Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "${period.label} ${period.homeGoals}:${period.awayGoals}",
                                style = TabularStatStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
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
                Spacer(modifier = Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = match.timeLabel,
                        style = TabularTimeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (match.arenaName.isNotBlank() && match.arenaName != "Арена уточняется") {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { openArenaOnMap(context, match.arenaName, match.arenaAddress) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Map,
                                contentDescription = "Открыть арену ${match.arenaName} на карте",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamSideColumn(
    teamName: String,
    logoUrl: String?,
    isWinner: Boolean,
    isFavorite: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            TeamLogoBadge(
                teamName = teamName,
                logoUrl = logoUrl,
                size = 44.dp
            )
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Избранная команда",
                    tint = extended.awardGold,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = teamName,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (isWinner) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (isWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
