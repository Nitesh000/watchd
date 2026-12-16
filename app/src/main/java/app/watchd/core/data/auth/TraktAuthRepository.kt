package app.watchd.core.data.auth

import android.net.Uri
import app.watchd.BuildConfig
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktRevokeRequest
import app.watchd.core.network.trakt.TraktToken
import app.watchd.core.network.trakt.TraktTokenRequest
import java.security.SecureRandom
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface SignInResult {
    data object Success : SignInResult
    data object Cancelled : SignInResult
    data class Failed(val message: String?) : SignInResult
}

/**
 * Trakt OAuth (authorization-code flow through a Custom Tab). The redirect `watchd://auth/trakt`
 * comes back to MainActivity, which hands the URI to [completeSignIn].
 */
@Singleton
class TraktAuthRepository @Inject constructor(
    private val api: TraktApi,
    private val store: TraktAuthStore,
    private val progressDao: ProgressDao,
    private val historyDao: HistoryDao,
    private val clock: Clock,
) {
    val session: StateFlow<TraktSession?> = store.session
    val isConfigured: Boolean get() = BuildConfig.TRAKT_CLIENT_ID.isNotBlank() &&
        BuildConfig.TRAKT_CLIENT_SECRET.isNotBlank()

    private val refreshMutex = Mutex()
    private var pendingState: String? = null

    /** Builds the authorize URL and remembers the anti-CSRF state to check on return. */
    fun authorizeUrl(): Uri {
        val state = randomState().also { pendingState = it }
        return Uri.parse(TraktApi.AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", BuildConfig.TRAKT_CLIENT_ID)
            .appendQueryParameter("redirect_uri", BuildConfig.TRAKT_REDIRECT_URI)
            .appendQueryParameter("state", state)
            .build()
    }

    fun isAuthRedirect(uri: Uri?): Boolean =
        uri != null && uri.toString().startsWith(BuildConfig.TRAKT_REDIRECT_URI)

    @Suppress("TooGenericExceptionCaught")
    suspend fun completeSignIn(uri: Uri): SignInResult {
        val code = uri.getQueryParameter("code") ?: return SignInResult.Cancelled
        val expected = pendingState
        // State is only kept in memory; if the process died during sign-in we accept the code.
        if (expected != null && uri.getQueryParameter("state") != expected) {
            return SignInResult.Failed("State mismatch")
        }
        pendingState = null
        return try {
            val token = api.exchangeCode(tokenRequest(code = code, grantType = "authorization_code"))
            store.save(token.toSession(username = null))
            val username = runCatching { api.userSettings().user.username }.getOrNull()
            store.save(token.toSession(username))
            SignInResult.Success
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            SignInResult.Failed(e.message)
        }
    }

    /**
     * Refreshes the access token. Concurrent callers share one refresh; returns the new access
     * token, or null when the refresh token is no longer valid (the user is signed out).
     */
    suspend fun refresh(failedAccessToken: String?): String? = refreshMutex.withLock {
        val current = store.session.value ?: return null
        // Another request already refreshed while we waited for the lock.
        if (current.accessToken != failedAccessToken) return current.accessToken
        val token = runCatching {
            api.exchangeCode(tokenRequest(refreshToken = current.refreshToken, grantType = "refresh_token"))
        }.getOrNull()
        if (token == null) {
            signOutLocally()
            return null
        }
        store.save(token.toSession(current.username))
        token.accessToken
    }

    /** True when the token expires within a day; callers may refresh ahead of time. */
    fun needsRefreshSoon(): Boolean {
        val session = store.session.value ?: return false
        return session.expiresAt - clock.instant().epochSecond < ONE_DAY_SECONDS
    }

    suspend fun signOut() {
        store.session.value?.let { session ->
            runCatching {
                api.revoke(
                    TraktRevokeRequest(
                        session.accessToken,
                        BuildConfig.TRAKT_CLIENT_ID,
                        BuildConfig.TRAKT_CLIENT_SECRET,
                    ),
                )
            }
        }
        signOutLocally()
    }

    private suspend fun signOutLocally() {
        store.clear()
        progressDao.clearAll()
        historyDao.clear()
    }

    private fun tokenRequest(code: String? = null, refreshToken: String? = null, grantType: String) = TraktTokenRequest(
        code = code,
        refreshToken = refreshToken,
        clientId = BuildConfig.TRAKT_CLIENT_ID,
        clientSecret = BuildConfig.TRAKT_CLIENT_SECRET,
        redirectUri = BuildConfig.TRAKT_REDIRECT_URI,
        grantType = grantType,
    )

    private fun TraktToken.toSession(username: String?) = TraktSession(
        accessToken = accessToken,
        refreshToken = refreshToken,
        expiresAt = createdAt + expiresIn,
        username = username,
    )

    private fun randomState(): String {
        val bytes = ByteArray(STATE_BYTES).also { SecureRandom().nextBytes(it) }
        return Base64.UrlSafe.encode(bytes).trimEnd('=')
    }

    private companion object {
        const val STATE_BYTES = 24
        const val ONE_DAY_SECONDS = 86_400L
    }
}
