package app.watchd.core.data.auth

import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.io.encoding.Base64

/**
 * Proof Key for Code Exchange (RFC 7636). Each sign-in gets a fresh random verifier; Trakt sees
 * only its SHA-256 challenge on the authorize URL and the verifier itself on the token request,
 * so the app needs no client secret.
 */
object Pkce {
    const val METHOD = "S256"
    private const val VERIFIER_BYTES = 32

    /** 32 random bytes as unpadded base64url: 43 characters, within RFC 7636's 43 to 128. */
    fun newVerifier(random: SecureRandom = SecureRandom()): String =
        randomToken(VERIFIER_BYTES, random)

    fun challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.UrlSafe.encode(digest).trimEnd('=')
    }

    fun randomToken(bytes: Int, random: SecureRandom = SecureRandom()): String {
        val buffer = ByteArray(bytes).also { random.nextBytes(it) }
        return Base64.UrlSafe.encode(buffer).trimEnd('=')
    }
}
