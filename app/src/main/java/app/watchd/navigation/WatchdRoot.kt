package app.watchd.navigation

import androidx.activity.BackEventCompat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.person.CreditTarget
import app.watchd.core.data.person.PersonSource
import app.watchd.core.data.settings.StartTab
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.watchlist.WatchKind
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.designsystem.component.ExternalLinkHost
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.component.FloatingNavItem
import app.watchd.core.designsystem.component.FloatingNavReservedSpace
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.LocalNavAnimatedScope
import app.watchd.core.designsystem.component.LocalSharedTransitionScope
import app.watchd.core.designsystem.component.emberGlow
import app.watchd.core.designsystem.component.hideOnScroll
import app.watchd.core.designsystem.component.rememberNavScrollBehavior
import app.watchd.core.designsystem.icon.NavGlyph
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.anime.AnimeBrowseScreen
import app.watchd.feature.anime.AnimeDetailScreen
import app.watchd.feature.anime.AnimeScheduleScreen
import app.watchd.feature.anime.AnimeScreen
import app.watchd.feature.auth.SignInExpiredPrompt
import app.watchd.feature.calendar.CalendarScreen
import app.watchd.feature.continuewatching.ContinueWatchingScreen
import app.watchd.feature.credits.CompanyScreen
import app.watchd.feature.discussion.DiscussionsScreen
import app.watchd.feature.discussion.ThreadScreen
import app.watchd.feature.episodes.EpisodeScreen
import app.watchd.feature.episodes.SeasonScreen
import app.watchd.feature.history.HistoryScreen
import app.watchd.feature.library.LibraryScreen
import app.watchd.feature.movies.MediaBrowseScreen
import app.watchd.feature.movies.MediaShelfScreen
import app.watchd.feature.movies.MoviesTvScreen
import app.watchd.feature.person.PersonScreen
import app.watchd.feature.profile.ProfileListScreen
import app.watchd.feature.profile.ProfileScreen
import app.watchd.feature.quick.QuickActionsHost
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.review.ReviewScreen
import app.watchd.feature.review.WriteReviewScreen
import app.watchd.feature.search.SearchScope
import app.watchd.feature.search.SearchScreen
import app.watchd.feature.section.SectionActions
import app.watchd.feature.section.SectionScreen
import app.watchd.feature.settings.AboutScreen
import app.watchd.feature.settings.SettingsCategory
import app.watchd.feature.settings.SettingsCategoryScreen
import app.watchd.feature.settings.SettingsScreen
import app.watchd.feature.share.ShareScreen
import app.watchd.feature.share.ShareViewModel
import app.watchd.feature.social.ActivityScreen
import app.watchd.feature.social.CommunityScreen
import app.watchd.feature.social.PeopleScreen
import app.watchd.feature.social.TraktListScreen
import app.watchd.feature.social.UserNav
import app.watchd.feature.social.UserScreen
import app.watchd.feature.stats.StatsScreen
import app.watchd.feature.title.TitleScreen
import app.watchd.feature.watchlist.WatchlistScreen
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private enum class TopLevel(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
    val glyph: NavGlyph,
) {
    Continue(
        ContinueRoute,
        ContinueRoute::class,
        R.string.tab_continue,
        Symbols.PlayCircleFilled,
        Symbols.PlayCircle,
        NavGlyph.Play,
    ),
    MoviesTv(
        MoviesTvRoute,
        MoviesTvRoute::class,
        R.string.tab_movies_tv,
        WatchdSymbols.TelevisionFilled,
        WatchdSymbols.Television,
        NavGlyph.Television,
    ),
    Anime(
        AnimeRoute,
        AnimeRoute::class,
        R.string.tab_anime,
        WatchdSymbols.TomoeFilled,
        WatchdSymbols.Tomoe,
        NavGlyph.Tomoe,
    ),
    Profile(
        ProfileRoute,
        ProfileRoute::class,
        R.string.tab_profile,
        Symbols.AccountCircleFilled,
        Symbols.AccountCircle,
        NavGlyph.Person,
    ),
}

