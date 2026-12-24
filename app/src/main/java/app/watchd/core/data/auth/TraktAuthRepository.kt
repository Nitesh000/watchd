package app.watchd.core.data.auth

import android.net.Uri
import app.watchd.BuildConfig
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktRevokeRequest
import app.watchd.core.network.trakt.TraktToken
import app.watchd.core.network.trakt.TraktTokenRequest
import app.watchd.core.network.trakt.TraktUser
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface SignInResult {
    data object Success : SignInResult
    data object Cancelled : SignInResult

    /** The redirect came back with no matching sign-in started on this device. */
    data object Expired : SignInResult
    data class Failed(val message: String?) : SignInResult
}

/**
 * Trakt OAuth: the authorization-code flow with PKCE, through a Custom Tab. The redirect
 * `watchd://auth/trakt` comes back to MainActivity, which hands the URI to [completeSignIn].
 * Only a client ID is needed. A client secret is sent too if the build has one, for Trakt apps
 * created before PKCE.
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
    val isConfigured: Boolean get() = BuildConfig.TRAKT_CLIENT_ID.isNotBlank()

    private val clientSecret: String? get() = BuildConfig.TRAKT_CLIENT_SECRET.ifBlank { null }

    private val refreshMutex = Mutex()
    private var pending: PendingSignIn? = null

    /**
     * Builds the authorize URL with a fresh anti-CSRF state and PKCE challenge. Both are kept in
     * memory and in the auth store, to check and use when the redirect comes back.
     */
    fun authorizeUrl(): Uri {
        val sign = PendingSignIn(state = Pkce.randomToken(STATE_BYTES), codeVerifier = Pkce.newVerifier())
        pending = sign
        store.savePending(sign)
        return Uri.parse(TraktApi.AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", BuildConfig.TRAKT_CLIENT_ID)
            .appendQueryParameter("redirect_uri", BuildConfig.TRAKT_REDIRECT_URI)
            .appendQueryParameter("state", sign.state)
            .appendQueryParameter("code_challenge", Pkce.challenge(sign.codeVerifier))
            .appendQueryParameter("code_challenge_method", Pkce.METHOD)
            .build()
    }

    /**
     * True for the https App Link and for the watchd:// link the website's fallback page forwards to.
     * Either way the token exchange sends [BuildConfig.TRAKT_REDIRECT_URI], the URI Trakt redirected to.
     */
    fun isAuthRedirect(uri: Uri?): Boolean {
        val link = uri?.toString() ?: return false
        return link.startsWith(BuildConfig.TRAKT_REDIRECT_URI) || link.startsWith(FALLBACK_REDIRECT_URI)
    }

    @Suppress("TooGenericExceptionCaught")
    suspend fun completeSignIn(uri: Uri): SignInResult {
        val code = uri.getQueryParameter("code") ?: return redirectError(uri) ?: SignInResult.Cancelled
        // From memory, or from the store if the process was killed while the Custom Tab was open.
        val expected = pending ?: store.pending()
            ?: return SignInResult.Expired
        if (uri.getQueryParameter("state") != expected.state) {
            return SignInResult.Failed("State mismatch")
        }
        pending = null
        store.clearPending()
        return try {
            val token = api.exchangeCode(
                tokenRequest(code = code, codeVerifier = expected.codeVerifier, grantType = "authorization_code"),
            )
            store.save(token.toSession(user = null))
            val user = runCatching { api.userSettings().user }.getOrNull()
            store.save(token.toSession(user))
            SignInResult.Success
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            SignInResult.Failed(oauthError(e))
        } catch (e: Exception) {
            SignInResult.Failed(e.message)
        }
    }

    /**
     * The result for a redirect that carries an OAuth error, or null when it doesn't. access_denied is
     * the user pressing "No"; anything else (such as an app nobody may sign in to) is worth showing.
     */
    private suspend fun redirectError(uri: Uri): SignInResult? {
        val error = uri.getQueryParameter("error") ?: return null
        pending = null
        store.clearPending()
        return if (error == "access_denied") {
            SignInResult.Cancelled
        } else {
            SignInResult.Failed(uri.getQueryParameter("error_description") ?: error)
        }
    }

    /**
     * Refreshes the access token. Concurrent callers share one refresh; returns the new access
     * token, or null when it couldn't. When Trakt refuses the refresh token the sign-in has
     * expired: the user is signed out and [expired] asks them to sign in again. A network failure
     * keeps the session, so the next request tries again.
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun refresh(failedAccessToken: String?): String? = refreshMutex.withLock {
        val current = store.session.value ?: return null
        // Another request already refreshed while we waited for the lock.
        if (current.accessToken != failedAccessToken) return current.accessToken
        val token = try {
            api.exchangeCode(tokenRequest(refreshToken = current.refreshToken, grantType = "refresh_token"))
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            if (e.code() in REFUSED) expire()
            return null
        } catch (e: Exception) {
            // Offline or Trakt is down: keep the session, so a later request refreshes again.
            android.util.Log.w(TAG, "Trakt token refresh failed; keeping the sign-in", e)
            return null
        }
        store.save(
            current.copy(
                accessToken = token.accessToken,
                refreshToken = token.refreshToken,
                expiresAt = token.createdAt + token.expiresIn,
            ),
        )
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
                        token = session.accessToken,
                        clientId = BuildConfig.TRAKT_CLIENT_ID,
                        clientSecret = clientSecret,
                    ),
                )
            }
        }
        signOutLocally()
    }

    /** True after Trakt refused the saved sign-in; cleared by signing in again or [dismissExpired]. */
    val expired: StateFlow<Boolean> = store.expired

    suspend fun dismissExpired() = store.dismissExpired()

    private suspend fun expire() {
        store.markExpired()
        progressDao.clearAll()
        historyDao.clear()
    }

    private suspend fun signOutLocally() {
        store.clear()
        progressDao.clearAll()
        historyDao.clear()
    }

    private fun tokenRequest(
        code: String? = null,
        codeVerifier: String? = null,
        refreshToken: String? = null,
        grantType: String,
    ) = TraktTokenRequest(
        code = code,
        refreshToken = refreshToken,
        clientId = BuildConfig.TRAKT_CLIENT_ID,
        clientSecret = clientSecret,
        codeVerifier = codeVerifier,
        redirectUri = BuildConfig.TRAKT_REDIRECT_URI,
        grantType = grantType,
    )

    /** Trakt answers OAuth failures with `{"error": ..., "error_description": ...}`; show that, not "HTTP 400". */
    private fun oauthError(e: retrofit2.HttpException): String {
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val description = OAUTH_FIELD.findAll(body).associate { it.groupValues[1] to it.groupValues[2] }
        val detail = description["error_description"] ?: description["error"]
        return listOfNotNull("HTTP ${e.code()}", detail).joinToString(": ")
    }

    /** Refreshes the stored name and avatar from Trakt; failures keep what's stored. */
    suspend fun refreshProfile() {
        val current = store.session.value ?: return
        val settings = runCatching { api.userSettings() }.getOrNull() ?: return
        val user = settings.user
        store.save(
            current.copy(
                username = user.username,
                displayName = user.name?.takeIf { it.isNotBlank() },
                avatarUrl = user.images?.avatar?.full,
                coverUrl = (settings.account?.coverImage ?: user.vipCoverImage)?.takeIf { it.isNotBlank() },
                vip = user.vip,
            ),
        )
    }

    private fun TraktToken.toSession(user: TraktUser?) = TraktSession(
        accessToken = accessToken,
        refreshToken = refreshToken,
        expiresAt = createdAt + expiresIn,
        username = user?.username,
        displayName = user?.name?.takeIf { it.isNotBlank() },
        avatarUrl = user?.images?.avatar?.full,
        vip = user?.vip ?: false,
    )

    private companion object {
        /** Token-endpoint answers that mean the refresh token is no longer valid. */
        val REFUSED = setOf(400, 401, 403)
        const val TAG = "TraktAuth"
        const val STATE_BYTES = 24
        const val FALLBACK_REDIRECT_URI = "watchd://auth/trakt"
        const val ONE_DAY_SECONDS = 86_400L
        val OAUTH_FIELD = Regex(""""(error|error_description)"\s*:\s*"([^"]*)"""")
    }
}
