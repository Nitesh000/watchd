package app.watchd.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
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
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.person.CreditTarget
import app.watchd.core.data.person.PersonSource
import app.watchd.core.data.settings.StartTab
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.component.FloatingNavItem
import app.watchd.core.designsystem.component.FloatingNavReservedSpace
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.LocalNavAnimatedScope
import app.watchd.core.designsystem.component.LocalSharedTransitionScope
import app.watchd.core.designsystem.component.emberGlow
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.anime.AnimeBrowseScreen
import app.watchd.feature.anime.AnimeDetailScreen
import app.watchd.feature.anime.AnimeScheduleScreen
import app.watchd.feature.anime.AnimeScreen
import app.watchd.feature.continuewatching.ContinueWatchingScreen
import app.watchd.feature.episodes.EpisodeScreen
import app.watchd.feature.episodes.SeasonScreen
import app.watchd.feature.library.LibraryScreen
import app.watchd.feature.movies.MediaBrowseScreen
import app.watchd.feature.movies.MediaShelfScreen
import app.watchd.feature.movies.MoviesTvScreen
import app.watchd.feature.person.PersonScreen
import app.watchd.feature.profile.ProfileScreen
import app.watchd.feature.search.SearchScreen
import app.watchd.feature.settings.AboutScreen
import app.watchd.feature.settings.SettingsScreen
import app.watchd.feature.share.ShareScreen
import app.watchd.feature.share.ShareViewModel
import app.watchd.feature.stats.StatsScreen
import app.watchd.feature.title.TitleScreen
import app.watchd.feature.title.openUrl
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
    Continue(ContinueRoute, ContinueRoute::class, R.string.tab_continue, Icons.Rounded.Tv, Icons.Outlined.Tv),
    MoviesTv(MoviesTvRoute, MoviesTvRoute::class, R.string.tab_movies_tv, Icons.Rounded.Movie, Icons.Outlined.Movie),
    Anime(AnimeRoute, AnimeRoute::class, R.string.tab_anime, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    Profile(
        ProfileRoute,
        ProfileRoute::class,
        R.string.tab_profile,
        Icons.Rounded.AccountCircle,
        Icons.Outlined.AccountCircle,
    ),
}

private val TOP_LEVEL_CLASSES = TopLevel.entries.map { it.routeClass }

private fun NavDestination.isTopLevel() = TOP_LEVEL_CLASSES.any { hasRoute(it) }

// Motion: Material's emphasized-decelerate curve. Tweens (not springs) so the predictive-back
// gesture can scrub the pop animation frame by frame.
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val PUSH_MS = 400
private const val TAB_FADE_IN_MS = 220
private const val TAB_FADE_OUT_MS = 120
private const val PARALLAX_DIVISOR = 4

private typealias NavTransition = AnimatedContentTransitionScope<NavBackStackEntry>

private fun NavTransition.isTabSwitch() =
    initialState.destination.isTopLevel() && targetState.destination.isTopLevel()

private val enter: NavTransition.() -> EnterTransition = {
    if (isTabSwitch()) {
        fadeIn(tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_OUT_MS))
    } else {
        slideInHorizontally(tween(PUSH_MS, easing = Emphasized)) { it }
    }
}
private val exit: NavTransition.() -> ExitTransition = {
    if (isTabSwitch()) {
        fadeOut(tween(TAB_FADE_OUT_MS))
    } else {
        slideOutHorizontally(tween(PUSH_MS, easing = Emphasized)) { -it / PARALLAX_DIVISOR }
    }
}
private val popEnter: NavTransition.() -> EnterTransition = {
    if (isTabSwitch()) {
        fadeIn(tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_OUT_MS))
    } else {
        slideInHorizontally(tween(PUSH_MS, easing = Emphasized)) { -it / PARALLAX_DIVISOR }
    }
}
private val popExit: NavTransition.() -> ExitTransition = {
    if (isTabSwitch()) {
        fadeOut(tween(TAB_FADE_OUT_MS))
    } else {
        slideOutHorizontally(tween(PUSH_MS, easing = Emphasized)) { it }
    }
}

