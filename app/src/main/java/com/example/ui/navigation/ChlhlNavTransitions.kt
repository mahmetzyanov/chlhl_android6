package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/**
 * Направленные Material 3 переходы между основными разделами (Shared-Axis X)
 * и детальными экранами (forward glide + fade).
 */
object ChlhlNavTransitions {

    private const val TAB_ENTER_DURATION_MS = 260
    private const val TAB_EXIT_DURATION_MS = 200
    private const val DETAIL_ENTER_DURATION_MS = 280
    private const val DETAIL_EXIT_DURATION_MS = 220

    fun topLevelIndex(destination: NavDestination?): Int? = when {
        destination == null -> null
        destination.hasRoute<LeagueRoute>() -> 0
        destination.hasRoute<PlayersRoute>() -> 1
        destination.hasRoute<MatchesRoute>() -> 2
        destination.hasRoute<TeamsRoute>() -> 3
        destination.hasRoute<FavoritesRoute>() -> 4
        else -> null
    }

    fun enterTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>
    ): EnterTransition {
        val fromIndex = topLevelIndex(scope.initialState.destination)
        val toIndex = topLevelIndex(scope.targetState.destination)

        // Переход между основными разделами нижней панели:
        // направление сдвига соответствует расположению вкладок слева направо.
        if (fromIndex != null && toIndex != null) {
            val direction = if (toIndex >= fromIndex) 1 else -1
            return slideInHorizontally(
                animationSpec = tween(
                    durationMillis = TAB_ENTER_DURATION_MS,
                    easing = FastOutSlowInEasing
                ),
                initialOffsetX = { fullWidth -> (fullWidth * 0.14f * direction).toInt() }
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = TAB_ENTER_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }

        // Переход на детальный экран или настройки
        return slideInHorizontally(
            animationSpec = tween(
                durationMillis = DETAIL_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            initialOffsetX = { fullWidth -> (fullWidth * 0.22f).toInt() }
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = DETAIL_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing
            )
        ) + scaleIn(
            initialScale = 0.98f,
            animationSpec = tween(
                durationMillis = DETAIL_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing
            )
        )
    }

    fun exitTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>
    ): ExitTransition {
        val fromIndex = topLevelIndex(scope.initialState.destination)
        val toIndex = topLevelIndex(scope.targetState.destination)

        if (fromIndex != null && toIndex != null) {
            val direction = if (toIndex >= fromIndex) -1 else 1
            return slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = TAB_EXIT_DURATION_MS,
                    easing = FastOutSlowInEasing
                ),
                targetOffsetX = { fullWidth -> (fullWidth * 0.08f * direction).toInt() }
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = TAB_EXIT_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }

        // Фоновый экран слегка отступает влево при открытии детального экрана
        return slideOutHorizontally(
            animationSpec = tween(
                durationMillis = DETAIL_EXIT_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = DETAIL_EXIT_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            targetAlpha = 0.88f
        )
    }

    fun popEnterTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>
    ): EnterTransition {
        val fromIndex = topLevelIndex(scope.initialState.destination)
        val toIndex = topLevelIndex(scope.targetState.destination)

        if (fromIndex != null && toIndex != null) {
            val direction = if (toIndex >= fromIndex) 1 else -1
            return slideInHorizontally(
                animationSpec = tween(
                    durationMillis = TAB_ENTER_DURATION_MS,
                    easing = FastOutSlowInEasing
                ),
                initialOffsetX = { fullWidth -> (fullWidth * 0.14f * direction).toInt() }
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = TAB_ENTER_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }

        return slideInHorizontally(
            animationSpec = tween(
                durationMillis = DETAIL_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            initialOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = DETAIL_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing
            )
        )
    }

    fun popExitTransition(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>
    ): ExitTransition {
        val fromIndex = topLevelIndex(scope.initialState.destination)
        val toIndex = topLevelIndex(scope.targetState.destination)

        if (fromIndex != null && toIndex != null) {
            val direction = if (toIndex >= fromIndex) -1 else 1
            return slideOutHorizontally(
                animationSpec = tween(
                    durationMillis = TAB_EXIT_DURATION_MS,
                    easing = FastOutSlowInEasing
                ),
                targetOffsetX = { fullWidth -> (fullWidth * 0.08f * direction).toInt() }
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = TAB_EXIT_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }

        return slideOutHorizontally(
            animationSpec = tween(
                durationMillis = DETAIL_EXIT_DURATION_MS,
                easing = FastOutSlowInEasing
            ),
            targetOffsetX = { fullWidth -> (fullWidth * 0.22f).toInt() }
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = DETAIL_EXIT_DURATION_MS,
                easing = FastOutSlowInEasing
            )
        )
    }
}
