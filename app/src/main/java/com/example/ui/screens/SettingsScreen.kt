package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode
import com.example.data.repository.CachePolicy
import com.example.ui.components.DetailTopAppBar
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.viewmodel.ChlhlSyncUiState
import com.example.ui.viewmodel.DataLoadStatus

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    syncState: ChlhlSyncUiState,
    onBackClick: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Тема оформления",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "По умолчанию приложение автоматически переключается между светлой и тёмной темой системы.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        ThemeOptionRow(
                            title = "Системная (авто)",
                            selected = themeMode == ThemeMode.SYSTEM,
                            onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                            tag = "theme_system"
                        )
                        ThemeOptionRow(
                            title = "Светлая (холодный лёд)",
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            tag = "theme_light"
                        )
                        ThemeOptionRow(
                            title = "Тёмная (графит арены)",
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onThemeModeChange(ThemeMode.DARK) },
                            tag = "theme_dark"
                        )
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
private fun ThemeOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
