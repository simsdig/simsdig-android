package com.android.core.common.oauth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * One PKCE pair for a single authorization request (RFC 7636).
 *
 * [verifier] never leaves the device until the code exchange; [challenge] is what travels in the
 * `code_challenge` query parameter of `/api/auth/oauth2/authorize`. Only the S256 method is
 * produced, because the server registers the native clients with `requirePKCE: true` and refuses
 * `plain`.
 */
data class PkceChallenge(
    val verifier: String,
    val challenge: String,
) {
    /** Always `S256`. Kept as a field so the caller never types the literal at the call site. */
    val method: String get() = METHOD

    companion object {
        const val METHOD: String = "S256"

        /**
         * 32 bytes is what RFC 7636 section 4.1 recommends: base64url without padding turns it into
         * a 43-character verifier, the shortest length the spec allows and the one every server
         * accepts. Going longer buys no entropy that SHA-256 can carry.
         */
        private const val VERIFIER_BYTES = 32

        /**
         * [SecureRandom] with no seed argument, so it draws from the platform entropy source. A
         * seeded instance would make the verifier predictable, which is the one thing PKCE exists
         * to prevent.
         */
        private val random = SecureRandom()

        private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

        /** A fresh pair. Call once per authorization request and never reuse one. */
        fun generate(): PkceChallenge {
            val verifier = randomUrlSafe(VERIFIER_BYTES)
            return PkceChallenge(verifier = verifier, challenge = challengeOf(verifier))
        }

        /**
         * `BASE64URL(SHA256(ASCII(verifier)))`. The verifier is hashed as US-ASCII rather than the
         * platform default charset: it only ever contains base64url characters, so the two agree
         * here, but pinning it keeps that true if the alphabet is ever widened.
         */
        fun challengeOf(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(verifier.toByteArray(Charsets.US_ASCII))
            return encoder.encodeToString(digest)
        }

        /**
         * The opaque `state` value. It is not part of PKCE, but it is drawn from the same source and
         * carries the same requirement: unguessable, and unique per request. SG-4 maps it back to
         * the school the user picked when the callback arrives.
         */
        fun randomState(): String = randomUrlSafe(VERIFIER_BYTES)

        private fun randomUrlSafe(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            random.nextBytes(bytes)
            return encoder.encodeToString(bytes)
        }
    }
}