// Motion, after Material 3's predictive back. Forward: the new page slides in from the right as a
// card over the old one, which drifts a little the other way. Back: the top page shrinks to 90 %
// with rounded corners, then flies off to the right, revealing the page below as it settles in.
// Pages are opaque and never fade, so text never doubles up mid-transition. Tweens with the
// emphasized curves (not springs) so the back gesture can scrub them frame by frame.
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

// Pages arriving use the decelerate curve: they move from the very first frame, so a tap answers
// at once instead of seeming to wait before the page starts sliding.
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private const val PUSH_MS = 400
private const val SHRINK_MS = 260
private const val TAB_FADE_IN_MS = 200
private const val TAB_FADE_OUT_MS = 80
private const val TAB_FADE_IN_DELAY_MS = 60
private const val TAB_SCALE_FROM = 0.97f
private const val PARALLAX_DIVISOR = 5
private const val BACK_SCALE = 0.9f
internal val PageCornerInMotion = 28.dp
internal const val SHADOW_PER_CORNER = 0.6f

internal typealias NavTransition = AnimatedContentTransitionScope<NavBackStackEntry>

internal val enter: NavTransition.() -> EnterTransition = {
    slideInHorizontally(tween(PUSH_MS, easing = EmphasizedDecelerate)) { it }
}
internal val exit: NavTransition.() -> ExitTransition = {
    slideOutHorizontally(tween(PUSH_MS, easing = EmphasizedDecelerate)) { -it / PARALLAX_DIVISOR }
}
internal val popEnter: NavTransition.() -> EnterTransition = {
    slideInHorizontally(tween(PUSH_MS, easing = EmphasizedDecelerate)) { -it / PARALLAX_DIVISOR }
}
internal val popExit: NavTransition.() -> ExitTransition = {
    scaleOut(tween(SHRINK_MS, easing = Emphasized), targetScale = BACK_SCALE) +
        slideOutHorizontally(tween(PUSH_MS, easing = EmphasizedAccelerate)) { it }
}

// The back gesture. NavHost seeks these with the finger (not popEnter/popExit), so they move in
// step with it: the system already eases the gesture's progress. Following Material's predictive
// back, the page shrinks to 90 % with rounded corners and shifts a little toward where the swipe is
// heading, while the page below drifts in from the other side. Past GESTURE_HOLD (or once you let
// go) the shrunk card flies off the screen that way. It never fades, so nothing shows through it.
internal const val GESTURE_MS = 360
private const val GESTURE_HOLD = 0.85f
private const val GESTURE_SHIFT = 0.07f
private const val GESTURE_PARALLAX_DIVISOR = 12

/** Small, finger-following shift until [GESTURE_HOLD], then the rest of the way off screen. */
private val GestureExitEasing = Easing { t ->
    if (t < GESTURE_HOLD) {
        t / GESTURE_HOLD * GESTURE_SHIFT
    } else {
        GESTURE_SHIFT + (t - GESTURE_HOLD) / (1f - GESTURE_HOLD) * (1f - GESTURE_SHIFT)
    }
}

/** Shrinks with the finger and holds at 90 % for the fly-off. */
private val GestureScaleEasing = Easing { t -> (t / GESTURE_HOLD).coerceAtMost(1f) }

private fun towardSwipe(swipeEdge: Int, distance: Int) =
    if (swipeEdge == BackEventCompat.EDGE_RIGHT) -distance else distance

