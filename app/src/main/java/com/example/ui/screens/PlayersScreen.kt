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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.Player
import com.example.data.model.PlayerPosition
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.EmptyDataCard
import com.example.ui.components.PositionBadge
import com.example.ui.components.ShimmerListSkeleton
import com.example.ui.components.SyncErrorBanner
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayersScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectDivision: (String?) -> Unit,
    onSelectPosition: (PlayerPosition?) -> Unit,
    onSelectTeam: (String?) -> Unit,
    onToggleFavoritePlayer: (String) -> Unit,
    onRefresh: () -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val players = state.filteredPlayers

    ChlhlPullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        testTag = "players_pull_to_refresh",
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("players_list"),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "error_banner") {
                SyncErrorBanner(
                    syncState = state.syncState,
                    lastSyncMillis = state.preferences.lastSyncMillis,
                    onRetry = onRefresh
                )
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = state.filters.playerSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Поиск по ФИО, команде или номеру") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (state.filters.playerSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Очистить поиск"
                                )
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("player_search_input")
                )
            }

            if (state.divisions.isNotEmpty()) {
                item(key = "division_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "players_div_all") {
                            FilterChip(
                                selected = state.filters.selectedPlayerDivisionId == null,
                                onClick = { onSelectDivision(null) },
                                label = { Text("Все дивизионы") },
                                modifier = Modifier.testTag("players_division_all")
                            )
                        }
                        items(state.divisions, key = { "p_div_${it.id}" }) { division ->
                            val selected = state.filters.selectedPlayerDivisionId == division.id
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDivision(if (selected) null else division.id) },
                                label = { Text(division.name) },
                                modifier = Modifier.testTag("players_division_${division.id}")
                            )
                        }
                    }
                }
            }

            item(key = "position_filters") {
                val positions = listOf(PlayerPosition.FORWARD, PlayerPosition.DEFENSEMAN, PlayerPosition.GOALIE)
                val visibleTeams = state.teams.filter { team ->
                    state.filters.selectedPlayerDivisionId == null ||
                        team.divisionId == state.filters.selectedPlayerDivisionId
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(positions, key = { it.name }) { position ->
                        val selected = state.filters.selectedPlayerPosition == position
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPosition(if (selected) null else position) },
                            label = { Text(position.displayNameRu) },
                            modifier = Modifier.testTag("pos_filter_${position.name.lowercase()}")
                        )
                    }
                    items(visibleTeams.take(20), key = { "team_${it.id}" }) { team ->
                        val selected = state.filters.selectedPlayerTeamId == team.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTeam(if (selected) null else team.id) },
                            label = { Text(team.name) }
                        )
                    }
                }
            }

            when {
                state.isRefreshing && !state.hasAnyData -> {
                    item(key = "skeleton") {
                        ShimmerListSkeleton(count = 5)
                    }
                }

                !state.hasAnyData -> {
                    item(key = "empty_players") {
                        EmptyDataCard(
                            title = "База игроков ЧЛХЛ",
                            description = "Профили хоккеистов, история команд, антропометрия и статистика загружаются с ${state.preferences.siteBaseUrl}.",
                            siteBaseUrl = state.preferences.siteBaseUrl,
                            isRefreshing = state.isRefreshing,
                            onRefreshClick = onRefresh
                        )
                    }
                }

                players.isEmpty() -> {
                    item(key = "empty_search") {
                        EmptyDataCard(
                            title = "Игроки не найдены",
                            description = "По текущему поисковому запросу или фильтрам нет совпадений.",
                            siteBaseUrl = state.preferences.siteBaseUrl,
                            isRefreshing = state.isRefreshing,
                            onRefreshClick = {
                                onSearchChange("")
                                onSelectDivision(null)
                                onSelectPosition(null)
                                onSelectTeam(null)
                            }
                        )
                    }
                }

                else -> {
                    items(players, key = { it.id }) { player ->
                        PlayerListCard(
                            player = player,
                            isFavorite = player.id in state.preferences.favoritePlayerIds,
                            onToggleFavorite = { onToggleFavoritePlayer(player.id) },
                            onClick = { onPlayerClick(player.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerListCard(
    player: Player,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("player_card_${player.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerAvatar(
                    fullName = player.fullName,
                    photoUrl = player.photoUrl,
                    jerseyNumber = player.jerseyNumber,
                    sizeDp = 46
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = player.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PositionBadge(position = player.position)
                    }
                    Text(
                        text = buildString {
                            append(player.currentTeamName)
                            if (player.divisionName.isNotBlank() && player.divisionName != "ЧЛХЛ") {
                                append(" · ${player.divisionName}")
                            }
                            if (player.jerseyNumber != null) append(" · #${player.jerseyNumber}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fav_player_btn_${player.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) {
                            stringResource(R.string.action_remove_favorite)
                        } else {
                            stringResource(R.string.action_add_favorite)
                        },
                        tint = if (isFavorite) extended.awardGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactStatMetric("И", player.gamesPlayed.toString())
                CompactStatMetric("Г", player.goals.toString())
                CompactStatMetric("П", player.assists.toString())
                CompactStatMetric("О", player.points.toString(), highlighted = true)
                CompactStatMetric("ШТР", player.penaltyMinutes.toString())
            }
        }
    }
}

@Composable
fun PlayerAvatar(
    fullName: String,
    photoUrl: String?,
    jerseyNumber: Int?,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val badgeText = jerseyNumber?.let { "#$it" } ?: fullName.firstOrNull()?.uppercase() ?: "И"
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = "Фото $fullName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    Text(
                        text = badgeText,
                        style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            )
        } else {
            Text(
                text = badgeText,
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun CompactStatMetric(label: String, value: String, highlighted: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
