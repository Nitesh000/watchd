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
    private val userAgent: String = "Watchd",
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder()
            .header("Content-Type", "application/json")
            .header("User-Agent", userAgent)
            .header("trakt-api-version", TraktApi.API_VERSION)
            .header("trakt-api-key", clientId)
        // OAuth endpoints must not carry a (possibly stale) bearer token.
        if (!request.url.encodedPath.startsWith("/oauth/")) {
            accessToken()?.let { builder.header("Authorization", "Bearer $it") }
        }
        return chain.proceed(builder.build())
    }
}
