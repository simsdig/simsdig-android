package com.android.feature.studentcard.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentCardErrorsTest {

    private fun envelope(code: String, message: String, field: String = "_root") =
        """
        {
          "success": false,
          "message": "$message",
          "errors": [{ "code": "$code", "field": "$field", "message": "$message" }],
          "result": null
        }
        """.trimIndent()

    @Test
    fun `the servers sentence reaches the reader, with its code appended`() {
        val refusal = StudentCardErrors.refusalFor(
            httpCode = 403,
            body = envelope(StudentCardErrors.PROFILE_INCOMPLETE, "Profil belum lengkap, 3 isian lagi"),
        )

        assertEquals("Profil belum lengkap, 3 isian lagi (E-570002)", refusal.message)
        assertEquals(StudentCardErrors.PROFILE_INCOMPLETE, refusal.code)
    }

    @Test
    fun `the two refusals the student can act on offer the way to their profile`() {
        val incomplete = StudentCardErrors.refusalFor(403, envelope(StudentCardErrors.PROFILE_INCOMPLETE, "x"))
        val noPhoto = StudentCardErrors.refusalFor(403, envelope(StudentCardErrors.PHOTO_MISSING, "y", "image"))

        assertTrue(incomplete.fixableInApp)
        assertTrue(noPhoto.fixableInApp)
    }

    @Test
    fun `refusals owned by an administrator stay an explanation`() {
        // Letterhead and signing-position refusals (Core CR-798) fire on day one for a deployment
        // whose Settings are empty. A student cannot fix either, so no action is offered.
        val letterhead = StudentCardErrors.refusalFor(
            httpCode = 403,
            body = envelope("E-570009", "Kop surat belum lengkap: baris 1 masih kosong"),
        )

        assertEquals("Kop surat belum lengkap: baris 1 masih kosong (E-570009)", letterhead.message)
        assertFalse(letterhead.fixableInApp)
        assertFalse(letterhead.retryable)
    }

    @Test
    fun `a code this build has never seen still carries its own message`() {
        val refusal = StudentCardErrors.refusalFor(409, envelope("E-579999", "Alasan baru dari server"))

        assertEquals("Alasan baru dari server (E-579999)", refusal.message)
        assertFalse(refusal.fixableInApp)
    }

    @Test
    fun `a body that is not the envelope at all falls back to something readable`() {
        val refusal = StudentCardErrors.refusalFor(500, "<html>502 Bad Gateway</html>")

        assertEquals(StudentCardErrors.SERVER_MESSAGE, refusal.message)
        assertTrue(refusal.retryable)
    }

    @Test
    fun `only a server fault is worth asking again for`() {
        assertFalse(StudentCardErrors.refusalFor(403, envelope("E-570001", "x")).retryable)
        assertFalse(StudentCardErrors.refusalFor(404, envelope("E-570004", "x")).retryable)
        assertTrue(StudentCardErrors.refusalFor(503, null).retryable)
    }

    @Test
    fun `an expired session says so rather than blaming the card`() {
        assertEquals(StudentCardErrors.SESSION_MESSAGE, StudentCardErrors.refusalFor(401, null).message)
    }

    @Test
    fun `a dropped connection is retryable and explains why the card needs one`() {
        val refusal = StudentCardErrors.transportRefusal(StudentCardErrors.CONNECTION_MESSAGE)

        assertTrue(refusal.retryable)
        assertFalse(refusal.fixableInApp)
        assertEquals(StudentCardErrors.CONNECTION_MESSAGE, refusal.message)
    }
}
