package app.watchd.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class RecentSearchesStore @Inject constructor(private val dataStore: DataStore<Preferences>) {
    val recent: Flow<List<String>> = dataStore.data.map { decode(it[KEY]) }

    suspend fun add(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        dataStore.edit { prefs ->
            val updated = listOf(trimmed) + decode(prefs[KEY]).filterNot { it.equals(trimmed, ignoreCase = true) }
            prefs[KEY] = updated.take(MAX).joinToString(SEPARATOR)
        }
    }

    suspend fun remove(query: String) {
        dataStore.edit { prefs -> prefs[KEY] = decode(prefs[KEY]).filterNot { it == query }.joinToString(SEPARATOR) }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY) }
    }

    private fun decode(raw: String?): List<String> = raw?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()

    private companion object {
        val KEY = stringPreferencesKey("recent_searches")
        const val SEPARATOR = "\n"
        const val MAX = 10
    }
}
