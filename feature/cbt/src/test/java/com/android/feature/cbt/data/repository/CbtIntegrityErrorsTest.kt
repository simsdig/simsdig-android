package com.android.feature.cbt.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Play Integrity refusals (AND-66/CR-539) reuse status codes the attempt-start guards already
 * own — 403 is the surface guard, 400 is the passcode/window guard — so only the registry code in
 * `errors[]` tells them apart. Read the status code first and an emulator refusal reads as "ujian
 * ini tidak bisa dikerjakan lewat aplikasi ini", which is both wrong and unactionable.
 *
 * Every message also carries its code as a suffix (AND-95): the app replaces the server's wording
 * here, and the code is what lets a support screenshot name which refusal happened.
 */
class CbtIntegrityErrorsTest {

    private fun body(code: String, field: String = "_root") = """
        {
          "success": false,
          "message": "Forbidden",
          "errors": [
            { "code": "$code", "field": "$field", "message": "…" }
          ],
          "result": null
        }
    """.trimIndent()

    private fun withCode(message: String, code: String) = "$message ($code)"

    @Test
    fun `an emulator refusal beats the 403 surface guard`() {
        assertEquals(
            withCode(CbtErrors.INTEGRITY_EMULATOR, CbtErrors.INTEGRITY_EMULATOR_CODE),
            CbtErrors.attemptStartMessage(403, body(CbtErrors.INTEGRITY_EMULATOR_CODE)),
        )
    }

    /** A 400 that is not about the code would otherwise read as "exam not available yet". */
    @Test
    fun `a start without the required location is told so, not that the exam is unavailable`() {
        assertEquals(
            withCode(CbtErrors.LOCATION_REQUIRED, CbtErrors.LOCATION_REQUIRED_CODE),
            CbtErrors.attemptStartMessage(400, body(CbtErrors.LOCATION_REQUIRED_CODE)),
        )
    }

    @Test
    fun `an untrusted device beats the 403 surface guard`() {
        assertEquals(
            withCode(CbtErrors.INTEGRITY_DEVICE_UNTRUSTED, CbtErrors.INTEGRITY_DEVICE_UNTRUSTED_CODE),
            CbtErrors.attemptStartMessage(403, body(CbtErrors.INTEGRITY_DEVICE_UNTRUSTED_CODE)),
        )
    }

    @Test
    fun `a malformed token beats the 400 window guard`() {
        assertEquals(
            withCode(CbtErrors.INTEGRITY_TOKEN_INVALID, CbtErrors.INTEGRITY_TOKEN_INVALID_CODE),
            CbtErrors.attemptStartMessage(400, body(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)),
        )
    }

    @Test
    fun `a server still on the old CR- prefix is recognised the same way`() {
        // Only the prefix moves in Core's rename (CR-641/AND-94) — the digits, and therefore the
        // refusal, are the same one. The suffix quotes the code as the server sent it.
        assertEquals(
            withCode(CbtErrors.INTEGRITY_EMULATOR, "CR-310047"),
            CbtErrors.attemptStartMessage(403, body("CR-310047")),
        )
        assertEquals(
            withCode(CbtErrors.INTEGRITY_TOKEN_INVALID, "CR-310049"),
            CbtErrors.attemptStartMessage(400, body("CR-310049")),
        )
    }

    @Test
    fun `an unrelated code leaves the existing guards alone`() {
        assertEquals(
            withCode(CbtErrors.SURFACE_NOT_ALLOWED, "E-310001"),
            CbtErrors.attemptStartMessage(403, body("E-310001")),
        )
        assertEquals(
            withCode(CbtErrors.WRONG_PASSCODE, "E-310002"),
            CbtErrors.attemptStartMessage(400, body("E-310002", field = "passcode")),
        )
        assertEquals(
            withCode(CbtErrors.EXAM_NOT_AVAILABLE, "E-310002"),
            CbtErrors.attemptStartMessage(400, body("E-310002")),
        )
        assertEquals(CbtErrors.DEVICE_CONFLICT, CbtErrors.attemptStartMessage(409, null))
        assertEquals(CbtErrors.NOT_ROSTERED, CbtErrors.attemptStartMessage(404, null))
    }

    @Test
    fun `only the stale token code asks for a token retry, under either prefix`() {
        assertTrue(CbtErrors.isIntegrityTokenInvalid(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE))
        assertTrue(CbtErrors.isIntegrityTokenInvalid("CR-310049"))
        assertFalse(CbtErrors.isIntegrityTokenInvalid(CbtErrors.INTEGRITY_EMULATOR_CODE))
        assertFalse(CbtErrors.isIntegrityTokenInvalid(CbtErrors.INTEGRITY_DEVICE_UNTRUSTED_CODE))
        assertFalse(CbtErrors.isIntegrityTokenInvalid(null))
    }
}
