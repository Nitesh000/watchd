package app.watchd.core.data.auth

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.WatchdDatabase
import app.watchd.core.network.trakt.TraktApi
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** An expired or refused sign-in must sign out and ask to sign in again; a network failure must not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SignInExpiryTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob())
    private val session = TraktSession("old-access", "old-refresh", expiresAt = 0, username = "sam")

    private fun dataStore(name: String) = PreferenceDataStoreFactory.create(scope = scope) {
        File(folder.root, "$name.preferences_pb")
    }

    /** A Trakt repository whose token endpoint answers with [answer]. */
    private fun trakt(answer: (Interceptor.Chain) -> Response): Pair<TraktAuthRepository, TraktAuthStore> {
        val client = OkHttpClient.Builder().addInterceptor { answer(it) }.build()
        val api = Retrofit.Builder()
            .baseUrl("https://api.trakt.tv/")
            .client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TraktApi::class.java)
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), WatchdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val store = TraktAuthStore(dataStore("trakt"), scope)
        return TraktAuthRepository(api, store, db.progressDao(), db.historyDao(), Clock.systemUTC()) to store
    }

    private fun reply(chain: Interceptor.Chain, code: Int, body: String) = Response.Builder()
        .request(chain.request())
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

    private suspend fun TraktAuthStore.awaitSession(expected: TraktSession?) =
        withTimeout(TIMEOUT_MS) { session.first { it == expected } }

    @Test
    fun refusedTraktRefreshSignsOutAndAsks() = runBlocking {
        val (repository, store) = trakt { reply(it, 400, """{"error":"invalid_grant"}""") }
        store.save(session)
        store.awaitSession(session)

        assertThat(repository.refresh("old-access")).isNull()

        assertThat(store.session.value).isNull()
        assertThat(withTimeout(TIMEOUT_MS) { repository.expired.first { it } }).isTrue()
        // Signing in again clears the question.
        store.save(session.copy(accessToken = "new-access"))
        assertThat(withTimeout(TIMEOUT_MS) { repository.expired.first { !it } }).isFalse()
    }

    @Test
    fun traktRefreshOnABadNetworkKeepsTheSession() = runBlocking {
        val (repository, store) = trakt { throw IOException("offline") }
        store.save(session)
        store.awaitSession(session)

        assertThat(repository.refresh("old-access")).isNull()

        assertThat(store.session.value).isEqualTo(session)
        assertThat(repository.expired.value).isFalse()
    }

    @Test
    fun traktRefreshSavesTheNewToken() = runBlocking {
        val (repository, store) = trakt {
            reply(it, 200, """{"access_token":"new","refresh_token":"r2","expires_in":7776000,"created_at":1}""")
        }
        store.save(session)
        store.awaitSession(session)

        assertThat(repository.refresh("old-access")).isEqualTo("new")
        assertThat(repository.expired.value).isFalse()
    }

    @Test
    fun refusedAniListTokenSignsOutAndAsks() = runBlocking {
        val store = AniListAuthStore(dataStore("anilist"), scope, SettingsRepository(dataStore("anilist-settings")))
        store.save(AniListSession("token", expiresAt = 0, userId = 1, name = "sam", avatarUrl = null))
        withTimeout(TIMEOUT_MS) { store.session.first { it != null } }

        store.expire("token")

        assertThat(withTimeout(TIMEOUT_MS) { store.expired.first { it } }).isTrue()
        // The session combines the sign-in with the anime switch, so it can follow a moment later.
        assertThat(withTimeout(TIMEOUT_MS) { store.session.first { it == null } }).isNull()
        assertThat(store.currentToken()).isNull()
    }

    @Test
    fun turningAnimeOffCountsAsSignedOutAndKeepsTheSignIn() = runBlocking {
        val settings = SettingsRepository(dataStore("anilist-off-settings"))
        val store = AniListAuthStore(dataStore("anilist-off"), scope, settings)
        store.save(AniListSession("token", expiresAt = 0, userId = 1, name = "sam", avatarUrl = null))
        withTimeout(TIMEOUT_MS) { store.session.first { it != null } }

        settings.setAnimeEnabled(false)
        withTimeout(TIMEOUT_MS) { store.session.first { it == null } }
        assertThat(store.currentToken()).isNull()

        settings.setAnimeEnabled(true)
        assertThat(withTimeout(TIMEOUT_MS) { store.session.first { it != null } }?.accessToken).isEqualTo("token")
    }

    @Test
    fun aniListTokenPastItsDateIsNotSentAndAsks() = runBlocking {
        val store =
            AniListAuthStore(dataStore("anilist-old"), scope, SettingsRepository(dataStore("anilist-old-settings")))
        store.save(AniListSession("token", expiresAt = 1, userId = 1, name = "sam", avatarUrl = null))
        withTimeout(TIMEOUT_MS) { store.session.first { it != null } }

        assertThat(store.currentToken()).isNull()
        assertThat(withTimeout(TIMEOUT_MS) { store.expired.first { it } }).isTrue()
    }

    @Test
    fun aStaleRefusalDoesNotSignOutANewerAniListSignIn() = runBlocking {
        val store =
            AniListAuthStore(dataStore("anilist-new"), scope, SettingsRepository(dataStore("anilist-new-settings")))
        store.save(AniListSession("new-token", expiresAt = 0, userId = 1, name = "sam", avatarUrl = null))
        withTimeout(TIMEOUT_MS) { store.session.first { it != null } }

        store.expire("old-token")
        Thread.sleep(SETTLE_MS)

        assertThat(store.session.value?.accessToken).isEqualTo("new-token")
        assertThat(store.expired.value).isFalse()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val SETTLE_MS = 300L
    }
}
