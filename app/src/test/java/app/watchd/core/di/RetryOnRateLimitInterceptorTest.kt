package app.watchd.core.di

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Before
import org.junit.Test

class RetryOnRateLimitInterceptorTest {
    private val server = MockWebServer()
    private val sleeps = mutableListOf<Long>()
    private val client = OkHttpClient.Builder()
        .addInterceptor(RetryOnRateLimitInterceptor(sleeper = { ms, _ -> sleeps += ms }))
        .build()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.close()

    @Test fun `retries 429 honouring Retry-After then succeeds`() {
        server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "2").build())
        server.enqueue(MockResponse.Builder().code(429).build())
        server.enqueue(MockResponse.Builder().code(200).body("ok").build())

        val response = client.newCall(Request.Builder().url(server.url("/")).build()).execute()

        assertThat(response.code).isEqualTo(200)
        assertThat(sleeps).containsExactly(2_000L, 2_000L).inOrder()
        assertThat(server.requestCount).isEqualTo(3)
    }

    @Test fun `gives up after max retries`() {
        repeat(4) { server.enqueue(MockResponse.Builder().code(429).build()) }

        val response = client.newCall(Request.Builder().url(server.url("/")).build()).execute()

        assertThat(response.code).isEqualTo(429)
        assertThat(sleeps).containsExactly(1_000L, 2_000L, 4_000L).inOrder()
    }

    @Test fun `stops waiting when the call is cancelled`() {
        repeat(4) { server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "10").build()) }
        // The real sleeper: it must notice the cancel within a slice, not sleep the full 10 s.
        val realClient = OkHttpClient.Builder().addInterceptor(RetryOnRateLimitInterceptor()).build()
        val call = realClient.newCall(Request.Builder().url(server.url("/")).build())
        Thread {
            Thread.sleep(300)
            call.cancel()
        }.start()

        val started = System.nanoTime()
        val error = runCatching { call.execute() }.exceptionOrNull()
        val tookMs = (System.nanoTime() - started) / 1_000_000

        assertThat(error).isInstanceOf(IOException::class.java)
        assertThat(tookMs).isLessThan(2_000L)
        assertThat(server.requestCount).isEqualTo(1)
    }
}
