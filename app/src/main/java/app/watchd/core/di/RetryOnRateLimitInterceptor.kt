package app.watchd.core.di

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val MAX_RETRIES = 3
private const val BASE_BACKOFF_MS = 1_000L
private const val MAX_BACKOFF_MS = 10_000L
private const val SLEEP_SLICE_MS = 100L

/**
 * Retries 429 responses, honouring Retry-After (seconds) when present and otherwise backing off
 * exponentially. Trakt, TMDB and AniList all rate-limit per IP or per app.
 *
 * The wait stops as soon as the call is cancelled (the user typed something new or left the
 * screen), so a request nobody needs any more never holds a connection slot that a new one is
 * waiting for.
 */
class RetryOnRateLimitInterceptor(
    private val sleeper: (millis: Long, canceled: () -> Boolean) -> Unit = ::sleepUnlessCanceled,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var attempt = 0
        while (response.code == HTTP_TOO_MANY_REQUESTS && attempt < MAX_RETRIES) {
            val retryAfterMs = response.header("Retry-After")?.toLongOrNull()?.times(1_000)
            val delay = (retryAfterMs ?: (BASE_BACKOFF_MS shl attempt)).coerceAtMost(MAX_BACKOFF_MS)
            response.close()
            val canceled = { chain.call().isCanceled() }
            sleeper(delay, canceled)
            if (canceled()) throw IOException("Canceled")
            attempt++
            response = chain.proceed(chain.request())
        }
        return response
    }
}

private fun sleepUnlessCanceled(millis: Long, canceled: () -> Boolean) {
    var left = millis
    while (left > 0 && !canceled()) {
        val slice = minOf(left, SLEEP_SLICE_MS)
        Thread.sleep(slice)
        left -= slice
    }
}
