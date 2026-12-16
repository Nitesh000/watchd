package app.watchd.core.data.auth

import dagger.Lazy
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * On a 401 from Trakt, refreshes the token once and retries. [Lazy] breaks the dependency cycle
 * (the repository needs TraktApi, which needs this authenticator).
 */
class TraktAuthenticator(private val repository: Lazy<TraktAuthRepository>) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        // Never try to refresh in response to the token endpoint itself, and only retry once.
        if (request.url.encodedPath.startsWith("/oauth/") || response.priorResponse != null) return null
        val failedToken = request.header("Authorization")?.removePrefix("Bearer ") ?: return null
        val newToken = runBlocking { repository.get().refresh(failedToken) } ?: return null
        return request.newBuilder().header("Authorization", "Bearer $newToken").build()
    }
}