internal val predictivePopExit: NavTransition.(Int) -> ExitTransition = { swipeEdge ->
    scaleOut(tween(GESTURE_MS, easing = GestureScaleEasing), targetScale = BACK_SCALE) +
        slideOutHorizontally(tween(GESTURE_MS, easing = GestureExitEasing)) { towardSwipe(swipeEdge, it) }
}
internal val predictivePopEnter: NavTransition.(Int) -> EnterTransition = { swipeEdge ->
    slideInHorizontally(tween(GESTURE_MS, easing = LinearEasing)) {
        -towardSwipe(swipeEdge, it / GESTURE_PARALLAX_DIVISOR)
    }
}

// Tabs swap in place ("fade through"): the old one fades out quickly while the new one fades in
// and settles from a touch smaller. The short overlap is at low opacity, so text never doubles up.
private val tabEnter: NavTransition.() -> EnterTransition = {
    fadeIn(tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_IN_DELAY_MS, easing = EmphasizedDecelerate)) +
        scaleIn(
            tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_IN_DELAY_MS, easing = EmphasizedDecelerate),
            initialScale = TAB_SCALE_FROM,
        )
}
private val tabExit: NavTransition.() -> ExitTransition = { fadeOut(tween(TAB_FADE_OUT_MS)) }

/**
 * App shell. The root stack holds [MainRoute] (the tabs and the floating nav, one opaque page)
 * and every pushed page. Opening Stats slides the whole tab page aside, nav bar included, and
 * back brings it in as one piece, so the nav bar never pops in over a page that is leaving.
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
    val tabsController = rememberNavController()
    var openContinue by remember { mutableStateOf(false) }
    LaunchedEffect(navController, deepLinks) {
        deepLinks.collect { link ->
            when (link) {
                is DeepLink.Title -> navController.navigate(TitleRoute(link.type.name, link.tmdbId, link.title))
                is DeepLink.Anime -> navController.navigate(AnimeDetailRoute(link.aniListId, link.title))
                DeepLink.Stats -> navController.navigate(StatsRoute)
                DeepLink.Calendar -> navController.navigate(CalendarRoute)
                DeepLink.Continue -> {
                    navController.popBackStack(MainRoute, inclusive = false)
                    openContinue = true
                }
            }
        }
    }
    val tabs = TopLevel.entries.filter {
        (it != TopLevel.MoviesTv || showMoviesTv) && (it != TopLevel.Anime || showAnime)
    }

    ExternalLinkHost(openInApp = { url -> navController.openInAppLink(url) }) {
        QuickActionsHost(
            onOpen = { target ->
                when (target) {
                    is QuickTarget.Title ->
                        navController.navigate(
                            TitleRoute(target.type.name, target.tmdbId, target.title, target.imageUrl),
                        )
                    is QuickTarget.Anime ->
                        navController.navigate(AnimeDetailRoute(target.aniListId, target.title, target.imageUrl))
                }
            },
            onShare = { target ->
                when (target) {
                    is QuickTarget.Title ->
                        navController.navigate(ShareRoute(ShareViewModel.SOURCE_TMDB, target.tmdbId, target.type.name))
                    is QuickTarget.Anime ->
                        navController.navigate(ShareRoute(ShareViewModel.SOURCE_ANILIST, target.aniListId))
                }
            },
            modifier = modifier,
        ) {
            RootContent(navController, tabsController, startTab, tabs, openContinue) { openContinue = it }
        }
    }
}

private val ANILIST_PAGE = Regex("""^https?://(?:www\.)?anilist\.co/(anime|manga)/(\d+)""")
private val TMDB_PAGE = Regex("""^https?://(?:www\.)?themoviedb\.org/(movie|tv)/(\d+)""")

/** Links to an anime, manga, movie or show open that page in the app. */
private fun NavController.openInAppLink(url: String): Boolean {
    ANILIST_PAGE.find(url)?.let { match ->
        navigate(AnimeDetailRoute(match.groupValues[2].toLong()))
        return true
    }
    TMDB_PAGE.find(url)?.let { match ->
        val type = if (match.groupValues[1] == "tv") MediaType.Tv else MediaType.Movie
        navigate(TitleRoute(type.name, match.groupValues[2].toLong(), ""))
        return true
    }
    return false
}

