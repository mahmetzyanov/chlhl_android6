package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Player
import com.example.data.model.PlayerPosition
import com.example.ui.components.ChlhlPullToRefreshBox
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.PositionBadge
import com.example.ui.components.ScrollableEmptyContainer
import com.example.ui.components.StatPill
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import java.util.Locale

@Composable
fun PlayerDetailScreen(
    player: Player?,
    isFavorite: Boolean,
    isRefreshing: Boolean = false,
    onBackClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRefreshDetail: (Player) -> Unit,
    onTeamClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current

    LaunchedEffect(player?.id) {
        if (player != null) {
            onRefreshDetail(player)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopAppBar(
                title = player?.fullName ?: "Карточка игрока",
                subtitle = player?.currentTeamName,
                onBackClick = onBackClick,
                actions = {
                    if (player != null) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_detail_favorite_btn")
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
                }
            )
        }
    ) { innerPadding ->
        ChlhlPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { player?.let(onRefreshDetail) },
            testTag = "player_detail_pull_to_refresh",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (player == null) {
                ScrollableEmptyContainer(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Профиль игрока не найден в кэше",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("player_detail_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
            item(key = "header") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatar(
                            fullName = player.fullName,
                            photoUrl = player.photoUrl,
                            jerseyNumber = player.jerseyNumber,
                            sizeDp = 72
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = player.fullName,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PositionBadge(position = player.position)
                                if (player.jerseyNumber != null) {
                                    Text(
                                        text = "#${player.jerseyNumber}",
                                        style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { onTeamClick(player.currentTeamId) }
                                    .padding(vertical = 2.dp)
                                    .testTag("player_team_link")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = player.currentTeamName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "stats") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Сводная статистика",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatPill("Игры", player.gamesPlayed.toString(), modifier = Modifier.weight(1f))
                            StatPill("Голы", player.goals.toString(), modifier = Modifier.weight(1f))
                            StatPill("Передачи", player.assists.toString(), modifier = Modifier.weight(1f))
                            StatPill("Очки", player.points.toString(), highlighted = true, modifier = Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatPill("Штраф (мин)", player.penaltyMinutes.toString(), modifier = Modifier.weight(1f))
                            val pm = player.plusMinus?.let { if (it > 0) "+$it" else "$it" } ?: "—"
                            StatPill("+/-", pm, modifier = Modifier.weight(1f))
                            val ppg = String.format(Locale.US, "%.2f", player.pointsPerGame)
                            StatPill("О/И", ppg, modifier = Modifier.weight(1f))
                        }

                        if (player.position == PlayerPosition.GOALIE ||
                            player.savePercentage != null ||
                            player.goalsAgainstAvg != null
                        ) {
                            HorizontalDivider(color = extended.cardBorder)
                            Text(
                                text = "Вратарские показатели",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPill("ПШ", player.goalsAgainst?.toString() ?: "—", modifier = Modifier.weight(1f))
                                StatPill(
                                    "КН",
                                    player.goalsAgainstAvg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill(
                                    "%ОБ",
                                    player.savePercentage?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                                    highlighted = true,
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill("Сухие", player.shutouts?.toString() ?: "—", modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item(key = "biometrics") {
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
                            text = "Антропометрия и профиль",
                            style = MaterialTheme.typography.titleMedium
                        )
                        BiometricRow(
                            leftLabel = "Амплуа",
                            leftValue = player.position.displayNameRu,
                            rightLabel = "Игровой номер",
                            rightValue = player.jerseyNumber?.let { "#$it" } ?: "—"
                        )
                        HorizontalDivider(color = extended.cardBorder)
                        BiometricRow(
                            leftLabel = "Рост",
                            leftValue = player.heightCm?.let { "$it см" } ?: "—",
                            rightLabel = "Вес",
                            rightValue = player.weightKg?.let { "$it кг" } ?: "—"
                        )
                        HorizontalDivider(color = extended.cardBorder)
                        BiometricRow(
                            leftLabel = "Хват клюшки",
                            leftValue = player.stickHand.displayNameRu,
                            rightLabel = "Дата рождения",
                            rightValue = buildString {
                                append(player.birthDate ?: "—")
                                if (player.age != null) append(" (${player.age})")
                            }
                        )
                        if (!player.sportStatus.isNullOrBlank()) {
                            HorizontalDivider(color = extended.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Спортивный статус",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = player.sportStatus,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            item(key = "career") {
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
                            text = "Карьера и история команд",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (player.careerHistory.isEmpty()) {
                            Text(
                                text = "Текущая команда: ${player.currentTeamName}. Данные за предыдущие сезоны отображаются, если они опубликованы на www.chlhl.ru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            player.careerHistory.forEachIndexed { idx, entry ->
                                if (idx > 0) HorizontalDivider(color = extended.cardBorder)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !entry.teamId.isNullOrBlank()) {
                                            entry.teamId?.let(onTeamClick)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.teamName,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = listOf(entry.season, entry.divisionName)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                                .ifBlank { "Сезон" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "И:${entry.gamesPlayed}  ${entry.goals}+${entry.assists}=${entry.points}  Ш:${entry.penaltyMinutes}",
                                        style = TabularStatStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "achievements") {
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
                            text = "Достижения и награды",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (player.achievements.isEmpty()) {
                            Text(
                                text = "Индивидуальные и командные награды появятся после публикации на странице игрока на www.chlhl.ru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            player.achievements.forEach { achievement ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.EmojiEvents,
                                            contentDescription = null,
                                            tint = extended.awardGold,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = achievement.title,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            val subtitle = listOf(achievement.season, achievement.detail)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                            if (subtitle.isNotBlank()) {
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

            if (player.recentGames.isNotEmpty()) {
                item(key = "recent_games_header") {
                    Text(
                        text = "Последние матчи игрока",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(player.recentGames) { log ->
                    Card(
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = log.opponentName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = log.dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Г:${log.goals}  П:${log.assists}  ШТР:${log.penaltyMinutes}",
                                style = TabularStatStyle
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

@Composable
private fun BiometricRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = leftValue,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = rightValue,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
