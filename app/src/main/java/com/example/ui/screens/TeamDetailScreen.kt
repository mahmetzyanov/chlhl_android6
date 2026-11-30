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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.data.model.Player
import com.example.data.model.PlayerPosition
import com.example.data.model.StandingRow
import com.example.data.model.Team
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.ScrollableEmptyContainer
import com.example.ui.components.TeamLogoBadge
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle

@Composable
fun TeamDetailScreen(
    team: Team?,
    standing: StandingRow?,
    roster: List<Player>,
    matches: List<HockeyMatch>,
    isFavorite: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBackClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayerClick: (String) -> Unit,
    onMatchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabTitles = listOf("Состав", "Календарь", "Результаты")

    val upcoming = matches.filter { it.status != MatchStatus.FINISHED }.sortedBy { it.startEpochMillis }
    val results = matches.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.startEpochMillis }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopAppBar(
                title = team?.name ?: "Профиль команды",
                subtitle = team?.divisionName,
                onBackClick = onBackClick,
                actions = {
                    if (team != null) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("team_detail_favorite_btn")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) {
                                    stringResource(R.string.action_remove_favorite)
                                } else {
                                    stringResource(R.string.action_add_favorite)
                                },
                                tint = if (isFavorite) extended.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (team == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Команда не найдена в локальном кэше",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeamLogoBadge(
                            teamName = team.name,
                            logoUrl = team.logoUrl,
                            size = 58.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = team.name, style = MaterialTheme.typography.titleLarge)
                            val rankInfo = buildString {
                                append(team.divisionName)
                                if (team.rank != null) append(" · ${team.rank} место")
                                if (team.points != null) append(" · ${team.points} очк.")
                            }
                            Text(
                                text = rankInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (team.recentForm.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Форма:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    team.recentForm.forEach { result ->
                                        val bg = when (result) {
                                            "В" -> extended.playoffAccent
                                            "П" -> extended.liveAccent
                                            else -> MaterialTheme.colorScheme.outline
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(bg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = result,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (standing != null) {
                        val totalWins = standing.wins + standing.overtimeWins
                        val totalLosses = standing.losses + standing.overtimeLosses
                        val diffText = if (standing.goalDiff > 0) "+${standing.goalDiff}" else standing.goalDiff.toString()
                        val winPct = if (standing.gamesPlayed > 0) (totalWins * 100) / standing.gamesPlayed else 0
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("team_detail_stats_strip")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TeamDetailStatItem("И", standing.gamesPlayed.toString())
                                TeamDetailStatItem("В", totalWins.toString())
                                TeamDetailStatItem("П", totalLosses.toString())
                                TeamDetailStatItem("Ш", "${standing.goalsFor}-${standing.goalsAgainst}")
                                TeamDetailStatItem("+/-", diffText)
                                TeamDetailStatItem("% поб.", "$winPct%")
                                TeamDetailStatItem("О", standing.points.toString(), highlighted = true)
                            }
                        }
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                divider = { HorizontalDivider(color = extended.cardBorder) }
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                        modifier = Modifier.testTag("team_tab_$index")
                    )
                }
            }

            ChlhlPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                testTag = "team_detail_pull_to_refresh",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTab) {
                    0 -> TeamRosterTab(roster = roster, onPlayerClick = onPlayerClick)
                    1 -> TeamMatchesTab(
                        matches = upcoming,
                        emptyText = "Предстоящих матчей команды пока нет.",
                        onMatchClick = onMatchClick
                    )
                    2 -> TeamMatchesTab(
                        matches = results,
                        emptyText = "Прошедших матчей команды пока нет.",
                        onMatchClick = onMatchClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamRosterTab(
    roster: List<Player>,
    onPlayerClick: (String) -> Unit
) {
    val extended = LocalChlhlColors.current
    if (roster.isEmpty()) {
        ScrollableEmptyContainer(
            modifier = Modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Состав команды появится после загрузки данных игроков с www.chlhl.ru.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val grouped = listOf(
        PlayerPosition.GOALIE to "Вратари",
        PlayerPosition.DEFENSEMAN to "Защитники",
        PlayerPosition.FORWARD to "Нападающие",
        PlayerPosition.UNKNOWN to "Состав"
    ).mapNotNull { (pos, title) ->
        val list = roster.filter { it.position == pos }.sortedBy { it.jerseyNumber ?: 99 }
        if (list.isEmpty()) null else title to list
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("team_roster_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        grouped.forEach { (sectionTitle, players) ->
            item(key = "header_$sectionTitle") {
                Text(
                    text = "$sectionTitle (${players.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(players, key = { it.id }) { player ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayerClick(player.id) },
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
                        PlayerAvatar(
                            fullName = player.fullName,
                            photoUrl = player.photoUrl,
                            jerseyNumber = player.jerseyNumber,
                            sizeDp = 40
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = player.fullName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                player.stickHand.displayNameRu.takeIf { it != "—" }?.let { "Хват: $it" },
                                player.heightCm?.let { "$it см" },
                                player.weightKg?.let { "$it кг" }
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "И:${player.gamesPlayed} · ${player.goals}+${player.assists}=${player.points}",
                            style = TabularStatStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamMatchesTab(
    matches: List<HockeyMatch>,
    emptyText: String,
    onMatchClick: (String) -> Unit
) {
    if (matches.isEmpty()) {
        ScrollableEmptyContainer(
            modifier = Modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        items(matches, key = { it.id }) { match ->
            MatchCard(
                match = match,
                onClick = { onMatchClick(match.id) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TeamDetailStatItem(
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
