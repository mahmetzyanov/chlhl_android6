package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.HockeyMatch
import com.example.data.model.Player
import com.example.data.model.SyncState
import com.example.data.repository.LeagueRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataLoadStatus {
    data object Idle : DataLoadStatus
    data class Loading(val stage: String) : DataLoadStatus
    data class Success(val syncedAtMillis: Long, val summary: String) : DataLoadStatus
    data class Error(val message: String) : DataLoadStatus
}

data class ChlhlSyncUiState(
    val loadStatus: DataLoadStatus = DataLoadStatus.Idle,
    val cachedMatchesCount: Int = 0,
    val cachedPlayersCount: Int = 0,
    val cachedTeamsCount: Int = 0,
    val cachedStandingsCount: Int = 0,
    val lastSyncMillis: Long = 0L,
    val autoSyncHourly: Boolean = true,
    val siteBaseUrl: String = "https://www.chlhl.ru"
) {
    val isLoading: Boolean get() = loadStatus is DataLoadStatus.Loading
}

private data class LocalStorageCounts(
    val matches: Int,
    val players: Int,
    val teams: Int,
    val standings: Int
)

/**
 * ViewModel для управления загрузкой данных с www.chlhl.ru через Jsoup-сервис
 * и их сохранением в локальной базе Room.
 */
class ChlhlSyncViewModel(
    private val repository: LeagueRepository
) : ViewModel() {

    private val localStatus = MutableStateFlow<DataLoadStatus>(DataLoadStatus.Idle)

    private val storageCounts = combine(
        repository.matches,
        repository.players,
        repository.teams,
        repository.standings
    ) { matches, players, teams, standings ->
        LocalStorageCounts(
            matches = matches.size,
            players = players.size,
            teams = teams.size,
            standings = standings.size
        )
    }

    val uiState: StateFlow<ChlhlSyncUiState> = combine(
        storageCounts,
        repository.userPreferences,
        repository.syncState,
        localStatus
    ) { counts, prefs, repoSync, explicitStatus ->
        val resolvedStatus = when {
            explicitStatus is DataLoadStatus.Loading -> explicitStatus
            repoSync is SyncState.Syncing -> DataLoadStatus.Loading("Синхронизация данных с chlhl.ru…")
            explicitStatus is DataLoadStatus.Error -> explicitStatus
            repoSync is SyncState.Error -> DataLoadStatus.Error(repoSync.message)
            explicitStatus is DataLoadStatus.Success -> explicitStatus
            repoSync is SyncState.Success -> DataLoadStatus.Success(
                syncedAtMillis = repoSync.syncedAtMillis,
                summary = "Сохранено: ${counts.matches} матчей, ${counts.players} игроков"
            )
            else -> DataLoadStatus.Idle
        }

        ChlhlSyncUiState(
            loadStatus = resolvedStatus,
            cachedMatchesCount = counts.matches,
            cachedPlayersCount = counts.players,
            cachedTeamsCount = counts.teams,
            cachedStandingsCount = counts.standings,
            lastSyncMillis = prefs.lastSyncMillis,
            autoSyncHourly = prefs.autoSyncHourly,
            siteBaseUrl = prefs.siteBaseUrl
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChlhlSyncUiState()
    )

    fun syncAll() {
        viewModelScope.launch {
            localStatus.value = DataLoadStatus.Loading("Загрузка матчей, таблиц и игроков с chlhl.ru…")
            val ok = repository.refreshAll(force = true)
            if (ok) {
                localStatus.value = DataLoadStatus.Success(
                    syncedAtMillis = System.currentTimeMillis(),
                    summary = "Все данные ЧЛХЛ сохранены в локальную базу Room"
                )
            } else {
                val repoError = (repository.syncState.value as? SyncState.Error)?.message
                    ?: "Не удалось загрузить данные с chlhl.ru"
                localStatus.value = DataLoadStatus.Error(repoError)
            }
        }
    }

    fun syncMatchesOnly() {
        viewModelScope.launch {
            localStatus.value = DataLoadStatus.Loading("Парсинг расписания и результатов матчей…")
            repository.syncMatchesOnly().fold(
                onSuccess = { count ->
                    localStatus.value = DataLoadStatus.Success(
                        syncedAtMillis = System.currentTimeMillis(),
                        summary = "Сохранено матчей в Room: $count"
                    )
                },
                onFailure = { error ->
                    localStatus.value = DataLoadStatus.Error(error.message ?: "Ошибка загрузки матчей")
                }
            )
        }
    }

    fun syncPlayersOnly() {
        viewModelScope.launch {
            localStatus.value = DataLoadStatus.Loading("Парсинг статистики и составов игроков…")
            repository.syncPlayersOnly().fold(
                onSuccess = { count ->
                    localStatus.value = DataLoadStatus.Success(
                        syncedAtMillis = System.currentTimeMillis(),
                        summary = "Сохранено игроков в Room: $count"
                    )
                },
                onFailure = { error ->
                    localStatus.value = DataLoadStatus.Error(error.message ?: "Ошибка загрузки игроков")
                }
            )
        }
    }

    fun syncStandingsOnly() {
        viewModelScope.launch {
            localStatus.value = DataLoadStatus.Loading("Парсинг турнирной таблицы с chlhl.ru…")
            repository.syncStandingsOnly().fold(
                onSuccess = { count ->
                    localStatus.value = DataLoadStatus.Success(
                        syncedAtMillis = System.currentTimeMillis(),
                        summary = "Сохранено строк таблицы в Room: $count"
                    )
                },
                onFailure = { error ->
                    localStatus.value = DataLoadStatus.Error(error.message ?: "Ошибка загрузки таблицы")
                }
            )
        }
    }

    fun syncMatchProtocol(match: HockeyMatch) {
        viewModelScope.launch {
            repository.refreshMatchDetail(match)
        }
    }

    fun syncPlayerDossier(player: Player) {
        viewModelScope.launch {
            repository.refreshPlayerDetail(player)
        }
    }

    fun setAutoSyncHourly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncHourly(enabled)
        }
    }

    fun setSiteBaseUrl(url: String) {
        viewModelScope.launch {
            repository.setSiteBaseUrl(url)
        }
    }

    fun clearLocalDatabase() {
        viewModelScope.launch {
            repository.clearCache()
            localStatus.value = DataLoadStatus.Idle
        }
    }

    class Factory(private val repository: LeagueRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChlhlSyncViewModel(repository) as T
        }
    }
}
