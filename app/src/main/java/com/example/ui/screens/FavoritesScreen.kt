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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.HockeyMatch
import com.example.data.model.StandingRow
import com.example.data.model.Team
import com.example.notification.UpcomingMatchFilter
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.FlashscoreMatchRow
import com.example.ui.components.FormBadgeStrip
import com.example.ui.components.SyncErrorBanner
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    onMatchClick: (String) -> Unit,
    onToggleFavoriteTeam: (String) -> Unit,
    onToggleFavoritePlayer: (String) -> Unit,
    onBrowseLeague: () -> Unit,
    onBrowsePlayers: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val hasFavorites = state.favoriteTeams.isNotEmpty() || state.favoritePlayers.isNotEmpty()

    ChlhlPullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        testTag = "favorites_pull_to_refresh",
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("favorites_list"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = extended.liveAccent,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Любимые команды не выбраны",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Отметьте сердечком любимые команды в турнирной таблице ЧЛХЛ, чтобы отслеживать их позицию, очки, статистику и ближайшие игры на одном экране.",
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
                                    Text("Таблица")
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
                    item(key = "fav_notifications_banner") {
                        val upcomingEnabled = state.preferences.matchNotificationsEnabled
                        val finishedEnabled = state.preferences.finishedMatchNotificationsEnabled
                        val anyEnabled = upcomingEnabled || finishedEnabled
                        val intervalLabel = UpcomingMatchFilter.formatLeadTimeRu(
                            state.preferences.notificationCheckIntervalMinutes
                        )
                        val leadLabel = UpcomingMatchFilter.formatLeadTimeRu(
                            state.preferences.notificationLeadMinutes
                        )
                        val bannerSubtitle = when {
                            upcomingEnabled && finishedEnabled ->
                                "До старта (за $leadLabel) и итоговый счёт · каждые $intervalLabel"
                            upcomingEnabled ->
                                "За $leadLabel до старта · проверка каждые $intervalLabel"
                            finishedEnabled ->
                                "Итоговый счёт после завершения · проверка каждые $intervalLabel"
                            else ->
                                "Включите уведомления, чтобы не пропустить игры и итоги любимых команд"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("favorites_notifications_banner"),
                            shape = MaterialTheme.shapes.medium,
                            color = if (anyEnabled) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(1.dp, extended.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (anyEnabled) {
                                        Icons.Filled.NotificationsActive
                                    } else {
                                        Icons.Outlined.NotificationsNone
                                    },
                                    contentDescription = null,
                                    tint = if (anyEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (anyEnabled) {
                                            "Push-уведомления включены"
                                        } else {
                                            "Push-уведомления о матчах выключены"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = bannerSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("favorites_notifications_settings_btn")
                                ) {
                                    Text(if (anyEnabled) "Настроить" else "Включить")
                                }
                            }
                        }
                    }

                    item(key = "fav_teams_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Отслеживаемые команды (${state.favoriteTeams.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Позиция и статистика из турнирной таблицы",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onBrowseLeague,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("favorites_add_from_standings_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TableChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Таблица")
                            }
                        }
                    }

                    items(state.favoriteTeams, key = { "fav_team_${it.id}" }) { team ->
                        val standing = state.standingForTeam(team.id)
                        val form = state.recentFormForTeam(team.id)
                        val nextMatch = state.favoriteUpcomingMatches.firstOrNull {
                            it.homeTeamId == team.id || it.awayTeamId == team.id
                        }
                        FavoriteTeamTrackingCard(
                            team = team,
                            standing = standing,
                            recentForm = form,
                            nextMatch = nextMatch,
                            onTeamClick = { onTeamClick(team.id) },
                            onToggleFavorite = { onToggleFavoriteTeam(team.id) },
                            onNextMatchClick = nextMatch?.let { m -> { onMatchClick(m.id) } },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                if (state.favoriteUpcomingMatches.isNotEmpty()) {
                    item(key = "fav_upcoming_group") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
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
                                        text = "БЛИЖАЙШИЕ МАТЧИ МОИХ КОМАНД",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                state.favoriteUpcomingMatches.take(10).forEach { match ->
                                    HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                    FlashscoreMatchRow(
                                        match = match,
                                        favoriteTeamIds = state.favoriteTeamIds,
                                        showDateInTimeColumn = true,
                                        onClick = { onMatchClick(match.id) },
                                        onToggleFavoriteTeam = onToggleFavoriteTeam,
                                        onTeamClick = onTeamClick
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.favoritePastMatches.isNotEmpty()) {
                    item(key = "fav_past_group") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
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
                                        text = "ПРОШЕДШИЕ МАТЧИ МОИХ КОМАНД",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                state.favoritePastMatches.take(5).forEach { match ->
                                    HorizontalDivider(thickness = 0.75.dp, color = extended.cardBorder)
                                    FlashscoreMatchRow(
                                        match = match,
                                        favoriteTeamIds = state.favoriteTeamIds,
                                        showDateInTimeColumn = true,
                                        onClick = { onMatchClick(match.id) },
                                        onToggleFavoriteTeam = onToggleFavoriteTeam,
                                        onTeamClick = onTeamClick
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.favoritePlayers.isNotEmpty()) {
                    item(key = "fav_players_header") {
                        Text(
                            text = "Мои игроки",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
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

@Composable
private fun FavoriteTeamTrackingCard(
    team: Team,
    standing: StandingRow?,
    recentForm: List<String>,
    nextMatch: HockeyMatch?,
    onTeamClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onNextMatchClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onTeamClick)
            .testTag("favorite_team_card_${team.id}"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (standing?.isPlayoffZone == true) {
                                extended.playoffAccent
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                TeamLogoBadge(
                    teamName = team.name,
                    logoUrl = team.logoUrl,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = team.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val subtitle = team.divisionName.ifBlank { "ЧЛХЛ" }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (standing?.isPlayoffZone == true) {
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
                        .testTag("favorite_team_remove_btn_${team.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Убрать ${team.name} из избранного",
                        tint = extended.liveAccent
                    )
                }
            }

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
                        TrackingStatColumn(label = "Место", value = "#${standing.rank}", highlighted = false)
                        TrackingStatColumn(label = "И", value = standing.gamesPlayed.toString(), highlighted = false)
                        TrackingStatColumn(label = "В", value = (standing.wins + standing.overtimeWins).toString(), highlighted = false)
                        TrackingStatColumn(label = "П", value = (standing.losses + standing.overtimeLosses).toString(), highlighted = false)
                        TrackingStatColumn(label = "Ш", value = "${standing.goalsFor}-${standing.goalsAgainst}", highlighted = false)
                        val diffLabel = if (standing.goalDiff > 0) "+${standing.goalDiff}" else standing.goalDiff.toString()
                        TrackingStatColumn(label = "+/-", value = diffLabel, highlighted = false)
                        TrackingStatColumn(label = "Очки", value = standing.points.toString(), highlighted = true)
                    }
                }
            } else {
                Text(
                    text = "Обновите турнирную таблицу, чтобы загрузить текущие очки и позицию команды.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (recentForm.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Последние игры:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormBadgeStrip(form = recentForm, badgeSize = 18.dp)
                }
            }

            if (nextMatch != null && onNextMatchClick != null) {
                HorizontalDivider(color = extended.cardBorder)
                val opponentName = if (nextMatch.homeTeamId == team.id) {
                    nextMatch.awayTeamName
                } else {
                    nextMatch.homeTeamName
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onNextMatchClick)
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
                        text = "Следующий матч: vs $opponentName · ${nextMatch.dateLabel} ${nextMatch.timeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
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
private fun TrackingStatColumn(
    label: String,
    value: String,
    highlighted: Boolean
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
