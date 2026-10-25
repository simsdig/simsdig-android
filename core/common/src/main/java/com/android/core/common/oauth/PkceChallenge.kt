package com.android.core.common.oauth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** One PKCE pair per authorization request (RFC 7636). Only S256: the server requires PKCE and refuses `plain`. */
data class PkceChallenge(
    val verifier: String,
    val challenge: String,
) {
    val method: String get() = METHOD

    companion object {
        const val METHOD: String = "S256"

        private const val VERIFIER_BYTES = 32

        private val random = SecureRandom()

        private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

        /** A fresh pair. Call once per authorization request and never reuse one. */
        fun generate(): PkceChallenge {
            val verifier = randomUrlSafe(VERIFIER_BYTES)
            return PkceChallenge(verifier = verifier, challenge = challengeOf(verifier))
        }

        fun challengeOf(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(verifier.toByteArray(Charsets.US_ASCII))
            return encoder.encodeToString(digest)
        }

        fun randomState(): String = randomUrlSafe(VERIFIER_BYTES)

        private fun randomUrlSafe(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            random.nextBytes(bytes)
            return encoder.encodeToString(bytes)
        }
    }
}