@Composable
private fun RootContent(
    navController: NavHostController,
    tabsController: NavHostController,
    startTab: StartTab,
    tabs: List<TopLevel>,
    openContinue: Boolean,
    setOpenContinue: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CompositionLocalProvider(LocalFloatingNavInset provides FloatingNavReservedSpace) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = MainRoute,
                        enterTransition = enter,
                        exitTransition = exit,
                        popEnterTransition = popEnter,
                        popExitTransition = popExit,
                        predictivePopEnterTransition = predictivePopEnter,
                        predictivePopExitTransition = predictivePopExit,
                    ) {
                        destination<MainRoute> {
                            MainTabs(
                                tabsController = tabsController,
                                navController = navController,
                                startTab = startTab,
                                tabs = tabs,
                                openContinue = openContinue,
                                onConsumeOpenContinue = { setOpenContinue(false) },
                            )
                        }
                        graph(navController)
                    }
                }
            }
        }
        SignInExpiredPrompt()
    }
}

/** The tabs in their own stack under the floating nav. Tab content shares the shell's animated scope. */
@Composable
private fun MainTabs(
    tabsController: NavHostController,
    navController: NavController,
    startTab: StartTab,
    tabs: List<TopLevel>,
    openContinue: Boolean,
    onConsumeOpenContinue: () -> Unit,
) {
    val backStackEntry by tabsController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val selected = tabs.indexOfFirst { tab ->
        destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
    }
    val navItems = tabs.map { FloatingNavItem(stringResource(it.label), it.icon, it.selectedIcon, it.glyph) }
    // A tab hidden in Settings while it's open: go back to Continue.
    LaunchedEffect(tabs, destination) {
        val hidden = TopLevel.entries - tabs.toSet()
        if (hidden.any { tab -> destination?.hasRoute(tab.routeClass) == true }) tabsController.showTab(ContinueRoute)
    }
    val consumeOpenContinue by rememberUpdatedState(onConsumeOpenContinue)
    LaunchedEffect(openContinue) {
        if (openContinue) {
            tabsController.showTab(ContinueRoute)
            consumeOpenContinue()
        }
    }
    val start = remember { startTab.route() }
    // The pill hides while you scroll down through any tab and comes back on scroll up (shared
    // behaviour, see ScrollChrome). A new tab always starts with it showing.
    val navScroll = rememberNavScrollBehavior()
    LaunchedEffect(selected) { navScroll.show() }
    Box(Modifier.fillMaxSize().nestedScroll(navScroll.nestedScrollConnection)) {
        NavHost(
            navController = tabsController,
            startDestination = start,
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit,
            // Swiping back from a tab to the start tab cross-fades with the finger.
            predictivePopEnterTransition = { fadeIn(tween(TAB_FADE_IN_MS, easing = LinearEasing)) },
            predictivePopExitTransition = { fadeOut(tween(TAB_FADE_IN_MS, easing = LinearEasing)) },
        ) {
            tabs(navController)
        }
        FloatingNavBar(
            items = navItems,
            selectedIndex = selected,
            onSelect = { index -> tabsController.showTab(tabs[index].route) },
            modifier = Modifier.align(Alignment.BottomCenter).hideOnScroll(navScroll),
        )
    }
}

private fun NavController.showTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun StartTab.route(): Any = when (this) {
    StartTab.Continue -> ContinueRoute
    StartTab.MoviesTv -> MoviesTvRoute
    StartTab.Anime -> AnimeRoute
    StartTab.Profile -> ProfileRoute
}

private fun NavGraphBuilder.graph(navController: NavController) {
    browsePages(navController)
    detailPages(navController)
    sectionPage(navController)
    settingsPages(navController)
    personPage(navController)
    animePage(navController)
    socialPages(navController)
    reviewPages(navController)
    timelinePages(navController)
}

