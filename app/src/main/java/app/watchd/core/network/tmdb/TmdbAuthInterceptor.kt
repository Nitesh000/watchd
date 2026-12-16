package app.watchd.core.network.tmdb

import okhttp3.Interceptor
import okhttp3.Response

class TmdbAuthInterceptor(private val readToken: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("Authorization", "Bearer $readToken")
            .header("Accept", "application/json")
            .build()
        return chain.proceed(request)
    }
}
