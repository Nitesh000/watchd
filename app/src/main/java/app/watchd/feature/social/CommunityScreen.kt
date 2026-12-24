package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LOAD_AHEAD = 3
private const val SKELETON_ROWS = 4

/** Find people, post a status, and read what the people you follow are up to. */
@Composable
fun CommunityScreen(
    onBack: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onOpenActivity: (Long) -> Unit,
    onOpenMedia: (ActivityMedia) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommunityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val event by viewModel.events.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val seenStories by viewModel.seenStories.collectAsStateWithLifecycle()
    var openStory by rememberSaveable { mutableStateOf<Int?>(null) }
    val storyGroups = stories
    val storyIndex = openStory
    if (storyGroups != null && storyIndex != null && storyIndex in storyGroups.indices) {
        StoryViewer(
            groups = storyGroups,
            startGroup = storyIndex,
            seen = seenStories,
            actions = StoryActions(
                onSeen = viewModel::markStorySeen,
                onLike = viewModel::toggleStoryLike,
                onOpenMedia = {
                    openStory = null
                    onOpenMedia(it)
                },
                onOpenActivity = {
                    openStory = null
                    onOpenActivity(it)
                },
                onOpenUser = {
                    openStory = null
                    onOpenUser(it)
                },
            ),
            onDismiss = { openStory = null },
        )
    }
    val snackbar = remember { SnackbarHostState() }
    val posted = stringResource(R.string.social_posted)
    val failed = stringResource(R.string.social_post_failed)
    LaunchedEffect(event) {
        val e = event ?: return@LaunchedEffect
        viewModel.consumeEvent()
        if (e ==
            CommunityEvent.Posted
        ) {
            snackbar.show(posted, SnackbarTone.Success)
        } else {
            snackbar.show(failed, SnackbarTone.Error)
        }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    val listState = rememberLazyListState()
    val showFeed = state.results == null && !state.searching && state.source == SocialSource.AniList
    LaunchedEffect(listState, showFeed) {
        if (!showFeed) return@LaunchedEffect
        snapshotFlow {
            listState.layoutInfo.let {
                (it.visibleItemsInfo.lastOrNull()?.index ?: 0) >=
                    it.totalItemsCount - LOAD_AHEAD
            }
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) viewModel.loadMore() }
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = {
            BrowseTopBar(
                title = stringResource(R.string.social_community),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                search = state.query,
                onSearchChange = viewModel::setQuery,
                searchHint = stringResource(R.string.social_search_hint),
            )
        },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::refresh,
            dataKey = if (viewModel.aniListSignedIn) feed else state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.searching -> skeletonRows()
                    state.results != null -> searchResults(state.results.orEmpty(), onOpenUser)
                    else -> {
                        item(key = "me") { YouRow(state.me, onOpenUser) }
                        if (viewModel.aniListSignedIn && viewModel.traktSignedIn) {
                            item(key = "source") {
                                PillToggle(
                                    options = listOf(
                                        stringResource(R.string.profile_source_anilist),
                                        stringResource(R.string.profile_source_trakt),
                                    ),
                                    selectedIndex = if (state.source == SocialSource.AniList) 0 else 1,
                                    onSelect = {
                                        viewModel.setSource(
                                            if (it ==
                                                0
                                            ) {
                                                SocialSource.AniList
                                            } else {
                                                SocialSource.Trakt
                                            },
                                        )
                                    },
                                    fill = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        when {
                            !viewModel.aniListSignedIn && !viewModel.traktSignedIn -> item(key = "signin") {
                                MessageState(
                                    title = stringResource(R.string.social_sign_in_title),
                                    body = stringResource(
                                        if (LocalDisplayPrefs.current.anime) {
                                            R.string.social_sign_in_body
                                        } else {
                                            R.string.social_sign_in_body_trakt
                                        },
                                    ),
                                    icon = TagSymbols.Groups,
                                )
                            }
                            state.source == SocialSource.AniList && viewModel.aniListSignedIn ->
                                aniListFeed(
                                    feed,
                                    state.posting,
                                    viewModel,
                                    onOpenUser,
                                    onOpenActivity,
                                    onOpenMedia,
                                    stories = { StoriesRow(stories, seenStories, onOpen = { openStory = it }) },
                                )
                            else -> traktCircle(state, onOpenUser)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouRow(me: List<SocialUser>, onOpenUser: (SocialUser) -> Unit) {
    if (me.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        me.forEach { user ->
            Surface(
                onClick = { onOpenUser(user) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(user.avatarUrl, user.name, size = 32.dp)
                    Text(
                        stringResource(R.string.social_your_profile, SourceLabel(user.source)),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.skeletonRows() {
    items(SKELETON_ROWS) { SkeletonBox(Modifier.fillMaxWidth().height(64.dp), shape = MaterialTheme.shapes.large) }
}

private fun LazyListScope.searchResults(results: List<SocialUser>, onOpenUser: (SocialUser) -> Unit) {
    if (results.isEmpty()) {
        item(key = "none") {
            MessageState(
                title = stringResource(R.string.social_no_people),
                body = stringResource(R.string.social_no_people_body),
                icon = Symbols.SearchOff,
            )
        }
    }
    items(results, key = { "${it.source}:${it.id}" }) { UserRow(it, onClick = { onOpenUser(it) }) }
}

@Suppress("LongParameterList")
private fun LazyListScope.aniListFeed(
    feed: Feed,
    posting: Boolean,
    viewModel: CommunityViewModel,
    onOpenUser: (SocialUser) -> Unit,
    onOpenActivity: (Long) -> Unit,
    onOpenMedia: (ActivityMedia) -> Unit,
    stories: @Composable () -> Unit,
) {
    item(key = "stories") { stories() }
    item(key = "composer") {
        Composer(hint = stringResource(R.string.social_status_hint), sending = posting, onSend = viewModel::post)
    }
    activityItems(feed, onOpenUser, onOpenActivity, onOpenMedia, viewModel::toggleLike, viewModel::refreshFeed)
}

/** Activity cards with skeletons, an empty state and a retry row; shared by Community and profiles. */
@Suppress("LongParameterList")
internal fun LazyListScope.activityItems(
    feed: Feed,
    onOpenUser: (SocialUser) -> Unit,
    onOpenActivity: (Long) -> Unit,
    onOpenMedia: (ActivityMedia) -> Unit,
    onLike: (Long) -> Unit,
    onRetry: () -> Unit,
) {
    items(feed.items, key = { "activity:${it.id}" }) { activity ->
        ActivityCard(
            activity = activity,
            onOpenUser = onOpenUser,
            onOpenMedia = { activity.media?.let(onOpenMedia) },
            onLike = { onLike(activity.id) },
            onOpen = { onOpenActivity(activity.id) },
        )
    }
    when {
        feed.failed -> item(key = "failed") {
            MessageState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRetry,
            )
        }
        feed.loading || feed.initial -> items(2, key = { "feed-skeleton-$it" }) {
            SkeletonBox(Modifier.fillMaxWidth().height(140.dp), shape = MaterialTheme.shapes.extraLarge)
        }
        feed.items.isEmpty() -> item(key = "empty") {
            MessageState(
                title = stringResource(R.string.social_feed_empty),
                body = stringResource(R.string.social_feed_empty_body),
                icon = TagSymbols.Forum,
            )
        }
    }
}

private fun LazyListScope.traktCircle(state: CommunityUiState, onOpenUser: (SocialUser) -> Unit) {
    peopleSection("following", R.plurals.social_following_count, state.traktFollowing, onOpenUser)
    peopleSection("followers", R.plurals.social_followers_count, state.traktFollowers, onOpenUser)
    item(key = "trakt-note") {
        Text(
            stringResource(R.string.social_trakt_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }
}

private fun LazyListScope.peopleSection(
    key: String,
    title: Int,
    people: List<SocialUser>?,
    onOpenUser: (SocialUser) -> Unit,
) {
    item(key = "$key-header") {
        Text(
            if (people == null) "" else pluralStringResource(title, people.size, people.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
    }
    if (people == null) {
        skeletonRows()
    } else {
        items(people, key = { "$key:${it.id}" }) { UserRow(it, onClick = { onOpenUser(it) }) }
    }
}