private fun NavGraphBuilder.tabs(navController: NavController) {
    tab<ContinueRoute> {
        ContinueWatchingScreen(
            onOpenTitle = navController::openTitle,
            onOpenEpisode = { navController.navigate(EpisodeRoute(it.showTmdbId, it.season, it.number, it.showTitle)) },
        )
    }
    tab<MoviesTvRoute> {
        MoviesTvScreen(
            onOpenTitle = navController::openTitle,
            onOpenSearch = { navController.navigate(SearchRoute) },
            onOpenShelf = { type, shelf -> navController.navigate(MediaShelfRoute(type.name, shelf.name)) },
            onOpenBrowse = { type, genreId, genreName ->
                navController.navigate(MediaBrowseRoute(type.name, genreId, genreName))
            },
        )
    }
    tab<AnimeRoute> {
        AnimeScreen(
            onOpenAnime = navController::openAnime,
            onOpenBrowse = { shelf, genre, search ->
                navController.navigate(AnimeBrowseRoute(shelf?.name, genre, search))
            },
            onOpenMangaBrowse = { shelf, genre, search ->
                navController.navigate(AnimeBrowseRoute(shelf?.name, genre, search, manga = true))
            },
            onOpenSchedule = { navController.navigate(AnimeScheduleRoute) },
        )
    }
    tab<ProfileRoute> {
        ProfileScreen(
            onOpenTitle = navController::openTitle,
            onOpenSettings = { navController.navigate(SettingsRoute) },
            onOpenStats = { navController.navigate(StatsRoute) },
            onOpenLibrary = { navController.navigate(AniListLibraryRoute()) },
            onOpenList = { navController.navigate(ProfileListRoute(it.name)) },
            onOpenWatchlist = { navController.navigate(WatchlistRoute) },
            onOpenWatchlistEntry = navController::openWatchlistEntry,
            onOpenCommunity = { navController.navigate(CommunityRoute) },
            onOpenHistory = { navController.navigate(HistoryRoute) },
            onOpenCalendar = { navController.navigate(CalendarRoute) },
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
            onOpenSeason = { navController.navigate(it) },
            onOpenMovie = { id, title ->
                navController.navigate(TitleRoute(MediaType.Movie.name, id, title))
            },
            onBack = navController::navigateUp,
            onShare = { navController.navigate(ShareRoute(ShareViewModel.SOURCE_ANILIST, it)) },
            onOpenGenre = { genre, manga -> navController.navigate(AnimeBrowseRoute(genre = genre, manga = manga)) },
            onOpenTag = { tag, manga -> navController.navigate(AnimeBrowseRoute(tag = tag, manga = manga)) },
            onOpenReview = { navController.navigate(ReviewRoute(it)) },
            onWriteReview = { id, title -> navController.navigate(WriteReviewRoute(id, title)) },
            onOpenStaff = { person ->
                navController.navigate(
                    PersonRoute(PersonSource.AniList.name, person.id, person.name, person.profileUrl),
                )
            },
            onOpenCompany = { navController.navigate(CompanyRoute(it.kind.name, it.id, it.name)) },
            onOpenDiscussions = { id, title, manga -> navController.navigate(DiscussionsRoute(id, title, manga)) },
            onOpenUser = navController::openUser,
            onOpenSection = { navController.navigate(it) },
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

private fun NavGraphBuilder.settingsPages(navController: NavController) {
    destination<SettingsRoute> {
        SettingsScreen(
            onOpenCategory = { navController.navigate(SettingsCategoryRoute(it.name)) },
            onOpenAbout = { navController.navigate(AboutRoute) },
            onBack = navController::navigateUp,
        )
    }
    destination<SettingsCategoryRoute> { entry ->
        SettingsCategoryScreen(
            category = SettingsCategory.valueOf(entry.toRoute<SettingsCategoryRoute>().category),
            onBack = navController::navigateUp,
        )
    }
    destination<AboutRoute> { AboutScreen(onBack = navController::navigateUp) }
}

private fun NavGraphBuilder.detailPages(navController: NavController) {
    destination<AniListLibraryRoute> {
        LibraryScreen(
            onBack = navController::navigateUp,
            onOpen = { item ->
                // Anime and manga both have an in-app page.
                navController.navigate(AnimeDetailRoute(item.mediaId, item.title, item.coverUrl))
            },
        )
    }
    destination<StatsRoute> {
        StatsScreen(
            onBack = navController::navigateUp,
            onOpenPerson = {
                navController.navigate(PersonRoute(PersonSource.AniList.name, it.id, it.name, it.imageUrl))
            },
        )
    }
    destination<WatchlistRoute> {
        WatchlistScreen(
            onBack = navController::navigateUp,
            onOpen = navController::openWatchlistEntry,
            onAdd = { navController.navigate(SearchRoute) },
        )
    }
    destination<ProfileListRoute> {
        ProfileListScreen(onBack = navController::navigateUp, onOpenTitle = navController::openTitle)
    }
    destination<ShareRoute> { ShareScreen(onBack = navController::navigateUp) }
    destination<SearchRoute> {
        SearchScreen(
            onOpenTitle = navController::openTitle,
            onBack = navController::navigateUp,
            onOpenAnime = navController::openAnime,
            onOpenFilters = { scope, query -> navController.navigate(browseRoute(scope, query)) },
        )
    }
    destination<TitleRoute> {
        TitleScreen(
            onOpenTitle = navController::openTitle,
            onOpenEpisode = { id, season, number, title ->
                navController.navigate(EpisodeRoute(id, season, number, title))
            },
            onOpenSeason = { id, season, title ->
                navController.navigate(SeasonRoute(id, season, title))
            },
            onBack = navController::navigateUp,
            onShare = { type, id ->
                navController.navigate(ShareRoute(ShareViewModel.SOURCE_TMDB, id, type.name))
            },
            onOpenCompany = { navController.navigate(CompanyRoute(it.kind.name, it.id, it.name)) },
            onOpenGenre = { type, id, name -> navController.navigate(MediaBrowseRoute(type.name, id, name)) },
            onOpenPerson = { person ->
                navController.navigate(PersonRoute(PersonSource.Tmdb.name, person.id, person.name, person.profileUrl))
            },
            onOpenUser = navController::openUser,
            onOpenSection = navController::navigate,
        )
    }
    episodePages(navController)
}

/** One row of a title, anime or manga page in full. */
private fun NavGraphBuilder.sectionPage(navController: NavController) {
    destination<SectionRoute> { entry ->
        val route = entry.toRoute<SectionRoute>()
        val aniList = route.source == SECTION_ANILIST
        SectionScreen(
            onBack = navController::navigateUp,
            actions = SectionActions(
                onOpenTitle = navController::openTitle,
                onOpenAnime = { navController.navigate(AnimeDetailRoute(it.id, it.title, it.coverUrl)) },
                onOpenPerson = { person ->
                    val source = if (aniList) PersonSource.AniList else PersonSource.Tmdb
                    navController.navigate(PersonRoute(source.name, person.id, person.name, person.profileUrl))
                },
                onOpenCompany = { navController.navigate(CompanyRoute(it.kind.name, it.id, it.name)) },
                onOpenSeason = { season -> navController.navigate(SeasonRoute(route.id, season, route.title)) },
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
            ),
        )
    }
}

/** A show's season list and episode pages. */
private fun NavGraphBuilder.episodePages(navController: NavController) {
    destination<SeasonRoute> { entry ->
        val route = entry.toRoute<SeasonRoute>()
        SeasonScreen(
            onOpenEpisode = { season, episode ->
                navController.navigate(route.episode(season, episode))
            },
            onBack = navController::navigateUp,
        )
    }
    destination<EpisodeRoute> { entry ->
        val route = entry.toRoute<EpisodeRoute>()
        EpisodeScreen(
            onBack = navController::navigateUp,
            onOpenShow = {
                navController.navigate(TitleRoute(MediaType.Tv.name, route.showTmdbId, route.showTitle))
            },
            // The next episode replaces this one, so back still returns to where you came from.
            onOpenEpisode = { season, number ->
                navController.navigate(route.next(season, number)) {
                    popUpTo<EpisodeRoute> { inclusive = true }
                }
            },
            onOpenUser = navController::openUser,
        )
    }
}

/**
 * A root-stack page: opaque, with its own ember glow, so the page underneath never shows through
 * while one slides over the other. Exposes its [AnimatedContentScope] for shared elements.
 */
internal inline fun <reified T : Any> NavGraphBuilder.destination(
    crossinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        // Square at rest, rounded while the page moves (a card sliding in, or shrinking away on back).
        val corner by transition.animateDp(
            transitionSpec = { tween(GESTURE_MS, easing = LinearEasing) },
            label = "page-corner",
        ) {
            if (it == EnterExitState.Visible) 0.dp else PageCornerInMotion
        }
        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        shape = RoundedCornerShape(corner)
                        clip = corner > 0.dp
                        // A soft edge so the moving card reads above the page it uncovers.
                        shadowElevation = corner.toPx() * SHADOW_PER_CORNER
                    }
                    .background(MaterialTheme.colorScheme.background)
                    .emberGlow(),
            ) {
                content(entry)
            }
        }
    }
}

