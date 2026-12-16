package app.watchd.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.watchd.core.data.settings.SettingsBackup
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test

class SettingsBackupTest {
    private val dir: File = Files.createTempDirectory("backup").toFile()

    private fun store(name: String, scope: CoroutineScope) =
        PreferenceDataStoreFactory.create(scope = scope) { File(dir, "$name.preferences_pb") }

    @Test fun `backup restores typed values and skips bookkeeping`() = runTest {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val source = store("source", scope)
        source.edit {
            it[booleanPreferencesKey("amoled_black")] = true
            it[stringPreferencesKey("theme_mode")] = "Dark"
            it[stringSetPreferencesKey("blocked_users")] = setOf("troll", "spammer")
            it[longPreferencesKey("anime_mapping_refreshed_at")] = 42L
        }
        val text = SettingsBackup(source, Json).export()

        val target = store("target", scope)
        val restored = SettingsBackup(target, Json).restore(text)
        val prefs = target.data.first()

        assertThat(restored).isEqualTo(3)
        assertThat(prefs[booleanPreferencesKey("amoled_black")]).isTrue()
        assertThat(prefs[stringPreferencesKey("theme_mode")]).isEqualTo("Dark")
        assertThat(prefs[stringSetPreferencesKey("blocked_users")]).containsExactly("troll", "spammer")
        assertThat(prefs[longPreferencesKey("anime_mapping_refreshed_at")]).isNull()
        scope.cancel()
    }
}
