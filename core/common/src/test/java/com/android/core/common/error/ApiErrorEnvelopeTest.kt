package com.android.core.common.error

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The envelope reader is the single place every error surface in the app goes through (AND-95), so
 * the rules that matter are pinned here: the code is always visible, an input-level error keeps its
 * field, and a body that says nothing usable still produces something to show.
 */
class ApiErrorEnvelopeTest {

    private fun body(errors: String, message: String = "Unprocessable Entity") = """
        { "success": false, "message": "$message", "meta": {}, "errors": [$errors], "result": null }
    """.trimIndent()

    @Test
    fun `a root error is shown with its code appended`() {
        val json = body(
            """{ "code": "E-520007", "field": "_root", "message": "Presensi Anda sudah tercatat" }""",
        )

        assertEquals(
            "Presensi Anda sudah tercatat (E-520007)",
            ApiErrorEnvelope.messageFor(409, json),
        )
    }

    @Test
    fun `field errors are shown when the envelope message is only generic status text`() {
        val json = body(
            """{ "code": "E-170012", "field": "photoKey", "message": "Foto wajib untuk alasan ini." }""",
        )

        val envelope = ApiErrorEnvelope.parse(json)

        assertEquals("Foto wajib untuk alasan ini. (E-170012)", envelope.displayMessage("fallback"))
        assertEquals(1, envelope.toFieldErrors().size)
        assertEquals("photoKey", envelope.toFieldErrors().first().field)
        assertEquals("Foto wajib untuk alasan ini. (E-170012)", envelope.toFieldErrors().first().message)
    }

    @Test
    fun `several field errors at once are all reported and all routable`() {
        val json = body(
            """
            { "code": "E-500009", "field": "email", "message": "Email ini sudah digunakan akun lain" },
            { "code": "E-100002", "field": "profile.father.nik", "message": "NIK harus 16 digit" }
            """.trimIndent(),
        )

        val envelope = ApiErrorEnvelope.parse(json)

        assertEquals(
            listOf("email", "profile.father.nik"),
            envelope.toFieldErrors().map { it.field },
        )
        assertTrue(envelope.displayMessage("fallback").contains("Email ini sudah digunakan akun lain (E-500009)"))
        assertTrue(envelope.displayMessage("fallback").contains("NIK harus 16 digit (E-100002)"))
    }

    @Test
    fun `a root error wins over the field entries beside it`() {
        val json = body(
            """
            { "code": "E-330012", "field": "_root", "message": "Ruangan sudah dipesan" },
            { "code": "E-330012", "field": "startTime", "message": "Ruangan sudah dipesan" }
            """.trimIndent(),
        )

        assertEquals("Ruangan sudah dipesan (E-330012)", ApiErrorEnvelope.messageFor(400, json))
    }

    @Test
    fun `an unknown code degrades to the server message plus that code, not to a blank`() {
        val json = body("""{ "code": "E-999999", "field": "_root", "message": "Fitur baru menolak" }""")

        assertEquals("Fitur baru menolak (E-999999)", ApiErrorEnvelope.messageFor(400, json))
    }

    @Test
    fun `a codeless error still shows its message`() {
        val json = body("""{ "field": "_root", "message": "Tanpa kode" }""")

        assertEquals("Tanpa kode", ApiErrorEnvelope.messageFor(400, json))
    }

    @Test
    fun `a body with nothing to say falls back to the status rather than an empty surface`() {
        assertEquals("Terjadi kesalahan: 500", ApiErrorEnvelope.messageFor(500, """{"success":false}"""))
        assertEquals("Terjadi kesalahan: 500", ApiErrorEnvelope.messageFor(500, "not json at all"))
        assertEquals("Terjadi kesalahan: 500", ApiErrorEnvelope.messageFor(500, null))
        assertEquals("Terjadi kesalahan: 500", ApiErrorEnvelope.messageFor(500, ""))
    }

    @Test
    fun `an envelope message with no errors array is used, and keeps a code when one exists`() {
        val json = """{ "success": false, "message": "Terlalu banyak permintaan" }"""

        assertEquals("Terlalu banyak permintaan", ApiErrorEnvelope.messageFor(429, json))
    }

    @Test
    fun `only the session-dead codes force a re-login`() {
        assertTrue(
            ApiErrorEnvelope.parse(body("""{ "code": "E-100013", "field": "_root", "message": "x" }""")).forcesReLogin,
        )
        // A wrong current password, an email already taken, a device already signed out: ordinary
        // form refusals in the auth (20) and user (50) blocks. Logging someone out over one of these
        // would destroy the session they still have.
        listOf("E-200002", "E-500009", "E-500010", "E-500014", "E-100005").forEach { code ->
            assertFalse(
                code,
                ApiErrorEnvelope.parse(body("""{ "code": "$code", "field": "_root", "message": "x" }""")).forcesReLogin,
            )
        }
    }

    /**
     * The code an expired OAuth access token comes back as. Ending the session on it is what made a
     * token refresh impossible before SG-4; it is the authenticator's to answer now, by refreshing.
     */
    @Test
    fun `an unauthenticated response is a refresh, not a dead session`() {
        assertFalse(
            ApiErrorEnvelope.parse(body("""{ "code": "E-100003", "field": "_root", "message": "x" }""")).forcesReLogin,
        )
    }

    @Test
    fun `the old CR- prefix still counts as the same session-dead code`() {
        assertTrue(
            ApiErrorEnvelope.parse(body("""{ "code": "CR-100013", "field": "_root", "message": "x" }""")).forcesReLogin,
        )
    }

    @Test
    fun `only Core's own 4xx envelope or a dead session is a refusal`() {
        val envelope = body("""{ "code": "E-310021", "field": "_root", "message": "x" }""")

        assertTrue(ApiErrorEnvelope.isRefusal(400, envelope))
        assertTrue(ApiErrorEnvelope.isRefusal(403, envelope))
        assertTrue(ApiErrorEnvelope.isRefusal(401, null))
        assertFalse(ApiErrorEnvelope.isRefusal(403, "<html>Blocked</html>"))
        assertFalse(ApiErrorEnvelope.isRefusal(404, null))
        assertFalse(ApiErrorEnvelope.isRefusal(429, envelope))
        assertFalse(ApiErrorEnvelope.isRefusal(503, envelope))
    }

    @Test
    fun `a code is never stamped twice when a message already quotes it`() {
        assertEquals("Sudah tercatat (E-520007)", ApiError.withCode("Sudah tercatat (E-520007)", "E-520007"))
    }
}
