package app.watchd.core.di

import okhttp3.Interceptor
import okhttp3.Response

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val MAX_RETRIES = 3
private const val BASE_BACKOFF_MS = 1_000L
private const val MAX_BACKOFF_MS = 10_000L

/**
 * Retries 429 responses, honouring Retry-After (seconds) when present and otherwise backing off
 * exponentially. Trakt, TMDB and AniList all rate-limit per IP or per app.
 */
class RetryOnRateLimitInterceptor(
    private val sleeper: (Long) -> Unit = Thread::sleep,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var attempt = 0
        while (response.code == HTTP_TOO_MANY_REQUESTS && attempt < MAX_RETRIES) {
            val retryAfterMs = response.header("Retry-After")?.toLongOrNull()?.times(1_000)
            val delay = (retryAfterMs ?: (BASE_BACKOFF_MS shl attempt)).coerceAtMost(MAX_BACKOFF_MS)
            response.close()
            sleeper(delay)
            attempt++
            response = chain.proceed(chain.request())
        }
        return response
    }
}
