package com.android.core.common.oauth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PKCE is the only thing standing between an intercepted authorization code and a stolen session,
 * so the pair is pinned against the specification rather than against itself.
 *
 * The first test is RFC 7636 Appendix B's published vector. If the digest, the encoding or the
 * charset is ever changed, that test fails on a value the server independently computes the same
 * way, which a round-trip test written against our own output would not catch.
 */
class PkceChallengeTest {

    @Test
    fun `derives the challenge RFC 7636 Appendix B publishes for its verifier`() {
        val challenge = PkceChallenge.challengeOf(RFC_VERIFIER)

        assertEquals(RFC_CHALLENGE, challenge)
    }

    @Test
    fun `generates a verifier the server will accept`() {
        val pair = PkceChallenge.generate()

        assertTrue(
            "verifier length ${pair.verifier.length} is outside the 43..128 the RFC allows",
            pair.verifier.length in 43..128,
        )
        assertTrue(
            "verifier carries a character outside the unreserved set: ${pair.verifier}",
            pair.verifier.all { it in UNRESERVED },
        )
    }

    @Test
    fun `pairs its own verifier with its own challenge`() {
        val pair = PkceChallenge.generate()

        assertEquals(PkceChallenge.challengeOf(pair.verifier), pair.challenge)
    }

    @Test
    fun `announces S256, the only method the server registers the client for`() {
        assertEquals("S256", PkceChallenge.generate().method)
    }

    @Test
    fun `encodes base64url without padding, so the value survives a query string untouched`() {
        val challenge = PkceChallenge.generate().challenge

        assertTrue(
            "challenge carries a character that would need escaping: $challenge",
            challenge.all { it in UNRESERVED },
        )
        assertTrue("challenge is padded: $challenge", !challenge.contains('='))
    }

    @Test
    fun `never repeats a verifier, so one intercepted code cannot unlock the next`() {
        val verifiers = List(SAMPLE) { PkceChallenge.generate().verifier }

        assertEquals(SAMPLE, verifiers.toSet().size)
    }

    @Test
    fun `draws a fresh state for every request`() {
        assertNotEquals(PkceChallenge.randomState(), PkceChallenge.randomState())
    }

    @Test
    fun `keeps state url-safe, since it round-trips through the callback link`() {
        val state = PkceChallenge.randomState()

        assertTrue("state carries an unsafe character: $state", state.all { it in UNRESERVED })
    }

    private companion object {
        /** RFC 7636 Appendix B, verbatim. */
        const val RFC_VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        const val RFC_CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"

        /** The `unreserved` set of RFC 3986 that RFC 7636 section 4.1 restricts a verifier to. */
        val UNRESERVED = ('A'..'Z') + ('a'..'z') + ('0'..'9') + listOf('-', '.', '_', '~')

        const val SAMPLE = 500
    }
}
