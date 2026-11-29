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
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onMatchClick: (String) -> Unit,
    onToggleFavoritePlayer: (String) -> Unit,
    onBrowseLeague: () -> Unit,
    onBrowsePlayers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val hasFavorites = state.favoriteTeams.isNotEmpty() || state.favoritePlayers.isNotEmpty()

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("favorites_list"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "error_banner") {
                SyncErrorBanner(
                    syncState = state.syncState,
                    lastSyncMillis = state.preferences.lastSyncMillis,
                    onRetry = onRefresh
                )
            }

            if (!hasFavorites) {
                item(key = "empty_favorites") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, extended.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = extended.awardGold,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Избранное пока пусто",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Отметьте звёздочкой любимые команды и игроков ЧЛХЛ, чтобы видеть их ближайшие матчи, результаты и статистику на одном экране.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBrowseLeague,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("favorites_browse_league_btn")
                                ) {
                                    Text("Команды")
                                }
                                OutlinedButton(
                                    onClick = onBrowsePlayers,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("favorites_browse_players_btn")
                                ) {
                                    Text("Игроки")
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.favoriteTeams.isNotEmpty()) {
                    item(key = "fav_teams_header") {
                        Text(
                            text = "Мои команды",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    item(key = "fav_teams_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.favoriteTeams, key = { it.id }) { team ->
                                Card(
                                    modifier = Modifier
                                        .width(156.dp)
                                        .clickable { onTeamClick(team.id) },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, extended.cardBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TeamLogoBadge(teamName = team.name, logoUrl = team.logoUrl, size = 40.dp)
                                        Text(
                                            text = team.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = team.rank?.let { "$it место · ${team.points ?: 0} очк." } ?: team.divisionName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.favoriteUpcomingMatches.isNotEmpty()) {
                    item(key = "fav_upcoming_header") {
                        Text(
                            text = "Ближайшие матчи моих команд",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        )
                    }
                    items(state.favoriteUpcomingMatches.take(10), key = { "up_${it.id}" }) { match ->
                        MatchCard(
                            match = match,
                            onClick = { onMatchClick(match.id) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                if (state.favoritePastMatches.isNotEmpty()) {
                    item(key = "fav_past_header") {
                        Text(
                            text = "Прошедшие матчи моих команд",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        )
                    }
                    items(state.favoritePastMatches.take(5), key = { "past_${it.id}" }) { match ->
                        MatchCard(
                            match = match,
                            onClick = { onMatchClick(match.id) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                if (state.favoritePlayers.isNotEmpty()) {
                    item(key = "fav_players_header") {
                        Text(
                            text = "Мои игроки",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        )
                    }
                    items(state.favoritePlayers, key = { "fav_p_${it.id}" }) { player ->
                        PlayerListCard(
                            player = player,
                            isFavorite = true,
                            onToggleFavorite = { onToggleFavoritePlayer(player.id) },
                            onClick = { onPlayerClick(player.id) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
