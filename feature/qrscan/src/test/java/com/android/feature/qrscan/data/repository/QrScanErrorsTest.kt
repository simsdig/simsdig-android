package com.android.feature.qrscan.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The refusal table is the contract between the server's error codes and what the student sees, so
 * it is pinned here: every documented code keeps its own wording, and — more importantly — its own
 * answer to "does the camera keep running".
 */
class QrScanErrorsTest {

    private val documentedCodes = listOf(
        QrScanErrors.PAYLOAD_UNRECOGNISED,
        QrScanErrors.RATE_LIMITED,
        QrScanErrors.SESSION_UNKNOWN,
        QrScanErrors.CODE_STALE,
        QrScanErrors.SESSION_CLOSED,
        QrScanErrors.NOT_ENROLLED,
        QrScanErrors.ALREADY_RECORDED,
    )

    @Test
    fun `every documented code produces a distinct non-empty message`() {
        val messages = documentedCodes.map {
            QrScanErrors.refusalFor(code = it, serverMessage = null, httpCode = 400).message
        }

        messages.forEach { assertTrue("message must not be blank", it.isNotBlank()) }
        assertEquals("messages must be distinct", messages.size, messages.toSet().size)
    }

    @Test
    fun `a documented code never falls back to the server message`() {
        documentedCodes.forEach { code ->
            val refusal = QrScanErrors.refusalFor(
                code = code,
                serverMessage = "pesan server",
                httpCode = 400,
            )

            assertEquals(code, refusal.code)
            assertNotEquals("pesan server", refusal.message)
        }
    }

    @Test
    fun `a stale code keeps the camera scanning`() {
        val refusal = QrScanErrors.refusalFor(QrScanErrors.CODE_STALE, null, 400)

        assertTrue(refusal.recoverable)
        assertEquals(0, refusal.cooldownSeconds)
    }

    @Test
    fun `an unrecognised payload and an unknown session keep the camera scanning`() {
        listOf(QrScanErrors.PAYLOAD_UNRECOGNISED, QrScanErrors.SESSION_UNKNOWN).forEach { code ->
            assertTrue(code, QrScanErrors.refusalFor(code, null, 400).recoverable)
        }
    }

    @Test
    fun `the rate limit pauses scanning instead of stopping it`() {
        val refusal = QrScanErrors.refusalFor(QrScanErrors.RATE_LIMITED, null, 429)

        assertTrue(refusal.recoverable)
        assertTrue(refusal.cooldownSeconds > 0)
    }

    @Test
    fun `a closed session and a missing enrolment stop scanning`() {
        listOf(QrScanErrors.SESSION_CLOSED, QrScanErrors.NOT_ENROLLED).forEach { code ->
            assertFalse(code, QrScanErrors.refusalFor(code, null, 400).recoverable)
        }
    }

    @Test
    fun `an already-recorded scan stops, and is flagged as the outcome the user wanted`() {
        val refusal = QrScanErrors.refusalFor(QrScanErrors.ALREADY_RECORDED, null, 409)

        assertFalse(refusal.recoverable)
        assertTrue(refusal.alreadyDone)
    }

    @Test
    fun `a code this build has never seen keeps the server's own message`() {
        val refusal = QrScanErrors.refusalFor(
            code = "E-529999",
            serverMessage = "Kode dari fitur baru ditolak",
            httpCode = 400,
        )

        // The server's own copy survives, and the code it came with is still named — that is the
        // whole point of the suffix for a refusal this build has never heard of (AND-95).
        assertEquals("Kode dari fitur baru ditolak (E-529999)", refusal.message)
        assertTrue("an unknown 400 should still be re-aimable", refusal.recoverable)
    }

    @Test
    fun `a server still on the old CR- prefix is recognised the same way`() {
        // Core renames the prefix in CR-641 (AND-94); a build in the field can meet either side of
        // that deploy, and a stale code has to stay re-aimable on both. The suffix quotes the code
        // as the server sent it, so only that part differs.
        val legacy = QrScanErrors.refusalFor("CR-520006", serverMessage = "pesan server", httpCode = 400)
        val current = QrScanErrors.refusalFor(QrScanErrors.CODE_STALE, "pesan server", 400)

        assertEquals(current.message.substringBefore(" ("), legacy.message.substringBefore(" ("))
        assertTrue(legacy.message, legacy.message.endsWith("(CR-520006)"))
        assertTrue(legacy.recoverable)
    }

    @Test
    fun `an unknown code on an auth or conflict answer stops scanning`() {
        listOf(401, 403, 409).forEach { status ->
            val refusal = QrScanErrors.refusalFor(code = null, serverMessage = null, httpCode = status)
            assertFalse(status.toString(), refusal.recoverable)
            assertTrue(refusal.message.isNotBlank())
        }
    }

    @Test
    fun `a request that never reached the server is recoverable`() {
        val refusal = QrScanErrors.fallbackFor(serverMessage = null, httpCode = null)

        assertTrue(refusal.recoverable)
        assertEquals(QrScanErrors.CONNECTION_MESSAGE, refusal.message)
    }
}
