package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SportsHockey
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchEvent
import com.example.data.model.MatchEventType
import com.example.data.model.MatchStatus
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.MatchStatusChip
import com.example.ui.components.ScrollableEmptyContainer
import com.example.ui.components.TeamLogoBadge
import com.example.ui.components.openArenaOnMap
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularScoreStyle
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimeStyle

@Composable
fun MatchDetailScreen(
    match: HockeyMatch?,
    isRefreshing: Boolean = false,
    onBackClick: () -> Unit,
    onRefreshDetail: (HockeyMatch) -> Unit,
    onTeamClick: (String) -> Unit,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalChlhlColors.current

    LaunchedEffect(match?.id) {
        if (match != null) {
            onRefreshDetail(match)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopAppBar(
                title = "Протокол матча",
                subtitle = match?.divisionName,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        ChlhlPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { match?.let(onRefreshDetail) },
            testTag = "match_detail_pull_to_refresh",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (match == null) {
                ScrollableEmptyContainer(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Матч не найден в локальном кэше",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("match_detail_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
            item(key = "scoreboard") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_arena_hero_1795983292234),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xCC0B111A),
                                            Color(0xE60B111A)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MatchStatusChip(status = match.status)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onTeamClick(match.homeTeamId) }
                                        .testTag("match_home_team_button"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TeamLogoBadge(
                                        teamName = match.homeTeamName,
                                        logoUrl = match.homeTeamLogoUrl,
                                        size = 54.dp
                                    )
                                    Text(
                                        text = match.homeTeamName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(
                                    modifier = Modifier.width(104.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val scoreText = if (match.homeScore != null && match.awayScore != null) {
                                        "${match.homeScore} : ${match.awayScore}"
                                    } else {
                                        match.timeLabel
                                    }
                                    Text(
                                        text = scoreText,
                                        style = TabularScoreStyle.copy(fontSize = 30.sp),
                                        color = if (match.status == MatchStatus.LIVE) extended.liveAccent else Color.White
                                    )
                                    Text(
                                        text = match.dateLabel,
                                        style = TabularTimeStyle.copy(fontSize = 12.sp),
                                        color = Color(0xFFCBD5E1)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onTeamClick(match.awayTeamId) }
                                        .testTag("match_away_team_button"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TeamLogoBadge(
                                        teamName = match.awayTeamName,
                                        logoUrl = match.awayTeamLogoUrl,
                                        size = 54.dp
                                    )
                                    Text(
                                        text = match.awayTeamName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (match.periodScores.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    match.periodScores.forEach { period ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "${period.label}: ${period.homeGoals}-${period.awayGoals}",
                                                style = TabularStatStyle,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "venue") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Место и время проведения",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${match.dateLabel} · начало в ${match.timeLabel} (Челябинск)",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = match.arenaName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                if (match.arenaAddress.isNotBlank()) {
                                    Text(
                                        text = match.arenaAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { openArenaOnMap(context, match.arenaName, match.arenaAddress) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_arena_map_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Map,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_open_map))
                        }
                    }
                }
            }

            item(key = "protocol_header") {
                Text(
                    text = "Хронология и протокол",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (match.events.isEmpty()) {
                item(key = "no_events") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, extended.cardBorder)
                    ) {
                        Text(
                            text = "События протокола (голы, передачи, удаления) появятся после публикации протокола на сайте www.chlhl.ru.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(match.events) { event ->
                    MatchEventRow(
                        event = event,
                        onPlayerClick = { event.primaryPlayerId?.let(onPlayerClick) }
                    )
                }
            }
        }
            }
        }
    }
}

@Composable
private fun MatchEventRow(
    event: MatchEvent,
    onPlayerClick: () -> Unit
) {
    val extended = LocalChlhlColors.current
    val isPenalty = event.type == MatchEventType.PENALTY

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = event.primaryPlayerId != null, onClick = onPlayerClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(52.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = event.time,
                    style = TabularTimeStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = event.period,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Icon(
                imageVector = if (isPenalty) Icons.Outlined.WarningAmber else Icons.Outlined.SportsHockey,
                contentDescription = if (isPenalty) "Удаление" else "Гол",
                tint = if (isPenalty) extended.awardGold else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.primaryPlayerName,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (event.strengthTag.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = event.strengthTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isPenalty && event.penaltyMinutes != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${event.penaltyMinutes} мин",
                            style = TabularStatStyle,
                            color = extended.awardGold
                        )
                    }
                }
                if (event.assistPlayerNames.isNotEmpty()) {
                    Text(
                        text = "Передачи: ${event.assistPlayerNames.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (event.description.isNotBlank()) {
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (event.teamName.isNotBlank()) {
                    Text(
                        text = event.teamName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
