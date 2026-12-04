package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsHockey
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsHockey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.notification.MatchNotificationHelper
import com.example.ui.components.ChlhlTopAppBar
import com.example.ui.navigation.ChlhlNavTransitions
import com.example.ui.navigation.FavoritesRoute
import com.example.ui.navigation.LeagueRoute
import com.example.ui.navigation.MatchDetailRoute
import com.example.ui.navigation.MatchesRoute
import com.example.ui.navigation.PlayerDetailRoute
import com.example.ui.navigation.PlayersRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.TeamDetailRoute
import com.example.ui.navigation.TeamsRoute
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.LeagueScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.PlayerDetailScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamDetailScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.ChlhlTheme
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.viewmodel.ChlhlSyncViewModel
import com.example.ui.viewmodel.LeagueSubTab
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val _pendingNotificationMatchId = MutableStateFlow<String?>(null)
    private val pendingNotificationMatchId: StateFlow<String?> = _pendingNotificationMatchId.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractNotificationMatchId(intent)

        val app = application as ChlhlApplication
        val mainFactory = MainViewModel.Factory(app.container.leagueRepository)
        val syncFactory = ChlhlSyncViewModel.Factory(app.container.leagueRepository)

        setContent {
            val viewModel: MainViewModel = viewModel(factory = mainFactory)
            val syncViewModel: ChlhlSyncViewModel = viewModel(factory = syncFactory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val pendingMatchId by pendingNotificationMatchId.collectAsStateWithLifecycle()
            val isDarkTheme = resolveDarkTheme(uiState.preferences.themeMode)

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            ChlhlTheme(
                themeMode = uiState.preferences.themeMode,
                useDynamicColor = uiState.preferences.useDynamicColor
            ) {
                ChlhlAppShell(
                    app = app,
                    viewModel = viewModel,
                    syncViewModel = syncViewModel,
                    isDarkTheme = isDarkTheme,
                    pendingNotificationMatchId = pendingMatchId,
                    onConsumeNotificationMatchId = { _pendingNotificationMatchId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationMatchId(intent)
    }

    private fun extractNotificationMatchId(intent: Intent?) {
        val matchId = intent?.getStringExtra(MatchNotificationHelper.EXTRA_MATCH_ID)
        if (!matchId.isNullOrBlank()) {
            _pendingNotificationMatchId.value = matchId
            intent.removeExtra(MatchNotificationHelper.EXTRA_MATCH_ID)
        }
    }
}

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun ChlhlAppShell(
    app: ChlhlApplication,
    viewModel: MainViewModel,
    syncViewModel: ChlhlSyncViewModel,
    isDarkTheme: Boolean,
    pendingNotificationMatchId: String?,
    onConsumeNotificationMatchId: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncUiState by syncViewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    LaunchedEffect(viewModel) {
        viewModel.refreshEvents.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(pendingNotificationMatchId) {
        if (!pendingNotificationMatchId.isNullOrBlank()) {
            navController.navigate(MatchDetailRoute(pendingNotificationMatchId)) {
                launchSingleTop = true
            }
            onConsumeNotificationMatchId()
        }
    }

    val topDestinations = listOf(
        TopLevelDestination(
            route = MatchesRoute,
            labelRes = R.string.nav_matches,
            selectedIcon = Icons.Filled.SportsHockey,
            unselectedIcon = Icons.Outlined.SportsHockey,
            testTag = "nav_matches"
        ),
        TopLevelDestination(
            route = FavoritesRoute,
            labelRes = R.string.nav_favorites,
            selectedIcon = Icons.Filled.Favorite,
            unselectedIcon = Icons.Outlined.FavoriteBorder,
            testTag = "nav_favorites"
        ),
        TopLevelDestination(
            route = LeagueRoute,
            labelRes = R.string.nav_league,
            selectedIcon = Icons.Filled.EmojiEvents,
            unselectedIcon = Icons.Outlined.EmojiEvents,
            testTag = "nav_league"
        ),
        TopLevelDestination(
            route = TeamsRoute,
            labelRes = R.string.nav_teams,
            selectedIcon = Icons.Filled.Shield,
            unselectedIcon = Icons.Outlined.Shield,
            testTag = "nav_teams"
        ),
        TopLevelDestination(
            route = PlayersRoute,
            labelRes = R.string.nav_players,
            selectedIcon = Icons.Filled.Groups,
            unselectedIcon = Icons.Outlined.Groups,
            testTag = "nav_players"
        )
    )

    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute<MatchesRoute>() ||
            dest.hasRoute<TeamsRoute>() ||
            dest.hasRoute<LeagueRoute>() ||
            dest.hasRoute<PlayersRoute>() ||
            dest.hasRoute<FavoritesRoute>()
    } ?: true

    val topBarTitle = when {
        currentDestination?.hasRoute<TeamsRoute>() == true -> "Команды · ЧЛХЛ"
        currentDestination?.hasRoute<LeagueRoute>() == true -> "Лига · ЧЛХЛ"
        currentDestination?.hasRoute<PlayersRoute>() == true -> "Игроки · ЧЛХЛ"
        currentDestination?.hasRoute<FavoritesRoute>() == true -> "Избранное"
        else -> "ЧЛХЛ"
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = useNavigationRail && isTopLevel,
                enter = expandHorizontally(animationSpec = tween(220)) + fadeIn(animationSpec = tween(200)),
                exit = shrinkHorizontally(animationSpec = tween(180)) + fadeOut(animationSpec = tween(160))
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topDestinations.forEach { item ->
                        val selected = currentDestination?.hasRoute(item.route::class) == true
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.1f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "rail_icon_scale_${item.testTag}"
                        )
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes),
                                    modifier = Modifier.scale(iconScale)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = if (isTopLevel) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    AnimatedVisibility(
                        visible = isTopLevel,
                        enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(200)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(160))
                    ) {
                        ChlhlTopAppBar(
                            title = topBarTitle,
                            lastSyncMillis = uiState.preferences.lastSyncMillis,
                            isRefreshing = uiState.isRefreshing,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { viewModel.toggleLightDarkTheme(isDarkTheme) },
                            onRefreshClick = viewModel::refreshNow,
                            onSettingsClick = { navController.navigate(SettingsRoute) },
                            liveMatchesCount = uiState.liveMatchesCount
                        )
                    }
                },
                bottomBar = {
                    AnimatedVisibility(
                        visible = !useNavigationRail && isTopLevel,
                        enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(200)),
                        exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(160))
                    ) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            topDestinations.forEach { item ->
                                val selected = currentDestination?.hasRoute(item.route::class) == true
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.1f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "bar_icon_scale_${item.testTag}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                            modifier = Modifier.scale(iconScale)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = MatchesRoute,
                        enterTransition = { ChlhlNavTransitions.enterTransition(this) },
                        exitTransition = { ChlhlNavTransitions.exitTransition(this) },
                        popEnterTransition = { ChlhlNavTransitions.popEnterTransition(this) },
                        popExitTransition = { ChlhlNavTransitions.popExitTransition(this) }
                    ) {
                        composable<MatchesRoute> {
                            MatchesScreen(
                                state = uiState,
                                onSelectTab = viewModel::selectMatchTab,
                                onSelectDivision = viewModel::selectMatchDivision,
                                onSelectArena = viewModel::selectArena,
                                onSelectDate = viewModel::selectMatchDate,
                                onSearchChange = viewModel::updateMatchSearch,
                                onToggleFavoriteTeamsOnly = viewModel::toggleFavoriteTeamsInMatches,
                                onClearFilters = viewModel::clearMatchFilters,
                                onRefresh = viewModel::refreshNow,
                                onMatchClick = { matchId ->
                                    navController.navigate(MatchDetailRoute(matchId))
                                },
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                },
                                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam,
                                onOpenDivisionStandings = { divisionId ->
                                    viewModel.openLeagueDivision(divisionId)
                                    navigateTopLevel(LeagueRoute)
                                }
                            )
                        }

                        composable<TeamsRoute> {
                            TeamsScreen(
                                state = uiState,
                                onSearchChange = viewModel::updateTeamSearch,
                                onSelectDivision = viewModel::selectTeamDivision,
                                onSelectSort = viewModel::selectTeamSort,
                                onToggleOnlyFavorites = viewModel::toggleOnlyFavoriteTeamsInDirectory,
                                onClearFilters = viewModel::clearTeamFilters,
                                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam,
                                onRefresh = viewModel::refreshNow,
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                },
                                onMatchClick = { matchId ->
                                    navController.navigate(MatchDetailRoute(matchId))
                                }
                            )
                        }

                        composable<LeagueRoute> {
                            LeagueScreen(
                                state = uiState,
                                onSelectDivision = viewModel::selectLeagueDivision,
                                onSelectSubTab = viewModel::selectLeagueSubTab,
                                onStandingsSearchChange = viewModel::updateStandingsSearch,
                                onRefresh = viewModel::refreshNow,
                                onSyncStandings = viewModel::refreshStandings,
                                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam,
                                onOpenFavorites = { navigateTopLevel(FavoritesRoute) },
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                },
                                onPlayerClick = { playerId ->
                                    navController.navigate(PlayerDetailRoute(playerId))
                                }
                            )
                        }

                        composable<PlayersRoute> {
                            PlayersScreen(
                                state = uiState,
                                onSearchChange = viewModel::updatePlayerSearch,
                                onSelectDivision = viewModel::selectPlayerDivision,
                                onSelectPosition = viewModel::selectPlayerPosition,
                                onSelectTeam = viewModel::selectPlayerTeam,
                                onToggleFavoritePlayer = viewModel::toggleFavoritePlayer,
                                onRefresh = viewModel::refreshNow,
                                onPlayerClick = { playerId ->
                                    navController.navigate(PlayerDetailRoute(playerId))
                                }
                            )
                        }

                        composable<FavoritesRoute> {
                            FavoritesScreen(
                                state = uiState,
                                onRefresh = viewModel::refreshNow,
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                },
                                onPlayerClick = { playerId ->
                                    navController.navigate(PlayerDetailRoute(playerId))
                                },
                                onMatchClick = { matchId ->
                                    navController.navigate(MatchDetailRoute(matchId))
                                },
                                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam,
                                onToggleFavoritePlayer = viewModel::toggleFavoritePlayer,
                                onBrowseLeague = {
                                    viewModel.selectLeagueSubTab(LeagueSubTab.STANDINGS)
                                    navigateTopLevel(LeagueRoute)
                                },
                                onBrowsePlayers = { navigateTopLevel(PlayersRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }

                        composable<MatchDetailRoute> { entry ->
                            val route = entry.toRoute<MatchDetailRoute>()
                            val match = uiState.matches.firstOrNull { it.id == route.matchId }
                            val divStandings = match?.let { uiState.standingsForDivision(it.divisionId) }.orEmpty()
                            val h2h = match?.let { uiState.headToHeadMatches(it.homeTeamId, it.awayTeamId) }.orEmpty()
                            val homeForm = match?.let { uiState.recentFormForTeam(it.homeTeamId) }.orEmpty()
                            val awayForm = match?.let { uiState.recentFormForTeam(it.awayTeamId) }.orEmpty()
                            MatchDetailScreen(
                                match = match,
                                divisionStandings = divStandings,
                                headToHeadMatches = h2h,
                                homeForm = homeForm,
                                awayForm = awayForm,
                                favoriteTeamIds = uiState.favoriteTeamIds,
                                isRefreshing = uiState.isDetailRefreshing,
                                onBackClick = { navController.popBackStack() },
                                onRefreshDetail = viewModel::refreshMatchDetail,
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                },
                                onPlayerClick = { playerId ->
                                    navController.navigate(PlayerDetailRoute(playerId))
                                },
                                onMatchClick = { matchId ->
                                    navController.navigate(MatchDetailRoute(matchId))
                                },
                                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam
                            )
                        }

                        composable<TeamDetailRoute> { entry ->
                            val route = entry.toRoute<TeamDetailRoute>()
                            val overview = uiState.allTeamOverviews.firstOrNull { it.team.id == route.teamId }
                            val team = overview?.team ?: uiState.teams.firstOrNull { it.id == route.teamId }
                            val standing = overview?.standing ?: uiState.standingForTeam(route.teamId)
                            val normalizedTeamName = team?.name?.let(::normalizeTeamLookup)
                            val roster = uiState.players.filter { player ->
                                player.currentTeamId == route.teamId ||
                                    (!normalizedTeamName.isNullOrBlank() &&
                                        normalizeTeamLookup(player.currentTeamName) == normalizedTeamName)
                            }
                            val teamMatches = uiState.matches.filter {
                                it.homeTeamId == route.teamId || it.awayTeamId == route.teamId
                            }
                            TeamDetailScreen(
                                team = team?.copy(recentForm = overview?.recentForm ?: team.recentForm),
                                standing = standing,
                                roster = roster,
                                matches = teamMatches,
                                isFavorite = route.teamId in uiState.favoriteTeamIds,
                                isRefreshing = uiState.isRefreshing || uiState.isDetailRefreshing,
                                onRefresh = { team?.let(viewModel::refreshTeamDetail) ?: viewModel.refreshNow() },
                                onRefreshDetail = viewModel::refreshTeamDetail,
                                onBackClick = { navController.popBackStack() },
                                onToggleFavorite = { viewModel.toggleFavoriteTeam(route.teamId) },
                                onPlayerClick = { playerId ->
                                    navController.navigate(PlayerDetailRoute(playerId))
                                },
                                onMatchClick = { matchId ->
                                    navController.navigate(MatchDetailRoute(matchId))
                                }
                            )
                        }

                        composable<PlayerDetailRoute> { entry ->
                            val route = entry.toRoute<PlayerDetailRoute>()
                            val player = uiState.players.firstOrNull { it.id == route.playerId }
                            PlayerDetailScreen(
                                player = player,
                                isFavorite = route.playerId in uiState.preferences.favoritePlayerIds,
                                isRefreshing = uiState.isDetailRefreshing,
                                onBackClick = { navController.popBackStack() },
                                onToggleFavorite = { viewModel.toggleFavoritePlayer(route.playerId) },
                                onRefreshDetail = viewModel::refreshPlayerDetail,
                                onTeamClick = { teamId ->
                                    navController.navigate(TeamDetailRoute(teamId))
                                }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                themeMode = uiState.preferences.themeMode,
                                useDynamicColor = uiState.preferences.useDynamicColor,
                                syncState = syncUiState,
                                matchNotificationsEnabled = uiState.preferences.matchNotificationsEnabled,
                                finishedMatchNotificationsEnabled = uiState.preferences.finishedMatchNotificationsEnabled,
                                notificationLeadMinutes = uiState.preferences.notificationLeadMinutes,
                                notificationCheckIntervalMinutes = uiState.preferences.notificationCheckIntervalMinutes,
                                favoriteTeamsCount = uiState.favoriteTeamIds.size,
                                onBackClick = { navController.popBackStack() },
                                onThemeModeChange = viewModel::setThemeMode,
                                onUseDynamicColorChange = viewModel::setUseDynamicColor,
                                onMatchNotificationsEnabledChange = { enabled ->
                                    viewModel.setMatchNotificationsEnabled(enabled)
                                    if (enabled) {
                                        app.container.matchNotificationScheduler.runImmediateCheck()
                                        viewModel.notifyUserMessage("Уведомления о матчах любимых команд включены")
                                    } else {
                                        viewModel.notifyUserMessage("Уведомления перед началом матчей отключены")
                                    }
                                },
                                onFinishedMatchNotificationsEnabledChange = { enabled ->
                                    viewModel.setFinishedMatchNotificationsEnabled(enabled)
                                    if (enabled) {
                                        app.container.matchNotificationScheduler.runImmediateCheck()
                                        viewModel.notifyUserMessage("Уведомления с итоговым счётом включены")
                                    } else {
                                        viewModel.notifyUserMessage("Уведомления об итогах матчей отключены")
                                    }
                                },
                                onNotificationLeadMinutesChange = viewModel::setNotificationLeadMinutes,
                                onNotificationCheckIntervalChange = viewModel::setNotificationCheckIntervalMinutes,
                                onCheckNotificationsNow = {
                                    app.container.matchNotificationScheduler.runImmediateCheck()
                                    viewModel.notifyUserMessage("Проверка расписания и результатов запущена")
                                },
                                onSendTestNotification = {
                                    val preferResultPreview = uiState.preferences.finishedMatchNotificationsEnabled &&
                                        !uiState.preferences.matchNotificationsEnabled
                                    val sent = app.container.matchNotificationHelper.showTestNotification(
                                        nextFavoriteMatch = uiState.favoriteUpcomingMatches.firstOrNull(),
                                        lastFinishedFavoriteMatch = uiState.favoritePastMatches.firstOrNull(),
                                        preferResultPreview = preferResultPreview
                                    )
                                    viewModel.notifyUserMessage(
                                        if (sent) {
                                            "Тестовое уведомление отправлено"
                                        } else {
                                            "Не удалось отправить уведомление — проверьте разрешение"
                                        }
                                    )
                                },
                                onAutoSyncChange = syncViewModel::setAutoSyncHourly,
                                onSiteUrlSave = syncViewModel::setSiteBaseUrl,
                                onSyncAll = syncViewModel::syncAll,
                                onSyncMatchesOnly = syncViewModel::syncMatchesOnly,
                                onSyncStandingsOnly = syncViewModel::syncStandingsOnly,
                                onSyncPlayersOnly = syncViewModel::syncPlayersOnly,
                                onClearCache = syncViewModel::clearLocalDatabase
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeTeamLookup(raw: String): String = raw
    .replace('\u00A0', ' ')
    .lowercase()
    .replace('ё', 'е')
    .replace('«', ' ')
    .replace('»', ' ')
    .replace('"', ' ')
    .replace(Regex("""\s+"""), " ")
    .trim()
