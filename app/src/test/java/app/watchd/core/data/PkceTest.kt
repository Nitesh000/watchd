package app.watchd.core.data

import app.watchd.core.data.auth.Pkce
import app.watchd.core.di.NetworkModule
import app.watchd.core.network.trakt.TraktRevokeRequest
import app.watchd.core.network.trakt.TraktTokenRequest
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class PkceTest {
    private val json = NetworkModule.json()

    @Test
    fun `challenge matches the RFC 7636 example`() {
        // RFC 7636, Appendix B.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertThat(Pkce.challenge(verifier)).isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    @Test
    fun `verifier is 43 unreserved characters and different each time`() {
        val first = Pkce.newVerifier()
        assertThat(first).hasLength(43)
        assertThat(first).matches("[A-Za-z0-9_-]+")
        assertThat(Pkce.newVerifier()).isNotEqualTo(first)
    }

    @Test
    fun `token request without a secret sends the verifier and no client_secret`() {
        val body = TraktTokenRequest(
            code = "abc",
            clientId = "id",
            codeVerifier = "verifier",
            redirectUri = "watchd://auth/trakt",
            grantType = "authorization_code",
        )
        val keys = json.encodeToJsonElement(TraktTokenRequest.serializer(), body).jsonObject.keys
        assertThat(keys).containsExactly("code", "client_id", "code_verifier", "redirect_uri", "grant_type")
    }

    @Test
    fun `refresh and revoke without a secret leave it out`() {
        val refresh = TraktTokenRequest(
            refreshToken = "r",
            clientId = "id",
            redirectUri = "watchd://auth/trakt",
            grantType = "refresh_token",
        )
        assertThat(json.encodeToJsonElement(TraktTokenRequest.serializer(), refresh).jsonObject.keys)
            .containsExactly("refresh_token", "client_id", "redirect_uri", "grant_type")
        assertThat(
            json.encodeToJsonElement(TraktRevokeRequest.serializer(), TraktRevokeRequest("t", "id")).jsonObject.keys,
        )
            .containsExactly("token", "client_id")
    }

    @Test
    fun `a configured secret is still sent`() {
        val body = TraktTokenRequest(
            code = "abc",
            clientId = "id",
            clientSecret = "secret",
            codeVerifier = "verifier",
            redirectUri = "watchd://auth/trakt",
            grantType = "authorization_code",
        )
        assertThat(
            json.encodeToJsonElement(TraktTokenRequest.serializer(), body).jsonObject.keys,
        ).contains("client_secret")
    }
}
