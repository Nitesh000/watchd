package app.watchd.core.data.auth

import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.watchd.BuildConfig
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.di.AniListAuthPreferences
import app.watchd.core.di.ApplicationScope
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.GraphQlRequest
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AniListSession(
    val accessToken: String,
    /** Epoch seconds. AniList tokens last a year and can't be refreshed: the user signs in again. */
    val expiresAt: Long,
    val userId: Long?,
    val name: String?,
    val avatarUrl: String?,
    val bannerUrl: String? = null,
)

/** Stores the AniList token in `anilist_auth`, which is excluded from backups. */
@Singleton
class AniListAuthStore @Inject constructor(
    @AniListAuthPreferences private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
    settings: SettingsRepository,
) {
    /** False while anime is turned off in Settings: AniList then counts as signed out everywhere. */
    private val enabled = settings.settings.map { it.animeEnabled }.distinctUntilChanged()

    val session: StateFlow<AniListSession?> = combine(dataStore.data, enabled) { prefs, on -> prefs.takeIf { on } }
        .map { prefs ->
            prefs ?: return@map null
            val token = prefs[Keys.Token] ?: return@map null
            AniListSession(
                accessToken = token,
                expiresAt = prefs[Keys.ExpiresAt] ?: 0L,
                userId = prefs[Keys.UserId],
                name = prefs[Keys.Name],
                avatarUrl = prefs[Keys.Avatar],
                bannerUrl = prefs[Keys.Banner],
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** True after the saved AniList sign-in expired or was refused, until the user signs in again or dismisses it. */
    val expired: StateFlow<Boolean> = combine(dataStore.data, enabled) { prefs, on ->
        on && prefs[Keys.Expired] == true
    }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /**
     * Synchronous read for the OkHttp interceptor. A token past its expiry date isn't sent; the
     * sign-in is marked expired instead, so the app asks the user to sign in again.
     */
    fun currentToken(): String? {
        val current = session.value ?: return null
        if (current.expiresAt != 0L && current.expiresAt <= System.currentTimeMillis() / MILLIS) {
            expire(current.accessToken)
            return null
        }
        return current.accessToken
    }

    /**
     * AniList refused [token] (or it ran out): drop it and remember that the sign-in expired. Does
     * nothing if the user has signed in again since, with a different token.
     */
    fun expire(token: String) {
        scope.launch {
            dataStore.edit {
                if (it[Keys.Token] != token) return@edit
                it.clear()
                it[Keys.Expired] = true
            }
        }
    }

    suspend fun dismissExpired() {
        dataStore.edit { it.remove(Keys.Expired) }
    }

    suspend fun save(session: AniListSession) {
        dataStore.edit {
            it[Keys.Token] = session.accessToken
            it[Keys.ExpiresAt] = session.expiresAt
            session.userId?.let { id -> it[Keys.UserId] = id }
            session.name?.let { name -> it[Keys.Name] = name }
            session.avatarUrl?.let { url -> it[Keys.Avatar] = url }
            session.bannerUrl?.let { url -> it[Keys.Banner] = url }
            it.remove(Keys.Expired)
        }
    }

    suspend fun markPending(at: Long) = dataStore.edit { it[Keys.PendingSince] = at }

    suspend fun pendingSince(): Long? = dataStore.data.first()[Keys.PendingSince]

    suspend fun clearPending() = dataStore.edit { it.remove(Keys.PendingSince) }

    suspend fun clear() = dataStore.edit { it.clear() }

    private companion object {
        const val MILLIS = 1000
    }

    private object Keys {
        val Token = stringPreferencesKey("token")
        val ExpiresAt = longPreferencesKey("expires_at")
        val UserId = longPreferencesKey("user_id")
        val Name = stringPreferencesKey("name")
        val Avatar = stringPreferencesKey("avatar_url")
        val Banner = stringPreferencesKey("banner_url")
        val PendingSince = longPreferencesKey("pending_since")
        val Expired = booleanPreferencesKey("expired")
    }
}

/**
 * AniList sign-in with the implicit grant: the authorize page redirects to
 * `watchd://auth/anilist#access_token=...&expires_in=...`. Only a client ID is needed.
 * A redirect is accepted only within [PENDING_WINDOW_SECONDS] of starting a sign-in here, so a
 * link from elsewhere can't sign the app into someone else's account.
 */
@Singleton
class AniListAuthRepository @Inject constructor(
    private val store: AniListAuthStore,
    private val api: AniListApi,
    private val clock: Clock,
) {
    val session: StateFlow<AniListSession?> = store.session
    val isConfigured: Boolean get() = BuildConfig.ANILIST_CLIENT_ID.isNotBlank()

    suspend fun authorizeUrl(): Uri {
        store.markPending(clock.instant().epochSecond)
        return Uri.parse(AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.ANILIST_CLIENT_ID)
            .appendQueryParameter("response_type", "token")
            .build()
    }

    fun isAuthRedirect(uri: Uri?): Boolean = uri != null && uri.toString().startsWith(REDIRECT_URI)

    @Suppress("TooGenericExceptionCaught")
    suspend fun completeSignIn(uri: Uri): SignInResult {
        val fragment = parseFragment(uri.fragment)
        val token = fragment["access_token"] ?: return SignInResult.Cancelled
        val now = clock.instant().epochSecond
        val pending = store.pendingSince()
        store.clearPending()
        if (pending == null || now - pending > PENDING_WINDOW_SECONDS) return SignInResult.Expired
        val expiresIn = fragment["expires_in"]?.toLongOrNull() ?: DEFAULT_LIFETIME_SECONDS
        store.save(AniListSession(token, now + expiresIn, userId = null, name = null, avatarUrl = null))
        return try {
            refreshViewer()
            SignInResult.Success
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            store.clear()
            SignInResult.Failed(e.message)
        }
    }

    /** Loads the signed-in user's id, name and avatar. */
    suspend fun refreshViewer() {
        val current = store.session.value ?: return
        val response = api.viewer(GraphQlRequest(AniListQueries.VIEWER))
        response.errors.firstOrNull()?.let { throw java.io.IOException(it.message) }
        val viewer = response.data?.viewer ?: return
        store.save(
            current.copy(
                userId = viewer.id,
                name = viewer.name,
                avatarUrl = viewer.avatar?.large,
                bannerUrl = viewer.bannerImage,
            ),
        )
    }

    suspend fun signOut() = store.clear()

    /** True after the saved sign-in expired or AniList refused it. */
    val expired: StateFlow<Boolean> = store.expired

    suspend fun dismissExpired() = store.dismissExpired()

    companion object {
        const val AUTHORIZE_URL = "https://anilist.co/api/v2/oauth/authorize"
        const val REDIRECT_URI = "watchd://auth/anilist"
        private const val PENDING_WINDOW_SECONDS = 15 * 60L
        private const val DEFAULT_LIFETIME_SECONDS = 365 * 24 * 3600L

        internal fun parseFragment(fragment: String?): Map<String, String> = fragment.orEmpty()
            .split('&')
            .mapNotNull { part ->
                val i = part.indexOf('=')
                if (i <= 0) null else part.substring(0, i) to Uri.decode(part.substring(i + 1))
            }
            .toMap()
    }
}
