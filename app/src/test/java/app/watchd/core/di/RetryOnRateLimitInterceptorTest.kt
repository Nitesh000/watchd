package app.watchd.core.di

import com.google.common.truth.Truth.assertThat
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
        .addInterceptor(RetryOnRateLimitInterceptor(sleeper = { sleeps += it }))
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
}
