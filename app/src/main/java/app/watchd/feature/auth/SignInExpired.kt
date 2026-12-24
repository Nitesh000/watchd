package app.watchd.feature.auth

import android.net.Uri
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.data.auth.AniListAuthRepository
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.designsystem.icon.Symbols
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** An account whose saved sign-in expired or was refused. */
enum class ExpiredAccount(@param:StringRes val title: Int, @param:StringRes val body: Int) {
    Trakt(R.string.expired_trakt_title, R.string.expired_trakt_body),
    AniList(R.string.expired_anilist_title, R.string.expired_anilist_body),
}

@HiltViewModel
class SignInExpiredViewModel @Inject constructor(
    private val trakt: TraktAuthRepository,
    private val aniList: AniListAuthRepository,
) : ViewModel() {
    /** The account to ask about first, or null when every sign-in is fine. */
    val expired: StateFlow<ExpiredAccount?> = combine(trakt.expired, aniList.expired) { traktExpired, aniListExpired ->
        when {
            traktExpired -> ExpiredAccount.Trakt
            aniListExpired -> ExpiredAccount.AniList
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The sign-in page. The prompt stays until the sign-in succeeds or the user says not now. */
    suspend fun signInUrl(account: ExpiredAccount): Uri = when (account) {
        ExpiredAccount.Trakt -> trakt.authorizeUrl()
        ExpiredAccount.AniList -> aniList.authorizeUrl()
    }

    fun dismiss(account: ExpiredAccount) {
        viewModelScope.launch {
            when (account) {
                ExpiredAccount.Trakt -> trakt.dismissExpired()
                ExpiredAccount.AniList -> aniList.dismissExpired()
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * Asks the user to sign in again when Trakt or AniList ended their sign-in, wherever they are in
 * the app. The question survives restarts, so a sign-in that expired during a background sync is
 * asked about the next time the app opens.
 */
@Composable
fun SignInExpiredPrompt(viewModel: SignInExpiredViewModel = hiltViewModel()) {
    val account by viewModel.expired.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    account?.let { expired ->
        SignInExpiredDialog(
            account = expired,
            onSignIn = {
                scope.launch { CustomTabsIntent.Builder().build().launchUrl(context, viewModel.signInUrl(expired)) }
            },
            onDismiss = { viewModel.dismiss(expired) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SignInExpiredDialog(account: ExpiredAccount, onSignIn: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Symbols.AccountCircle, contentDescription = null) },
        title = { Text(stringResource(account.title)) },
        text = { Text(stringResource(account.body)) },
        confirmButton = {
            TextButton(onClick = onSignIn, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.expired_sign_in))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.expired_not_now))
            }
        },
    )
}