/**
 * A tab inside [MainTabs]. It keeps the shell's [LocalNavAnimatedScope], so a poster's shared
 * element runs when a title page is pushed over the shell, not when tabs swap.
 */
private inline fun <reified T : Any> NavGraphBuilder.tab(
    crossinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T> { entry -> content(entry) }
}

/** Your history and the calendar. */
private fun NavGraphBuilder.timelinePages(navController: NavController) {
    destination<CalendarRoute> {
        CalendarScreen(
            onBack = navController::navigateUp,
            onOpenAiring = { airing ->
                when {
                    airing.aniListId != null -> navController.openAnime(
                        airing.aniListId,
                        airing.title,
                        airing.posterUrl,
                    )
                    airing.showTmdbId != null && airing.season != null -> navController.navigate(
                        EpisodeRoute(airing.showTmdbId, airing.season, airing.episode, airing.title),
                    )
                }
            },
        )
    }
    destination<HistoryRoute> {
        HistoryScreen(
            onBack = navController::navigateUp,
            onOpenTitle = navController::openTitle,
            onOpenEpisode = { id, season, number, title ->
                navController.navigate(EpisodeRoute(id, season, number, title))
            },
        )
    }
}

private fun NavGraphBuilder.socialPages(navController: NavController) {
    destination<CommunityRoute> {
        CommunityScreen(
            onBack = navController::navigateUp,
            onOpenUser = navController::openUser,
            onOpenActivity = { navController.navigate(ActivityRoute(it)) },
            onOpenMedia = { navController.openMedia(it) },
        )
    }
    destination<UserRoute> {
        UserScreen(
            UserNav(
                onBack = navController::navigateUp,
                onOpenUser = navController::openUser,
                onOpenPeople = { user, followers ->
                    navController.navigate(PeopleRoute(user.source.name, user.id, user.name, followers))
                },
                onOpenTitle = navController::openTitle,
                onOpenLibraryItem = { item ->
                    navController.navigate(AnimeDetailRoute(item.mediaId, item.title, item.coverUrl))
                },
                onOpenList = { owner, list, mine ->
                    navController.navigate(TraktListRoute(owner.id, list.id, list.name, mine))
                },
                onOpenActivity = { navController.navigate(ActivityRoute(it)) },
                onOpenMedia = { navController.openMedia(it) },
            ),
        )
    }
    destination<PeopleRoute> { PeopleScreen(onBack = navController::navigateUp, onOpenUser = navController::openUser) }
    destination<TraktListRoute> {
        TraktListScreen(onBack = navController::navigateUp, onOpenTitle = navController::openTitle)
    }
    destination<DiscussionsRoute> {
        DiscussionsScreen(
            onBack = navController::navigateUp,
            onOpenThread = { id, title -> navController.navigate(ThreadRoute(id, title)) },
        )
    }
    destination<ThreadRoute> { ThreadScreen(onBack = navController::navigateUp, onOpenUser = navController::openUser) }
    destination<ActivityRoute> {
        ActivityScreen(
            onBack = navController::navigateUp,
            onOpenUser = navController::openUser,
            onOpenMedia = { navController.openMedia(it) },
        )
    }
}

