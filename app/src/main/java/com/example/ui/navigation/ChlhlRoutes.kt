package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object MatchesRoute

@Serializable
data object TeamsRoute

@Serializable
data object LeagueRoute

@Serializable
data object PlayersRoute

@Serializable
data object FavoritesRoute

@Serializable
data class MatchDetailRoute(val matchId: String)

@Serializable
data class TeamDetailRoute(val teamId: String)

@Serializable
data class PlayerDetailRoute(val playerId: String)

@Serializable
data object SettingsRoute
