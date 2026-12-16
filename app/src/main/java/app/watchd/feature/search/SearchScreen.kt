package app.watchd.feature.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.model.MediaItem
import app.watchd.feature.movies.MediaPoster

private const val SKELETON_COUNT = 9

@Composable
fun SearchScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val voiceAvailable = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(viewModel::submit)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text(stringResource(R.string.movies_search_hint)) },
            singleLine = true,
            leadingIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            trailingIcon = {
                when {
                    query.isNotEmpty() -> IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                    voiceAvailable -> IconButton(onClick = {
                        voice.launch(
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                ),
                        )
                    }) { Icon(Icons.Rounded.Mic, contentDescription = stringResource(R.string.search_voice)) }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                viewModel.submit()
            }),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus),
        )

        when (val r = results) {
            SearchResults.Idle -> if (!viewModel.configured) {
                MessageState(
                    title = stringResource(R.string.tmdb_not_configured_title),
                    body = stringResource(R.string.tmdb_not_configured_body),
                )
            } else {
                RecentSearches(
                    recent,
                    onPick = viewModel::submit,
                    onRemove = viewModel::removeRecent,
                    onClear = viewModel::clearRecent,
                )
            }
            SearchResults.Loading -> ResultGrid { items(SKELETON_COUNT) { PosterSkeleton() } }
            is SearchResults.Error -> ErrorState(r.message, onRetry = { viewModel.submit() })
            is SearchResults.Success -> if (r.items.isEmpty()) {
                MessageState(
                    title = stringResource(R.string.search_no_results_title),
                    body = stringResource(R.string.search_no_results_body, r.query),
                    icon = Icons.Rounded.SearchOff,
                )
            } else {
                ResultGrid {
                    items(r.items, key = { "${it.type}-${it.tmdbId}" }) { item ->
                        MediaPoster(item, onOpenTitle = {
                            viewModel.submit(query)
                            onOpenTitle(it)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultGrid(content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

@Composable
private fun RecentSearches(
    recent: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) return
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ListItem(
                headlineContent = {
                    Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.titleSmall)
                },
                trailingContent = {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.search_clear_recent)) }
                },
            )
        }
        items(recent, key = { it }) { q ->
            ListItem(
                headlineContent = { Text(q) },
                leadingContent = { Icon(Icons.Rounded.History, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { onRemove(q) }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_remove_recent, q))
                    }
                },
                modifier = Modifier.clickable { onPick(q) }.animateItem(),
            )
        }
    }
}
