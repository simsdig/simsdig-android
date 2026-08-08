package com.android.feature.cbt.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Play Integrity refusals (AND-66/CR-539) reuse status codes the attempt-start guards already
 * own — 403 is the surface guard, 400 is the passcode/window guard — so only the registry code in
 * `errors[]` tells them apart. Read the status code first and an emulator refusal reads as "ujian
 * ini tidak bisa dikerjakan lewat aplikasi ini", which is both wrong and unactionable.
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

    @Test
    fun `an emulator refusal beats the 403 surface guard`() {
        assertEquals(
            CbtErrors.INTEGRITY_EMULATOR,
            CbtErrors.attemptStartMessage(403, body(CbtErrors.INTEGRITY_EMULATOR_CODE)),
        )
    }

    @Test
    fun `an untrusted device beats the 403 surface guard`() {
        assertEquals(
            CbtErrors.INTEGRITY_DEVICE_UNTRUSTED,
            CbtErrors.attemptStartMessage(403, body(CbtErrors.INTEGRITY_DEVICE_UNTRUSTED_CODE)),
        )
    }

    @Test
    fun `a malformed token beats the 400 window guard`() {
        assertEquals(
            CbtErrors.INTEGRITY_TOKEN_INVALID,
            CbtErrors.attemptStartMessage(400, body(CbtErrors.INTEGRITY_TOKEN_INVALID_CODE)),
        )
    }

    @Test
    fun `a server still on the old CR- prefix is recognised the same way`() {
        // Only the prefix moves in Core's rename (CR-641/AND-94) — the digits, and therefore the
        // refusal, are the same one.
        assertEquals(CbtErrors.INTEGRITY_EMULATOR, CbtErrors.attemptStartMessage(403, body("CR-310047")))
        assertEquals(
            CbtErrors.INTEGRITY_TOKEN_INVALID,
            CbtErrors.attemptStartMessage(400, body("CR-310049")),
        )
    }

    @Test
    fun `an unrelated code leaves the existing guards alone`() {
        assertEquals(
            CbtErrors.SURFACE_NOT_ALLOWED,
            CbtErrors.attemptStartMessage(403, body("E-310001")),
        )
        assertEquals(
            CbtErrors.WRONG_PASSCODE,
            CbtErrors.attemptStartMessage(400, body("E-310002", field = "passcode")),
        )
        assertEquals(
            CbtErrors.EXAM_NOT_AVAILABLE,
            CbtErrors.attemptStartMessage(400, body("E-310002")),
        )
        assertEquals(CbtErrors.DEVICE_CONFLICT, CbtErrors.attemptStartMessage(409, null))
        assertEquals(CbtErrors.NOT_ROSTERED, CbtErrors.attemptStartMessage(404, null))
    }
}
