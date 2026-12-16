package app.watchd.core.data.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class TraktSession(
    val accessToken: String,
    val refreshToken: String,
    /** Epoch seconds when the access token expires. */
    val expiresAt: Long,
    val username: String?,
)

/**
 * Stores Trakt tokens in their own DataStore file, which is excluded from backups
 * (see res/xml/backup_rules.xml).
 */
@Singleton
class TraktAuthStore @Inject constructor(
    @AuthPreferences private val dataStore: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) {
    val session: StateFlow<TraktSession?> = dataStore.data
        .map { prefs ->
            val access = prefs[Keys.Access] ?: return@map null
            TraktSession(
                accessToken = access,
                refreshToken = prefs[Keys.Refresh].orEmpty(),
                expiresAt = prefs[Keys.ExpiresAt] ?: 0L,
                username = prefs[Keys.Username],
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Synchronous read for the OkHttp interceptor. */
    fun currentAccessToken(): String? = session.value?.accessToken

    suspend fun save(session: TraktSession) {
        dataStore.edit {
            it[Keys.Access] = session.accessToken
            it[Keys.Refresh] = session.refreshToken
            it[Keys.ExpiresAt] = session.expiresAt
            session.username?.let { name -> it[Keys.Username] = name }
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
    }
}
