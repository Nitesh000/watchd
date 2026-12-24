package app.watchd.core.data.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.watchd.core.di.ApplicationScope
import app.watchd.core.di.AuthPreferences
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TraktSession(
    val accessToken: String,
    val refreshToken: String,
    /** Epoch seconds when the access token expires. */
    val expiresAt: Long,
    val username: String?,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    /** The profile cover, set by Trakt VIP members. */
    val coverUrl: String? = null,
    /** Trakt's own stats endpoint only has real numbers for VIP members. */
    val vip: Boolean = false,
)

/** A sign-in that was started in a Custom Tab and hasn't come back yet. */
data class PendingSignIn(val state: String, val codeVerifier: String)

/**
 * Stores Trakt tokens in their own DataStore file, which is excluded from backups
 * (see res/xml/backup_rules.xml).
 */
@Singleton
class TraktAuthStore @Inject constructor(
    @AuthPreferences private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    val session: StateFlow<TraktSession?> = dataStore.data
        .map { prefs ->
            val access = prefs[Keys.Access] ?: return@map null
            TraktSession(
                accessToken = access,
                refreshToken = prefs[Keys.Refresh].orEmpty(),
                expiresAt = prefs[Keys.ExpiresAt] ?: 0L,
                username = prefs[Keys.Username],
                displayName = prefs[Keys.DisplayName],
                avatarUrl = prefs[Keys.Avatar],
                coverUrl = prefs[Keys.Cover],
                vip = prefs[Keys.Vip] ?: false,
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Synchronous read for the OkHttp interceptor. */
    fun currentAccessToken(): String? = session.value?.accessToken

    /** True after Trakt refused the saved sign-in, until the user signs in again or dismisses it. */
    val expired: StateFlow<Boolean> = dataStore.data
        .map { it[Keys.Expired] == true }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Drops the tokens and remembers that the sign-in expired, so the app can ask to sign in again. */
    suspend fun markExpired() {
        dataStore.edit {
            it.clear()
            it[Keys.Expired] = true
        }
    }

    suspend fun dismissExpired() {
        dataStore.edit { it.remove(Keys.Expired) }
    }

    suspend fun save(session: TraktSession) {
        dataStore.edit {
            it[Keys.Access] = session.accessToken
            it[Keys.Refresh] = session.refreshToken
            it[Keys.ExpiresAt] = session.expiresAt
            session.username?.let { name -> it[Keys.Username] = name }
            session.displayName?.let { name -> it[Keys.DisplayName] = name }
            session.avatarUrl?.let { url -> it[Keys.Avatar] = url }
            session.coverUrl?.let { url -> it[Keys.Cover] = url }
            it[Keys.Vip] = session.vip
            it.remove(Keys.Expired)
        }
    }

    /**
     * Saves the state and PKCE verifier of a sign-in in progress, so the redirect can still be
     * completed if the process is killed while the Custom Tab is open.
     */
    fun savePending(pending: PendingSignIn) {
        scope.launch {
            dataStore.edit {
                it[Keys.PendingState] = pending.state
                it[Keys.PendingVerifier] = pending.codeVerifier
            }
        }
    }

    suspend fun pending(): PendingSignIn? {
        val prefs = dataStore.data.first()
        val state = prefs[Keys.PendingState] ?: return null
        val verifier = prefs[Keys.PendingVerifier] ?: return null
        return PendingSignIn(state, verifier)
    }

    suspend fun clearPending() {
        dataStore.edit {
            it.remove(Keys.PendingState)
            it.remove(Keys.PendingVerifier)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private object Keys {
        val Access = stringPreferencesKey("access_token")
        val Refresh = stringPreferencesKey("refresh_token")
        val ExpiresAt = longPreferencesKey("expires_at")
        val Username = stringPreferencesKey("username")
        val DisplayName = stringPreferencesKey("display_name")
        val Avatar = stringPreferencesKey("avatar_url")
        val Cover = stringPreferencesKey("cover_url")
        val Vip = booleanPreferencesKey("vip")
        val PendingState = stringPreferencesKey("pending_state")
        val PendingVerifier = stringPreferencesKey("pending_code_verifier")
        val Expired = booleanPreferencesKey("expired")
    }
}
