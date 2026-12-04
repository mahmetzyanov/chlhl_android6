package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.FlashscoreDivisionHeader
import com.example.ui.components.FlashscoreMatchRow
import com.example.ui.components.MatchCalendarWidget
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

@OptIn(ExperimentalMaterial3Api::class)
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
    onToggleFavoriteTeam: (String) -> Unit = {},
    onOpenDivisionStandings: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val tabs = MatchTab.entries
    val selectedTabIndex = tabs.indexOf(state.filters.selectedMatchTab).coerceAtLeast(0)
    val divisionGroups = state.groupedFilteredMatchesByDivision
    val collapsedDivisions = remember { mutableStateMapOf<String, Boolean>() }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    val hasActiveFilter = state.filters.selectedMatchDivisionId != null ||
        state.filters.selectedArena != null ||
        state.filters.selectedMatchTeamId != null ||
        state.filters.selectedDateLabel != null ||
        state.filters.matchSearchQuery.isNotBlank() ||
        state.filters.onlyFavoriteTeamsInMatches

    Column(modifier = modifier.fillMaxSize()) {
        // Flashscore iOS-style top status tabs: Все | LIVE | Календарь | Итоги
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            indicator = { tabPositions ->
                if (selectedTabIndex < tabPositions.size) {
                    val activeColor = if (state.filters.selectedMatchTab == MatchTab.LIVE) {
                        extended.liveAccent
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        height = 2.5.dp,
                        color = activeColor
                    )
                }
            },
            divider = { HorizontalDivider(color = extended.cardBorder) }
        ) {
            tabs.forEach { tab ->
                val selected = state.filters.selectedMatchTab == tab
                val isLiveTab = tab == MatchTab.LIVE
                val count = when (tab) {
                    MatchTab.ALL -> state.allMatchesCount
                    MatchTab.LIVE -> state.liveMatchesCount
                    MatchTab.UPCOMING -> state.upcomingMatchesCount
                    MatchTab.PAST -> state.finishedMatchesCount
                }
                Tab(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("match_tab_${tab.name.lowercase()}"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLiveTab && state.liveMatchesCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(extended.liveAccent)
                                )
                            }
                            Text(
                                text = if (isLiveTab && count > 0) {
                                    "${tab.titleRu} ($count)"
                                } else {
                                    tab.titleRu
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    isLiveTab && state.liveMatchesCount > 0 -> extended.liveAccent
                                    selected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                )
            }
        }

        // Compact Flashscore date strip + expandable month grid
        MatchCalendarWidget(
            availableDatesForTab = state.availableDatesForTab,
            matchCountsByDateForTab = state.matchCountsByDateForTab,
            matchCountsByDateAll = state.matchCountsByDateAll,
            selectedDateLabel = state.filters.selectedDateLabel,
            onSelectDate = onSelectDate
        )

        // Collapsible search field
        AnimatedVisibility(
            visible = searchExpanded || state.filters.matchSearchQuery.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    OutlinedTextField(
                        value = state.filters.matchSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Поиск команды, арены или дивизиона…") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    onSearchChange("")
                                    searchExpanded = false
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Закрыть поиск матчей"
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("match_search_input")
                    )
                    HorizontalDivider(color = extended.cardBorder)
                }
            }
        }

        ChlhlPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            testTag = "matches_pull_to_refresh",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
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

                if (state.matches.isNotEmpty()) {
                    item(key = "match_filters") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item(key = "search_toggle") {
                                val active = searchExpanded || state.filters.matchSearchQuery.isNotBlank()
                                FilterChip(
                                    selected = active,
                                    onClick = { searchExpanded = !searchExpanded },
                                    label = { Text("Поиск") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = "Поиск матчей",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("match_search_toggle_btn")
                                )
                            }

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
                                        label = { Text("Мои") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (state.filters.onlyFavoriteTeamsInMatches) {
                                                    Icons.Filled.Star
                                                } else {
                                                    Icons.Outlined.StarOutline
                                                },
                                                contentDescription = null,
                                                tint = if (state.filters.onlyFavoriteTeamsInMatches) {
                                                    extended.awardGold
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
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
                                    label = { Text(division.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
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

                    divisionGroups.isEmpty() -> {
                        item(key = "empty_filtered") {
                            val selectedDate = state.filters.selectedDateLabel
                            val otherTabCount = selectedDate?.let { state.matchCountsByDateAll[it] ?: 0 } ?: 0
                            EmptyDataCard(
                                title = if (selectedDate != null) {
                                    "На $selectedDate матчей нет"
                                } else {
                                    when (state.filters.selectedMatchTab) {
                                        MatchTab.ALL -> "Матчей не найдено"
                                        MatchTab.UPCOMING -> "Предстоящих матчей не найдено"
                                        MatchTab.LIVE -> "Сейчас активных матчей нет"
                                        MatchTab.PAST -> "Завершённых матчей по фильтру нет"
                                    }
                                },
                                description = when {
                                    selectedDate != null && otherTabCount > 0 ->
                                        "В выбранной вкладке матчей на $selectedDate нет, но на эту дату есть игры ($otherTabCount). Переключите вкладку «Все» или выберите другую дату."
                                    hasActiveFilter ->
                                        "Попробуйте выбрать другую дату в календаре или сбросить фильтры по дивизиону, арене и поиску."
                                    state.filters.selectedMatchTab == MatchTab.LIVE ->
                                        "Матчи в прямом эфире появятся здесь автоматически во время игрового дня ЧЛХЛ."
                                    else ->
                                        "Обновите данные, чтобы проверить актуальное расписание на ${state.preferences.siteBaseUrl}."
                                },
                                siteBaseUrl = state.preferences.siteBaseUrl,
                                isRefreshing = state.isRefreshing,
                                onRefreshClick = if (hasActiveFilter) onClearFilters else onRefresh
                            )
                        }
                    }

                    else -> {
                        items(
                            items = divisionGroups,
                            key = { (division, _) -> "div_group_${division.id}" }
                        ) { (division, divMatches) ->
                            val expanded = collapsedDivisions[division.id] != true
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(0.8.dp, extended.cardBorder)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    FlashscoreDivisionHeader(
                                        divisionName = division.name,
                                        matchCount = divMatches.size,
                                        expanded = expanded,
                                        onToggleExpand = {
                                            collapsedDivisions[division.id] = expanded
                                        },
                                        onOpenStandings = { onOpenDivisionStandings(division.id) }
                                    )
                                    AnimatedVisibility(
                                        visible = expanded,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            divMatches.forEach { match ->
                                                HorizontalDivider(
                                                    thickness = 0.75.dp,
                                                    color = extended.cardBorder
                                                )
                                                FlashscoreMatchRow(
                                                    match = match,
                                                    favoriteTeamIds = state.preferences.favoriteTeamIds,
                                                    showDateInTimeColumn = state.filters.selectedDateLabel == null,
                                                    onClick = { onMatchClick(match.id) },
                                                    onToggleFavoriteTeam = onToggleFavoriteTeam,
                                                    onTeamClick = onTeamClick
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
            color = if (match.status == MatchStatus.LIVE) extended.liveAccent.copy(alpha = 0.7f) else extended.cardBorder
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