/**
 * App shell: the NavHost under a floating pill navigation bar. The pill overlays the content and
 * slides away on full-screen pages, so no screen ever resizes in the middle of a transition.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WatchdRoot(
    modifier: Modifier = Modifier,
    startTab: StartTab = StartTab.Continue,
    showMoviesTv: Boolean = true,
    showAnime: Boolean = true,
    deepLinks: Flow<DeepLink> = emptyFlow(),
) {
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
    val showNav = destination?.isTopLevel() != false
    val tabs = TopLevel.entries.filter {
        (it != TopLevel.MoviesTv || showMoviesTv) && (it != TopLevel.Anime || showAnime)
    }
    val selected = tabs.indexOfFirst { tab ->
        destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
    }
    val navItems = tabs.map {
        FloatingNavItem(stringResource(it.label), it.icon, it.selectedIcon)
    }
    // A tab hidden in Settings while it's open: go back to Continue.
    LaunchedEffect(showMoviesTv, showAnime, destination) {
        val hidden = TopLevel.entries - tabs.toSet()
        if (hidden.any { tab -> destination?.hasRoute(tab.routeClass) == true }) {
            navController.navigate(ContinueRoute) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).emberGlow()) {
        CompositionLocalProvider(LocalFloatingNavInset provides FloatingNavReservedSpace) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = startTab.route(),
                        enterTransition = enter,
                        exitTransition = exit,
                        popEnterTransition = popEnter,
                        popExitTransition = popExit,
                    ) {
                        graph(navController)
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = showNav,
            enter = slideInVertically(tween(PUSH_MS, easing = Emphasized)) { it } + fadeIn(),
            exit = slideOutVertically(tween(PUSH_MS, easing = Emphasized)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingNavBar(
                items = navItems,
                selectedIndex = selected,
                onSelect = { index ->
                    val tab = tabs[index]
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }
    }
}

private fun StartTab.route(): Any = when (this) {
    StartTab.Continue -> ContinueRoute
    StartTab.MoviesTv -> MoviesTvRoute
    StartTab.Anime -> AnimeRoute
    StartTab.Profile -> ProfileRoute
}

private fun NavGraphBuilder.graph(navController: NavController) {
    tabs(navController)
    browsePages(navController)
    detailPages(navController)
    personPage(navController)
    animePage(navController)
}

private fun NavGraphBuilder.tabs(navController: NavController) {
    destination<ContinueRoute> { ContinueWatchingScreen(onOpenTitle = navController::openTitle) }
    destination<MoviesTvRoute> {
        MoviesTvScreen(
            onOpenTitle = navController::openTitle,
            onOpenSearch = { navController.navigate(SearchRoute) },
            onOpenShelf = { type, shelf -> navController.navigate(MediaShelfRoute(type.name, shelf.name)) },
            onOpenBrowse = { type, genreId, genreName ->
                navController.navigate(MediaBrowseRoute(type.name, genreId, genreName))
            },
        )
    }
    destination<AnimeRoute> {
        AnimeScreen(
            onOpenAnime = navController::openAnime,
            onOpenBrowse = { shelf, genre, search ->
                navController.navigate(AnimeBrowseRoute(shelf?.name, genre, search))
            },
            onOpenSchedule = { navController.navigate(AnimeScheduleRoute) },
        )
    }
    destination<ProfileRoute> {
        ProfileScreen(
            onOpenTitle = navController::openTitle,
            onOpenSettings = { navController.navigate(SettingsRoute) },
            onOpenStats = { navController.navigate(StatsRoute) },
            onOpenLibrary = { navController.navigate(AniListLibraryRoute()) },
        )
    }
}

private fun NavGraphBuilder.browsePages(navController: NavController) {
    destination<AnimeBrowseRoute> {
        AnimeBrowseScreen(onBack = navController::navigateUp, onOpenAnime = navController::openAnime)
    }
    destination<AnimeScheduleRoute> {
        AnimeScheduleScreen(onBack = navController::navigateUp, onOpenAnime = navController::openAnime)
    }
    destination<MediaShelfRoute> {
        MediaShelfScreen(onBack = navController::navigateUp, onOpenTitle = navController::openTitle)
    }
    destination<MediaBrowseRoute> {
        MediaBrowseScreen(onBack = navController::navigateUp, onOpenTitle = navController::openTitle)
    }
}

private fun NavGraphBuilder.personPage(navController: NavController) {
    destination<PersonRoute> {
        PersonScreen(
            onBack = navController::navigateUp,
            onOpenCredit = { credit ->
                when (val target = credit.target) {
                    is CreditTarget.Title ->
                        navController.navigate(
                            TitleRoute(target.type.name, target.tmdbId, credit.title, credit.posterUrl),
                        )
                    is CreditTarget.Anime ->
                        navController.navigate(AnimeDetailRoute(target.aniListId, credit.title, credit.posterUrl))
                }
            },
        )
    }
}

private fun NavGraphBuilder.animePage(navController: NavController) {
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
            onOpenGenre = { navController.navigate(AnimeBrowseRoute(genre = it)) },
            onOpenVoiceActor = { character ->
                character.voiceActorId?.let { id ->
                    navController.navigate(
                        PersonRoute(
                            PersonSource.AniList.name,
                            id,
                            character.voiceActor.orEmpty(),
                            character.voiceActorImageUrl,
                        ),
                    )
                }
            },
        )
    }
}

private fun NavGraphBuilder.detailPages(navController: NavController) {
    destination<SettingsRoute> {
        SettingsScreen(
            onOpenStats = { navController.navigate(StatsRoute) },
            onBack = navController::navigateUp,
            onOpenAbout = { navController.navigate(AboutRoute) },
        )
    }
    destination<AboutRoute> { AboutScreen(onBack = navController::navigateUp) }
    destination<AniListLibraryRoute> {
        val context = LocalContext.current
        LibraryScreen(
            onBack = navController::navigateUp,
            onOpen = { item ->
                if (item.type == LibraryType.Anime) {
                    navController.navigate(AnimeDetailRoute(item.mediaId, item.title, item.coverUrl))
                } else {
                    item.siteUrl?.let { openUrl(context, it) }
                }
            },
        )
    }
    destination<StatsRoute> { StatsScreen(onBack = navController::navigateUp) }
    destination<ShareRoute> { ShareScreen(onBack = navController::navigateUp) }
    destination<SearchRoute> {
        SearchScreen(
            onOpenTitle = navController::openTitle,
            onBack = navController::navigateUp,
            onOpenAnime = navController::openAnime,
        )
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
            onOpenPerson = { person ->
                navController.navigate(PersonRoute(PersonSource.Tmdb.name, person.id, person.name, person.profileUrl))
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

/** A NavHost entry that exposes its [AnimatedContentScope] for shared-element transitions. */
private inline fun <reified T : Any> NavGraphBuilder.destination(
    crossinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
            // Tabs draw on the shared ember glow; pushed pages get their own opaque copy of it so
            // the page underneath never shows through while one slides over the other.
            if (TOP_LEVEL_CLASSES.any { entry.destination.hasRoute(it) }) {
                content(entry)
            } else {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).emberGlow()) {
                    content(entry)
                }
            }
        }
    }
}

private fun NavController.openAnime(id: Long, title: String, coverUrl: String?) {
    navigate(AnimeDetailRoute(id, title, coverUrl))
}

private fun NavController.openTitle(item: MediaItem) {
    navigate(TitleRoute(type = item.type.name, tmdbId = item.tmdbId, title = item.title, posterUrl = item.posterUrl))
}
