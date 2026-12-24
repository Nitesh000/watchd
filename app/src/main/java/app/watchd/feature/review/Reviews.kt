package app.watchd.feature.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.anime.AniListReviews
import app.watchd.core.data.anime.ReviewDetail
import app.watchd.core.data.anime.ReviewRules
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.discussion.SpoilerButton
import app.watchd.feature.discussion.withSpoilerChips
import app.watchd.navigation.ReviewRoute
import app.watchd.navigation.WriteReviewRoute
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewUiState(
    val review: ReviewDetail? = null,
    val failed: Boolean = false,
    val revealed: Boolean = false,
    val voting: Boolean = false,
    val voteFailed: Boolean = false,
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val reviews: AniListReviews,
) : ViewModel() {
    private val id = savedStateHandle.toRoute<ReviewRoute>().id
    val signedIn get() = reviews.signedIn
    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        viewModelScope.launch {
            val review = runCatching { reviews.review(id) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            _state.update { if (review != null) it.copy(review = review) else it.copy(failed = true) }
        }
    }

    fun reveal() = _state.update { it.copy(revealed = true) }

    fun consumeVoteFailed() = _state.update { it.copy(voteFailed = false) }

    /** Tapping your current vote again takes it back. */
    fun vote(up: Boolean) {
        val review = _state.value.review ?: return
        if (_state.value.voting) return
        val target = if (up) 1 else -1
        val next = if (review.mine == target) 0 else target
        _state.update { it.copy(voting = true) }
        viewModelScope.launch {
            val saved = runCatching { reviews.rate(review, next) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            _state.update {
                if (saved !=
                    null
                ) {
                    it.copy(review = saved, voting = false)
                } else {
                    it.copy(voting = false, voteFailed = true)
                }
            }
        }
    }
}

/** One AniList review in full, with helpful / not helpful votes. */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onOpenMedia: (id: Long, manga: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.review_vote_failed)
    LaunchedEffect(state.voteFailed) {
        if (state.voteFailed) {
            viewModel.consumeVoteFailed()
            snackbar.show(failedText, SnackbarTone.Error)
        }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = { BrowseTopBar(stringResource(R.string.review_title), onBack, scrollBehavior) },
    ) { padding ->
        val review = state.review
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        PaddingValues(
                            start = ScreenGutter,
                            end = ScreenGutter,
                            top = padding.calculateTopPadding() + 4.dp,
                            bottom = padding.calculateBottomPadding() + 32.dp,
                        ),
                    )
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when {
                    state.failed -> ErrorState(null, viewModel::load)
                    review == null -> SkeletonBox(
                        Modifier.fillMaxWidth().height(320.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                    else -> ReviewBody(
                        review = review,
                        revealed = state.revealed,
                        canVote = viewModel.signedIn && !state.voting,
                        onReveal = viewModel::reveal,
                        onVote = viewModel::vote,
                        onOpenUser = onOpenUser,
                        onOpenMedia = onOpenMedia,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewBody(
    review: ReviewDetail,
    revealed: Boolean,
    canVote: Boolean,
    onReveal: () -> Unit,
    onVote: (up: Boolean) -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onOpenMedia: (id: Long, manga: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        review.mediaTitle?.let { title ->
            Surface(
                onClick = { review.mediaId?.let { onOpenMedia(it, review.manga) } },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        Text(review.summary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        ReviewAuthor(review, onOpenUser)
        val body = if (revealed) review.bodySpoiler ?: review.body else review.body
        Text(withSpoilerChips(body), style = MaterialTheme.typography.bodyLarge)
        if (review.bodySpoiler != null && !revealed) SpoilerButton(onReveal)
        VoteBar(review, canVote, onVote)
    }
}

@Composable
private fun ReviewAuthor(review: ReviewDetail, onOpenUser: (SocialUser) -> Unit) {
    val locale = currentLocale()
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        review.author?.let { author ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(onClick = { onOpenUser(author) }, shape = CircleShape, color = Color.Transparent) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 20.dp)) {
                        AsyncImage(author.avatarUrl, null, modifier = Modifier.size(36.dp).clip(CircleShape))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(author.name, style = MaterialTheme.typography.titleSmall)
                            review.createdAt?.let {
                                Text(
                                    formatter.format(it.atZone(ZoneId.systemDefault())),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        review.score?.let {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    stringResource(R.string.anime_review_score, it),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** "Was this helpful?" with toggling thumbs that show the counts. */
@Composable
private fun VoteBar(review: ReviewDetail, enabled: Boolean, onVote: (up: Boolean) -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.review_helpful), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoteToggle(Symbols.ThumbUp, review.upVotes, review.mine > 0, enabled, R.string.review_vote_up) {
                    onVote(true)
                }
                VoteToggle(Symbols.ThumbDown, review.downVotes, review.mine < 0, enabled, R.string.review_vote_down) {
                    onVote(false)
                }
            }
        }
    }
}

@Composable
private fun VoteToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    checked: Boolean,
    enabled: Boolean,
    label: Int,
    onClick: () -> Unit,
) {
    ToggleButton(checked = checked, onCheckedChange = { onClick() }, enabled = enabled) {
        Icon(icon, contentDescription = stringResource(label), modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text("$count")
    }
}

data class WriteReviewUiState(
    val summary: String = "",
    val body: String = "",
    val score: Int = DEFAULT_SCORE,
    val posting: Boolean = false,
    val failed: String? = null,
    val postedId: Long? = null,
) {
    val canPost: Boolean
        get() = !posting &&
            summary.trim().length in ReviewRules.SUMMARY_MIN..ReviewRules.SUMMARY_MAX &&
            body.trim().length >= ReviewRules.BODY_MIN
}

private const val DEFAULT_SCORE = 70

@HiltViewModel
class WriteReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val reviews: AniListReviews,
) : ViewModel() {
    val route = savedStateHandle.toRoute<WriteReviewRoute>()
    private val _state = MutableStateFlow(WriteReviewUiState())
    val state: StateFlow<WriteReviewUiState> = _state.asStateFlow()

    fun summary(text: String) = _state.update { it.copy(summary = text.take(ReviewRules.SUMMARY_MAX)) }

    fun body(text: String) = _state.update { it.copy(body = text) }

    fun score(value: Int) = _state.update { it.copy(score = value.coerceIn(0, ReviewRules.SCORE_MAX)) }

    fun consumeFailed() = _state.update { it.copy(failed = null) }

    fun post() {
        val s = _state.value
        if (!s.canPost) return
        _state.update { it.copy(posting = true) }
        viewModelScope.launch {
            runCatching { reviews.write(route.mediaId, s.summary.trim(), s.body.trim(), s.score) }
                .onSuccess { id -> _state.update { it.copy(posting = false, postedId = id) } }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    _state.update { it.copy(posting = false, failed = e.message.orEmpty()) }
                }
        }
    }
}

/** Write an AniList review: a one-line summary, the review itself and a score out of 100. */
@Composable
fun WriteReviewScreen(
    onBack: () -> Unit,
    onOpenReview: (reviewId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WriteReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.review_post_failed)
    val posted by rememberUpdatedState(onOpenReview)
    LaunchedEffect(state.postedId) { state.postedId?.let { posted(it) } }
    LaunchedEffect(state.failed) {
        state.failed?.let {
            viewModel.consumeFailed()
            snackbar.show(if (it.isBlank()) failedText else "$failedText $it", SnackbarTone.Error)
        }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = { BrowseTopBar(stringResource(R.string.review_write), onBack, scrollBehavior) },
    ) { padding ->
        WriteReviewForm(
            title = viewModel.route.title,
            state = state,
            onSummary = viewModel::summary,
            onBody = viewModel::body,
            onScore = viewModel::score,
            onPost = viewModel::post,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                )
                .navigationBarsPadding()
                .imePadding(),
        )
    }
}

@Composable
internal fun WriteReviewForm(
    title: String,
    state: WriteReviewUiState,
    onSummary: (String) -> Unit,
    onBody: (String) -> Unit,
    onScore: (Int) -> Unit,
    onPost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (title.isNotBlank()) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = state.summary,
            onValueChange = onSummary,
            label = { Text(stringResource(R.string.review_summary)) },
            supportingText = {
                Text(
                    stringResource(
                        R.string.review_summary_hint,
                        state.summary.trim().length,
                        ReviewRules.SUMMARY_MIN,
                        ReviewRules.SUMMARY_MAX,
                    ),
                )
            },
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.body,
            onValueChange = onBody,
            label = { Text(stringResource(R.string.review_body)) },
            supportingText = {
                val left = (ReviewRules.BODY_MIN - state.body.trim().length).coerceAtLeast(0)
                Text(
                    if (left > 0) {
                        pluralStringResource(R.plurals.review_body_left, left, left)
                    } else {
                        stringResource(R.string.review_body_ready)
                    },
                )
            },
            minLines = BODY_LINES,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        )
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.review_score),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.anime_review_score, state.score),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
            }
            Slider(
                value = state.score.toFloat(),
                onValueChange = { onScore(it.roundToInt()) },
                valueRange = 0f..ReviewRules.SCORE_MAX.toFloat(),
            )
        }
        Text(
            stringResource(R.string.review_spoiler_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onPost,
            enabled = state.canPost,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(stringResource(if (state.posting) R.string.review_posting else R.string.review_post))
        }
    }
}

private const val BODY_LINES = 10

/** "Write a review" beside the Reviews heading on a title's page. */
@Composable
fun WriteReviewButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = modifier) {
        Icon(Symbols.Edit, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.review_write))
    }
}