private fun NavController.openUser(user: SocialUser) {
    navigate(UserRoute(user.source.name, user.id, user.name, user.avatarUrl))
}

private fun NavController.openWatchlistEntry(entry: WatchlistEntry) {
    when (entry.kind) {
        WatchKind.Movie, WatchKind.Show -> navigate(
            TitleRoute(
                type = (if (entry.kind == WatchKind.Movie) MediaType.Movie else MediaType.Tv).name,
                tmdbId = entry.id,
                title = entry.title,
                posterUrl = entry.posterUrl,
            ),
        )
        WatchKind.Anime, WatchKind.Manga -> navigate(AnimeDetailRoute(entry.id, entry.title, entry.posterUrl))
    }
}

/** Anime and manga from the feed open their page in the app, not on AniList's site. */
private fun NavController.openMedia(media: ActivityMedia) {
    navigate(AnimeDetailRoute(media.aniListId, media.title, media.coverUrl))
}

private fun NavController.openAnime(id: Long, title: String, coverUrl: String?) {
    navigate(AnimeDetailRoute(id, title, coverUrl))
}

private fun NavController.openTitle(item: MediaItem) {
    navigate(
        TitleRoute(
            type = item.type.name,
            tmdbId = item.tmdbId,
            title = item.title,
            posterUrl = item.posterUrl,
            backdropUrl = item.backdropUrl,
        ),
    )
}

