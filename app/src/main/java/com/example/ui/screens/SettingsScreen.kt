package com.example.ui.screens

import android.os.Build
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode
import com.example.data.repository.CachePolicy
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.ArenaDarkBackground
import com.example.ui.theme.ArenaDarkPrimary
import com.example.ui.theme.IceLightBackground
import com.example.ui.theme.IceLightPrimary
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.viewmodel.ChlhlSyncUiState
import com.example.ui.viewmodel.DataLoadStatus

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    syncState: ChlhlSyncUiState,
    onBackClick: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUseDynamicColorChange: (Boolean) -> Unit,
    onAutoSyncChange: (Boolean) -> Unit,
    onSiteUrlSave: (String) -> Unit,
    onSyncAll: () -> Unit,
    onSyncMatchesOnly: () -> Unit,
    onSyncStandingsOnly: () -> Unit,
    onSyncPlayersOnly: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalChlhlColors.current
    var siteUrlDraft by rememberSaveable(syncState.siteBaseUrl) {
        mutableStateOf(syncState.siteBaseUrl)
    }
    var cacheClearedNote by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopAppBar(
                title = "Настройки",
                subtitle = "ЧЛХЛ · Обновление и оформление",
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "theme_card") {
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
                            text = "Тема оформления",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Переключайте светлую и тёмную тему в реальном времени — выбор автоматически сохраняется в DataStore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModePreviewCard(
                                title = "Системная",
                                icon = Icons.Outlined.BrightnessAuto,
                                previewBackground = IceLightBackground,
                                previewAccent = ArenaDarkBackground,
                                selected = themeMode == ThemeMode.SYSTEM,
                                onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                                tag = "theme_system",
                                modifier = Modifier.weight(1f)
                            )
                            ThemeModePreviewCard(
                                title = "Светлая",
                                icon = Icons.Outlined.LightMode,
                                previewBackground = IceLightBackground,
                                previewAccent = IceLightPrimary,
                                selected = themeMode == ThemeMode.LIGHT,
                                onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                                tag = "theme_light",
                                modifier = Modifier.weight(1f)
                            )
                            ThemeModePreviewCard(
                                title = "Тёмная",
                                icon = Icons.Outlined.DarkMode,
                                previewBackground = ArenaDarkBackground,
                                previewAccent = ArenaDarkPrimary,
                                selected = themeMode == ThemeMode.DARK,
                                onClick = { onThemeModeChange(ThemeMode.DARK) },
                                tag = "theme_dark",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(color = extended.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Динамические цвета (Material You)",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Подстраивать палитру интерфейса под обои устройства (Android 12+).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = useDynamicColor,
                                    onCheckedChange = onUseDynamicColorChange,
                                    modifier = Modifier.testTag("dynamic_color_switch")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sync_card") {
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
                            text = "Обновление данных (Jsoup → Room)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Автообновление раз в час",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Тихая фоновая синхронизация через WorkManager при наличии сети (без push-уведомлений).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = syncState.autoSyncHourly,
                                onCheckedChange = onAutoSyncChange,
                                modifier = Modifier.testTag("auto_sync_switch")
                            )
                        }

                        HorizontalDivider(color = extended.cardBorder)

                        val statusText = when (val status = syncState.loadStatus) {
                            is DataLoadStatus.Loading -> status.stage
                            is DataLoadStatus.Success -> status.summary
                            is DataLoadStatus.Error -> status.message
                            DataLoadStatus.Idle -> if (syncState.lastSyncMillis > 0L) {
                                "Последнее обновление: ${CachePolicy.formatSyncDateTime(syncState.lastSyncMillis)}"
                            } else {
                                "Синхронизация ещё не выполнялась"
                            }
                        }
                        val statusColor = when (syncState.loadStatus) {
                            is DataLoadStatus.Error -> MaterialTheme.colorScheme.error
                            is DataLoadStatus.Success -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )

                        Button(
                            onClick = {
                                cacheClearedNote = false
                                onSyncAll()
                            },
                            enabled = !syncState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_refresh_now_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (syncState.isLoading) "Загрузка…" else "Обновить все данные")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    cacheClearedNote = false
                                    onSyncMatchesOnly()
                                },
                                enabled = !syncState.isLoading,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sync_matches_btn")
                            ) {
                                Text("Матчи")
                            }
                            OutlinedButton(
                                onClick = {
                                    cacheClearedNote = false
                                    onSyncStandingsOnly()
                                },
                                enabled = !syncState.isLoading,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sync_standings_btn")
                            ) {
                                Text("Таблица")
                            }
                            OutlinedButton(
                                onClick = {
                                    cacheClearedNote = false
                                    onSyncPlayersOnly()
                                },
                                enabled = !syncState.isLoading,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sync_players_btn")
                            ) {
                                Text("Игроки")
                            }
                        }
                    }
                }
            }

            item(key = "source_card") {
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
                            text = "Источник данных",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = siteUrlDraft,
                            onValueChange = { siteUrlDraft = it },
                            label = { Text("Адрес сайта ЧЛХЛ") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("site_url_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSiteUrlSave(siteUrlDraft) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_site_url_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Сохранить")
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(context, syncState.siteBaseUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_open_site_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Открыть")
                            }
                        }
                    }
                }
            }

            item(key = "cache_card") {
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
                            text = "Локальная база Room",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Сохранено: ${syncState.cachedMatchesCount} матчей · ${syncState.cachedTeamsCount} команд · ${syncState.cachedPlayersCount} игроков · ${syncState.cachedStandingsCount} строк таблиц.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (cacheClearedNote) {
                            Text(
                                text = "Локальная база очищена.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onClearCache()
                                cacheClearedNote = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_cache_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Очистить локальный кэш")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModePreviewCard(
    title: String,
    icon: ImageVector,
    previewBackground: Color,
    previewAccent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else extended.cardBorder
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }

    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(previewBackground)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(previewAccent)
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}
