package app.watchd.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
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
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.designsystem.component.LocalNavAnimatedScope
import app.watchd.core.designsystem.component.LocalSharedTransitionScope
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.anime.AnimeDetailScreen
import app.watchd.feature.anime.AnimeScreen
import app.watchd.feature.continuewatching.ContinueWatchingScreen
import app.watchd.feature.episodes.EpisodeScreen
import app.watchd.feature.episodes.SeasonScreen
import app.watchd.feature.movies.MoviesTvScreen
import app.watchd.feature.search.SearchScreen
import app.watchd.feature.settings.SettingsScreen
import app.watchd.feature.share.ShareScreen
import app.watchd.feature.share.ShareViewModel
import app.watchd.feature.stats.StatsScreen
import app.watchd.feature.title.TitleScreen
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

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
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WatchdRoot(modifier: Modifier = Modifier, deepLinks: Flow<DeepLink> = emptyFlow()) {
    val navController = rememberNavController()
    LaunchedEffect(navController, deepLinks) {
        deepLinks.collect { link ->
            when (link) {
                is DeepLink.Title -> navController.navigate(TitleRoute(link.type.name, link.tmdbId, link.title))
                DeepLink.Continue -> navController.navigate(ContinueRoute) {
                    popUpTo(navController.graph.findStartDestination().id)
                    launchSingleTop = true
                }
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val haptics = LocalHapticFeedback.current

    val fullScreen = destination?.let { d -> FULL_SCREEN_ROUTES.any { d.hasRoute(it) } } == true

    NavigationSuiteScaffold(
        modifier = modifier,
        layoutType = if (fullScreen) {
            NavigationSuiteType.None
        } else {
            NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
        },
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
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(navController = navController, startDestination = ContinueRoute) {
                    destination<ContinueRoute> { ContinueWatchingScreen(onOpenTitle = navController::openTitle) }
                    destination<MoviesTvRoute> {
                        MoviesTvScreen(
                            onOpenTitle = navController::openTitle,
                            onOpenSearch = { navController.navigate(SearchRoute) },
                        )
                    }
                    destination<AnimeRoute> {
                        AnimeScreen(onOpenAnime = { id, title, cover ->
                            navController.navigate(AnimeDetailRoute(id, title, cover))
                        })
                    }
                    destination<AnimeDetailRoute> {
                        AnimeDetailScreen(
                            onOpenAnime = { navController.navigate(AnimeDetailRoute(it.id, it.title, it.coverUrl)) },
                            onOpenSeason = { id, season, title ->
                                navController.navigate(SeasonRoute(id, season, title))
                            },
                            onOpenMovie = { id, title ->
                                navController.navigate(TitleRoute(MediaType.Movie.name, id, title))
                            },
                            onBack = navController::navigateUp,
                            onShare = { navController.navigate(ShareRoute(ShareViewModel.SOURCE_ANILIST, it)) },
                        )
                    }
                    destination<SettingsRoute> { SettingsScreen(onOpenStats = { navController.navigate(StatsRoute) }) }
                    destination<StatsRoute> { StatsScreen(onBack = navController::navigateUp) }
                    destination<ShareRoute> { ShareScreen(onBack = navController::navigateUp) }
                    destination<SearchRoute> {
                        SearchScreen(onOpenTitle = navController::openTitle, onBack = navController::navigateUp)
                    }
                    destination<TitleRoute> {
                        TitleScreen(
                            onOpenTitle = navController::openTitle,
                            onOpenSeason = { id, season, title ->
                                navController.navigate(SeasonRoute(id, season, title))
                            },
                            onBack = navController::navigateUp,
                            onShare = { type, id ->
                                navController.navigate(ShareRoute(ShareViewModel.SOURCE_TMDB, id, type.name))
                            },
                        )
                    }
                    destination<SeasonRoute> { entry ->
                        val route = entry.toRoute<SeasonRoute>()
                        SeasonScreen(
                            onOpenEpisode = { season, episode ->
                                navController.navigate(EpisodeRoute(route.showTmdbId, season, episode, route.showTitle))
                            },
                            onBack = navController::navigateUp,
                        )
                    }
                    destination<EpisodeRoute> { EpisodeScreen(onBack = navController::navigateUp) }
                }
            }
        }
    }
}

private val FULL_SCREEN_ROUTES = listOf(
    TitleRoute::class,
    SearchRoute::class,
    SeasonRoute::class,
    EpisodeRoute::class,
    AnimeDetailRoute::class,
    StatsRoute::class,
    ShareRoute::class,
)

/** A NavHost entry that exposes its [AnimatedContentScope] for shared-element transitions. */
private inline fun <reified T : Any> NavGraphBuilder.destination(
    crossinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        CompositionLocalProvider(LocalNavAnimatedScope provides this) { content(entry) }
    }
}

private fun NavController.openTitle(item: MediaItem) {
    navigate(TitleRoute(type = item.type.name, tmdbId = item.tmdbId, title = item.title, posterUrl = item.posterUrl))
}
