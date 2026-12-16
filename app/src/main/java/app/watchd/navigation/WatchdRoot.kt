package app.watchd.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.watchd.R
import app.watchd.feature.anime.AnimeScreen
import app.watchd.feature.continuewatching.ContinueWatchingScreen
import app.watchd.feature.movies.MoviesTvScreen
import app.watchd.feature.settings.SettingsScreen
import kotlin.reflect.KClass

private enum class TopLevel(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    Continue(
        ContinueRoute,
        ContinueRoute::class,
        R.string.tab_continue,
        Icons.Rounded.PlayCircle,
        Icons.Outlined.PlayCircle,
    ),
    MoviesTv(MoviesTvRoute, MoviesTvRoute::class, R.string.tab_movies_tv, Icons.Rounded.Movie, Icons.Outlined.Movie),
    Anime(AnimeRoute, AnimeRoute::class, R.string.tab_anime, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    Settings(
        SettingsRoute,
        SettingsRoute::class,
        R.string.tab_settings,
        Icons.Rounded.Settings,
        Icons.Outlined.Settings,
    ),
}

/**
 * App shell. [NavigationSuiteScaffold] picks a bottom bar on phones, a rail on tablets and
 * foldables, and adapts to orientation automatically.
 */
@Composable
fun WatchdRoot(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val haptics = LocalHapticFeedback.current

    NavigationSuiteScaffold(
        modifier = modifier,
        navigationSuiteItems = {
            TopLevel.entries.forEach { tab ->
                val selected = destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
                item(
                    selected = selected,
                    onClick = {
                        if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                    label = { Text(stringResource(tab.label)) },
                )
            }
        },
    ) {
        NavHost(navController = navController, startDestination = ContinueRoute) {
            composable<ContinueRoute> { ContinueWatchingScreen() }
            composable<MoviesTvRoute> { MoviesTvScreen() }
            composable<AnimeRoute> { AnimeScreen() }
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}
