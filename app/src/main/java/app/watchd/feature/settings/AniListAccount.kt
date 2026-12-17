package app.watchd.feature.settings

import android.content.Context
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.data.auth.AniListAuthRepository
import app.watchd.core.data.auth.AniListSession
import app.watchd.core.data.settings.SettingsRepository
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** AniList sign-in and the progress sync switch, for Settings → Account. */
@HiltViewModel
class AniListAccountViewModel @Inject constructor(
    private val auth: AniListAuthRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    val configured: Boolean get() = auth.isConfigured
    val session: StateFlow<AniListSession?> = auth.session
    val syncProgress: StateFlow<Boolean> = settings.settings.map { it.syncAniListProgress }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    fun signIn(context: Context) {
        viewModelScope.launch { CustomTabsIntent.Builder().build().launchUrl(context, auth.authorizeUrl()) }
    }

    fun signOut() {
        viewModelScope.launch { auth.signOut() }
    }

    fun setSyncProgress(enabled: Boolean) {
        viewModelScope.launch { settings.setSyncAniListProgress(enabled) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

internal fun LazyListScope.aniListAccountItems(viewModel: AniListAccountViewModel) {
    if (!viewModel.configured) return
    item(key = "anilist-account") { AniListAccountRow(viewModel) }
    item(key = "anilist-sync") { AniListSyncRow(viewModel) }
}

@Composable
private fun AniListAccountRow(viewModel: AniListAccountViewModel) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val current = session
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                AsyncImage(
                    model = current?.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp),
                )
            }
        },
        headlineContent = { Text(stringResource(R.string.anilist_account)) },
        supportingContent = {
            Text(
                when {
                    current == null -> stringResource(R.string.anilist_account_summary)
                    current.name != null -> stringResource(R.string.settings_signed_in_as, current.name)
                    else -> stringResource(R.string.settings_signed_in)
                },
            )
        },
        trailingContent = {
            if (current == null) {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { viewModel.signIn(context) }) {
                    Text(stringResource(R.string.settings_sign_in))
                }
            } else {
                OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::signOut) {
                    Text(stringResource(R.string.settings_sign_out))
                }
            }
        },
    )
}

@Composable
private fun AniListSyncRow(viewModel: AniListAccountViewModel) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val enabled by viewModel.syncProgress.collectAsStateWithLifecycle()
    if (session == null) return
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(stringResource(R.string.anilist_sync_progress)) },
        supportingContent = { Text(stringResource(R.string.anilist_sync_progress_summary)) },
        trailingContent = { Switch(checked = enabled, onCheckedChange = viewModel::setSyncProgress) },
    )
}
