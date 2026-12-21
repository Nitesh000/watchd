package app.watchd.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/**
 * Backs up the settings DataStore (preferences, blocked users, recent searches) as JSON. Trakt tokens
 * live in a separate store and are never included. Each value is saved with its type so restore can rebuild the keys.
 */
@Singleton
class SettingsBackup @Inject constructor(private val dataStore: DataStore<Preferences>, private val json: Json) {
    suspend fun export(): String {
        val prefs = dataStore.data.first().asMap()
        val body = buildJsonObject {
            put("version", VERSION)
            put(
                "prefs",
                buildJsonObject {
                    prefs.forEach { (key, value) ->
                        if (key.name in EXCLUDED) return@forEach
                        typed(value)?.let { put(key.name, it) }
                    }
                },
            )
        }
        return json.encodeToString(JsonObject.serializer(), body)
    }

    /** Returns how many values were restored. */
    suspend fun restore(text: String): Int {
        val prefs = json.parseToJsonElement(text).jsonObject["prefs"]?.jsonObject ?: return 0
        var count = 0
        dataStore.edit { store ->
            prefs.forEach { (name, element) ->
                if (name in EXCLUDED) return@forEach
                val obj = element as? JsonObject ?: return@forEach
                val v = obj["v"] ?: return@forEach
                when (obj["t"]?.jsonPrimitive?.content) {
                    "b" -> v.jsonPrimitive.booleanOrNull?.let { store[booleanPreferencesKey(name)] = it }
                    "s" -> store[stringPreferencesKey(name)] = v.jsonPrimitive.content
                    "i" -> store[intPreferencesKey(name)] = v.jsonPrimitive.int
                    "l" -> store[longPreferencesKey(name)] = v.jsonPrimitive.long
                    "set" -> store[stringSetPreferencesKey(name)] = v.jsonArray.map { it.jsonPrimitive.content }.toSet()
                    else -> return@forEach
                }
                count++
            }
        }
        return count
    }

    private fun typed(value: Any): JsonObject? {
        val (type, v) = when (value) {
            is Boolean -> "b" to JsonPrimitive(value)
            is String -> "s" to JsonPrimitive(value)
            is Int -> "i" to JsonPrimitive(value)
            is Long -> "l" to JsonPrimitive(value)
            is Set<*> -> "set" to JsonArray(value.map { JsonPrimitive(it.toString()) })
            else -> return null
        }
        return JsonObject(mapOf("t" to JsonPrimitive(type), "v" to v))
    }

    private companion object {
        const val VERSION = 1

        /** Internal bookkeeping that shouldn't move between devices. */
        val EXCLUDED = setOf("anime_mapping_refreshed_at", BACKUP_FOLDER_KEY, LAST_BACKUP_KEY)
    }
}
