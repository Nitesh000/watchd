package app.watchd.core.data.comments

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Users whose comments are hidden on this device. Trakt has no block API, so this is local only. */
@Singleton
class BlockedUsersStore @Inject constructor(private val dataStore: DataStore<Preferences>) {
    val blocked: Flow<Set<String>> = dataStore.data.map { it[KEY].orEmpty() }

    suspend fun block(username: String) = dataStore.edit { it[KEY] = it[KEY].orEmpty() + username }
    suspend fun unblock(username: String) = dataStore.edit { it[KEY] = it[KEY].orEmpty() - username }

    private companion object {
        val KEY = stringSetPreferencesKey("blocked_users")
    }
}
