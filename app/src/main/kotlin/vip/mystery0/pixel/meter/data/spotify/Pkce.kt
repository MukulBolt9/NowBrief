package com.kakao.taxi.data.spotify

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** RFC 7636 helpers for the Authorization Code with PKCE flow. */
object Pkce {
    private val random = SecureRandom()

    private fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    /** Random URL-safe string. 64 bytes gives 86 characters, inside the 43..128 the spec allows. */
    fun randomString(byteCount: Int = 64): String =
        base64Url(ByteArray(byteCount).also(random::nextBytes))

    /** S256 code challenge for [verifier]. */
    fun challenge(verifier: String): String =
        base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
}
