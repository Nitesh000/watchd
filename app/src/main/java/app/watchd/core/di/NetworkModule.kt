package app.watchd.core.di

import android.content.Context
import app.watchd.BuildConfig
import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.auth.TraktAuthenticator
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.animelists.AnimeListsApi
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbAuthInterceptor
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktHeadersInterceptor
import app.watchd.core.network.wikipedia.WikipediaApi
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

private const val HTTP_CACHE_BYTES = 20L * 1024 * 1024
private const val TIMEOUT_SECONDS = 20L

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = false
    }

    /** Shared base client: one connection pool and HTTP cache for every service and for Coil. */
    @Provides
    @Singleton
    fun okHttp(@ApplicationContext context: Context): OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "http"), HTTP_CACHE_BYTES))
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(RetryOnRateLimitInterceptor())
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    @Provides
    @Singleton
    fun tmdb(base: OkHttpClient, json: Json): TmdbApi = retrofit(
        baseUrl = TmdbApi.BASE_URL,
        client = base.newBuilder().addInterceptor(TmdbAuthInterceptor(BuildConfig.TMDB_READ_TOKEN)).build(),
        json = json,
    ).create(TmdbApi::class.java)

    @Provides
    @Singleton
    fun trakt(
        base: OkHttpClient,
        json: Json,
        auth: TraktAuthStore,
        authRepository: Lazy<TraktAuthRepository>,
    ): TraktApi = retrofit(
        baseUrl = TraktApi.BASE_URL,
        client = base.newBuilder()
            .addInterceptor(
                TraktHeadersInterceptor(
                    BuildConfig.TRAKT_CLIENT_ID,
                    auth::currentAccessToken,
                    "Watchd/${BuildConfig.VERSION_NAME} (Android)",
                ),
            )
            .authenticator(TraktAuthenticator(authRepository))
            .build(),
        json = json,
    ).create(TraktApi::class.java)

    @Provides
    @Singleton
    fun aniList(base: OkHttpClient, json: Json, auth: AniListAuthStore): AniListApi = retrofit(
        baseUrl = AniListApi.BASE_URL,
        client = base.newBuilder()
            // Its own connection queue: the Anime tab loads a dozen rails at once, and a search
            // must not wait in line behind them (OkHttp allows 5 calls per host by default).
            .dispatcher(Dispatcher().apply { maxRequestsPerHost = ANILIST_PARALLEL_REQUESTS })
            .addInterceptor { chain ->
                // Signed in: send the token, so list queries and mutations work and results follow
                // the user's AniList content settings.
                val token = auth.currentToken()
                val request = chain.request()
                if (token == null) return@addInterceptor chain.proceed(request)
                val response = chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
                // A revoked or expired token must not break browsing: retry the request signed out,
                // and mark the sign-in expired so the app asks the user to sign in again.
                // AniList answers a revoked token with 400 "Invalid token", not 401.
                val refused = response.code == HTTP_UNAUTHORIZED ||
                    response.code == HTTP_BAD_REQUEST &&
                    "Invalid token" in response.peekBody(PEEK_BYTES).string()
                if (!refused) return@addInterceptor response
                response.close()
                auth.expire(token)
                chain.proceed(request)
            }
            .build(),
        json = json,
    ).create(AniListApi::class.java)

    @Provides
    @Singleton
    fun animeLists(base: OkHttpClient, json: Json): AnimeListsApi = retrofit(
        baseUrl = AnimeListsApi.BASE_URL,
        client = base,
        json = json,
    ).create(AnimeListsApi::class.java)

    @Provides
    @Singleton
    fun wikipedia(base: OkHttpClient, json: Json): WikipediaApi = retrofit(
        baseUrl = WikipediaApi.BASE_URL,
        client = base,
        json = json,
    ).create(WikipediaApi::class.java)

    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_BAD_REQUEST = 400
    private const val PEEK_BYTES = 512L

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}

private const val ANILIST_PARALLEL_REQUESTS = 16
