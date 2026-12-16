package app.watchd.core.network.trakt

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds Trakt's required headers, plus the user's bearer token when signed in. [accessToken] is read
 * per request so sign-in/out takes effect immediately.
 */
class TraktHeadersInterceptor(
    private val clientId: String,
    private val accessToken: () -> String?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val builder = chain.request().newBuilder()
            .header("Content-Type", "application/json")
            .header("trakt-api-version", TraktApi.API_VERSION)
            .header("trakt-api-key", clientId)
        accessToken()?.let { builder.header("Authorization", "Bearer $it") }
        return chain.proceed(builder.build())
    }
}
