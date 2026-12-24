package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.navigation.PeopleRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val SKELETON_ROWS = 8

/** Null while loading; failure is an empty [Result]. */
@HiltViewModel
class PeopleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val social: SocialRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<PeopleRoute>()
    val followers = route.followers
    val name = route.name
    private val user = SocialUser(SocialSource.valueOf(route.source), route.id, route.name, null)

    private val _people = MutableStateFlow<Result<List<SocialUser>>?>(null)
    val people: StateFlow<Result<List<SocialUser>>?> = _people.asStateFlow()

    init {
        load()
    }

    fun load() {
        _people.value = null
        viewModelScope.launch {
            _people.value = runCatching { if (followers) social.followers(user) else social.following(user) }
        }
    }
}

/** Who someone follows, or who follows them. */
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PeopleViewModel = hiltViewModel(),
) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val title = stringResource(if (viewModel.followers) R.string.social_followers else R.string.social_following)
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            BrowseTopBar(
                if (viewModel.name.isBlank()) {
                    title
                } else {
                    stringResource(
                        R.string.social_people_title,
                        title,
                        viewModel.name,
                    )
                },
                onBack,
                scrollBehavior,
            )
        },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = people,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val result = people
                val list = result?.getOrNull()
                when {
                    result == null -> items(SKELETON_ROWS) {
                        SkeletonBox(Modifier.fillMaxWidth().height(64.dp), shape = MaterialTheme.shapes.large)
                    }
                    list == null -> item { ErrorState(message = null, onRetry = viewModel::load) }
                    list.isEmpty() -> item {
                        MessageState(
                            title = stringResource(R.string.social_nobody),
                            body = stringResource(R.string.social_nobody_body),
                            icon = TagSymbols.Groups,
                        )
                    }
                    else -> items(list, key = { it.id }) { UserRow(it, onClick = { onOpenUser(it) }) }
                }
            }
        }
    }
}
