package com.android.feature.attendance.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The punch endpoint refuses with 422 and puts the reason in `errors[]`, not in the envelope
 * `message`. Reading only the message is what turned every refusal into "Terjadi kesalahan: 422" —
 * unactionable for the reader and unreportable for anyone trying to diagnose it.
 */
class AttendanceErrorsTest {

    @Test
    fun `a field-level error is surfaced, not just the generic envelope message`() {
        val body = """
            {
              "success": false,
              "message": "Unprocessable Entity",
              "errors": [
                { "code": "CR-170012", "field": "photoKey", "message": "Foto wajib untuk alasan ini." }
              ],
              "result": null
            }
        """.trimIndent()

        val message = ErrorMessages.httpErrorWithDetail(422, body)

        assertTrue(message, message.contains("Foto wajib untuk alasan ini."))
    }

    @Test
    fun `every distinct field error is reported, so a multi-field refusal is not half-told`() {
        val body = """
            {
              "success": false,
              "message": "Unprocessable Entity",
              "errors": [
                { "field": "reasonCode", "message": "Alasan tidak dikenal." },
                { "field": "latitude", "message": "Koordinat wajib untuk slot bergeofence." }
              ]
            }
        """.trimIndent()

        val message = ErrorMessages.httpErrorWithDetail(422, body)

        assertTrue(message, message.contains("Alasan tidak dikenal."))
        assertTrue(message, message.contains("Koordinat wajib untuk slot bergeofence."))
    }

    @Test
    fun `an envelope message repeated in errors is not said twice`() {
        val body = """
            {
              "success": false,
              "message": "Presensi sudah tercatat.",
              "errors": [ { "field": "_root", "message": "Presensi sudah tercatat." } ]
            }
        """.trimIndent()

        assertEquals("Presensi sudah tercatat.", ErrorMessages.httpErrorWithDetail(409, body))
    }

    @Test
    fun `a body with nothing to say falls back to the status code rather than an empty toast`() {
        assertEquals("Terjadi kesalahan: 500", ErrorMessages.httpErrorWithDetail(500, """{"success":false}"""))
        assertEquals("Terjadi kesalahan: 500", ErrorMessages.httpErrorWithDetail(500, "not json at all"))
        assertEquals("Terjadi kesalahan: 500", ErrorMessages.httpErrorWithDetail(500, null))
    }
}