/** The browse screen with every filter for a search scope, with the typed search filled in. */
private fun browseRoute(scope: SearchScope, query: String): Any {
    val text = query.takeIf { it.isNotBlank() }
    return when (scope) {
        SearchScope.Tv -> MediaBrowseRoute(MediaType.Tv.name, query = text)
        SearchScope.Anime -> AnimeBrowseRoute(query = text)
        SearchScope.Manga -> AnimeBrowseRoute(manga = true, query = text)
        SearchScope.Movies, SearchScope.All -> MediaBrowseRoute(MediaType.Movie.name, query = text)
    }
}

/** AniList reviews: one in full, and writing your own. Also a company's or studio's other titles. */
private fun NavGraphBuilder.reviewPages(navController: NavController) {
    destination<CompanyRoute> {
        CompanyScreen(
            onBack = navController::navigateUp,
            onOpenTitle = navController::openTitle,
            onOpenAnime = { navController.navigate(AnimeDetailRoute(it.aniListId, it.title, it.coverUrl)) },
            onOpenCompany = { navController.navigate(CompanyRoute(it.kind.name, it.id, it.name)) },
        )
    }
    destination<ReviewRoute> {
        ReviewScreen(
            onBack = navController::navigateUp,
            onOpenUser = navController::openUser,
            onOpenMedia = { id, _ -> navController.navigate(AnimeDetailRoute(id, "", null)) },
        )
    }
    destination<WriteReviewRoute> {
        WriteReviewScreen(
            onBack = navController::navigateUp,
            onOpenReview = { id ->
                navController.navigate(ReviewRoute(id)) { popUpTo<WriteReviewRoute> { inclusive = true } }
            },
        )
    }
}
