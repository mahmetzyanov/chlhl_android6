package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HockeyMatch
import com.example.data.model.MatchStatus
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimeStyle

/**
 * Flashscore-style W/D/L rounded-square form indicators.
 */
@Composable
fun FormBadgeStrip(
    form: List<String>,
    badgeSize: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        form.take(5).forEach { res ->
            val normalized = res.trim().uppercase()
            val bg = when (normalized) {
                "В", "W" -> extended.winGreen
                "П", "L" -> extended.lossRed
                else -> extended.drawAmber
            }
            val letter = when (normalized) {
                "W" -> "В"
                "L" -> "П"
                "D" -> "Н"
                else -> normalized.take(1).ifBlank { "–" }
            }
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Flashscore-style competition/division header bar above grouped matches.
 */
@Composable
fun FlashscoreDivisionHeader(
    divisionName: String,
    matchCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenStandings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(extended.sectionHeaderBg)
            .clickable(onClick = onToggleExpand)
            .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ЧЕЛЯБИНСК · ${divisionName.uppercase()}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.35.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onOpenStandings != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenStandings)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Таблица",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Открыть таблицу дивизиона $divisionName",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
        ) {
            Text(
                text = matchCount.toString(),
                style = TabularStatStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Свернуть дивизион" else "Развернуть дивизион",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Compact Flashscore iOS match row:
 * [Status/Time] | [Home Logo+Name / Away Logo+Name + Arena] | [Home Score / Away Score] | [Star]
 */
@Composable
fun FlashscoreMatchRow(
    match: HockeyMatch,
    favoriteTeamIds: Set<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDateInTimeColumn: Boolean = true,
    onToggleFavoriteTeam: ((teamId: String) -> Unit)? = null,
    onTeamClick: ((teamId: String) -> Unit)? = null
) {
    val extended = LocalChlhlColors.current
    val isLive = match.status == MatchStatus.LIVE
    val isFinished = match.status == MatchStatus.FINISHED
    val showScore = isLive || (isFinished && match.homeScore != null && match.awayScore != null)
    val homeWon = isFinished && match.homeScore != null && match.awayScore != null && match.homeScore > match.awayScore
    val awayWon = isFinished && match.homeScore != null && match.awayScore != null && match.awayScore > match.homeScore

    val homeFav = match.homeTeamId in favoriteTeamIds
    val awayFav = match.awayTeamId in favoriteTeamIds
    val anyFav = homeFav || awayFav

    var showFavMenu by remember { mutableStateOf(false) }

    val pulseAlpha = if (isLive) {
        val transition = rememberInfiniteTransition(label = "live_dot")
        val anim by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_dot_alpha"
        )
        anim
    } else {
        1f
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick)
            .background(
                if (isLive) extended.liveAccent.copy(alpha = 0.045f) else Color.Transparent
            )
            .testTag("match_card_${match.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Flashscore LIVE / Favorite rail indicator
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(
                    when {
                        isLive -> extended.liveAccent
                        anyFav -> extended.awardGold
                        else -> Color.Transparent
                    }
                )
        )

        // Time / Status Column (58.dp)
        Column(
            modifier = Modifier
                .width(56.dp)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (match.status) {
                MatchStatus.LIVE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(extended.liveAccent)
                        )
                        Text(
                            text = "LIVE",
                            style = TabularStatStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                            color = extended.liveAccent
                        )
                    }
                    if (match.periodScores.isNotEmpty()) {
                        Text(
                            text = "${match.periodScores.size}П",
                            style = TabularTimeStyle.copy(fontSize = 10.sp),
                            color = extended.liveAccent
                        )
                    }
                }

                MatchStatus.FINISHED -> {
                    Text(
                        text = "Заверш.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (showDateInTimeColumn) {
                        Text(
                            text = shortDateLabel(match.dateLabel),
                            style = TabularTimeStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }

                MatchStatus.POSTPONED -> {
                    Text(
                        text = "Перенос",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = extended.awardGold,
                        maxLines = 1
                    )
                    if (showDateInTimeColumn) {
                        Text(
                            text = shortDateLabel(match.dateLabel),
                            style = TabularTimeStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }

                MatchStatus.UPCOMING -> {
                    Text(
                        text = match.timeLabel,
                        style = TabularTimeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (showDateInTimeColumn) {
                        Text(
                            text = shortDateLabel(match.dateLabel),
                            style = TabularTimeStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Hairline separator between time and teams
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .fillMaxHeight()
                .padding(vertical = 8.dp)
                .background(extended.cardBorder)
        )

        Spacer(modifier = Modifier.width(8.dp))

        // Teams + optional compact arena/periods caption
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FlashscoreTeamLine(
                teamName = match.homeTeamName,
                logoUrl = match.homeTeamLogoUrl,
                isWinner = homeWon,
                isLoser = awayWon,
                isFavorite = homeFav,
                onClick = onTeamClick?.let { cb -> { cb(match.homeTeamId) } }
            )
            FlashscoreTeamLine(
                teamName = match.awayTeamName,
                logoUrl = match.awayTeamLogoUrl,
                isWinner = awayWon,
                isLoser = homeWon,
                isFavorite = awayFav,
                onClick = onTeamClick?.let { cb -> { cb(match.awayTeamId) } }
            )
            val hasArena = match.arenaName.isNotBlank() && match.arenaName != "Арена уточняется"
            if (hasArena || match.periodScores.isNotEmpty()) {
                val periodsText = if (match.periodScores.isNotEmpty()) {
                    match.periodScores.joinToString(" ") { "${it.homeGoals}:${it.awayGoals}" }
                } else {
                    ""
                }
                val caption = buildString {
                    if (periodsText.isNotBlank()) {
                        append("($periodsText)")
                    }
                    if (hasArena) {
                        if (isNotEmpty()) append(" · ")
                        append(match.arenaName)
                    }
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Stacked Home & Away Scores
        Column(
            modifier = Modifier
                .width(34.dp)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val homeScoreText = if (showScore) (match.homeScore ?: 0).toString() else "–"
            val awayScoreText = if (showScore) (match.awayScore ?: 0).toString() else "–"
            Text(
                text = homeScoreText,
                style = TabularStatStyle.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isLive || homeWon) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                color = when {
                    isLive -> extended.liveAccent
                    homeWon -> MaterialTheme.colorScheme.onSurface
                    awayWon -> MaterialTheme.colorScheme.onSurfaceVariant
                    showScore -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                textAlign = TextAlign.Center
            )
            Text(
                text = awayScoreText,
                style = TabularStatStyle.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isLive || awayWon) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                color = when {
                    isLive -> extended.liveAccent
                    awayWon -> MaterialTheme.colorScheme.onSurface
                    homeWon -> MaterialTheme.colorScheme.onSurfaceVariant
                    showScore -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                textAlign = TextAlign.Center
            )
        }

        // Flashscore Favorite Star Button (48.dp touch target)
        if (onToggleFavoriteTeam != null) {
            Box {
                IconButton(
                    onClick = { showFavMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("match_star_btn_${match.id}")
                ) {
                    Icon(
                        imageVector = if (anyFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (anyFav) "В избранном" else "Отслеживать команду",
                        tint = if (anyFav) extended.awardGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showFavMenu,
                    onDismissRequest = { showFavMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (homeFav) "Убрать ${match.homeTeamName}" else "Отслеживать ${match.homeTeamName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (homeFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = if (homeFav) extended.awardGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showFavMenu = false
                            onToggleFavoriteTeam(match.homeTeamId)
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (awayFav) "Убрать ${match.awayTeamName}" else "Отслеживать ${match.awayTeamName}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (awayFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = if (awayFav) extended.awardGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showFavMenu = false
                            onToggleFavoriteTeam(match.awayTeamId)
                        }
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.width(10.dp))
        }
    }
}

@Composable
private fun FlashscoreTeamLine(
    teamName: String,
    logoUrl: String?,
    isWinner: Boolean,
    isLoser: Boolean,
    isFavorite: Boolean,
    onClick: (() -> Unit)? = null
) {
    val extended = LocalChlhlColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamLogoBadge(
            teamName = teamName,
            logoUrl = logoUrl,
            size = 20.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = teamName,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = when {
                    isWinner || isFavorite -> FontWeight.Bold
                    isLoser -> FontWeight.Normal
                    else -> FontWeight.SemiBold
                }
            ),
            color = if (isLoser) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isFavorite) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = extended.awardGold,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

private fun shortDateLabel(dateLabel: String): String {
    val parts = dateLabel.trim().split(".")
    return if (parts.size >= 2) "${parts[0]}.${parts[1]}" else dateLabel
}
