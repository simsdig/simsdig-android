package com.android.feature.cbt.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Since CR-646 a committee's full answer reset deletes the attempt row, so every attempt-scoped
 * endpoint answers 404 (`E-310002`) on the id the app is holding (AND-96). CR-705 then wrote down
 * the whole set of refusals an attempt call can never recover from, and the taking client is
 * expected to stop rather than retry any of them.
 *
 * The recognition is by registry code, not status: 403 is shared by a refusal that ends the attempt
 * (`E-310035`) and one the capture loop is meant to shrug off (`E-310038`, camera off).
 */
class CbtAttemptGoneErrorsTest {

    private fun body(code: String) = """
        {
          "success": false,
          "message": "Not Found",
          "errors": [
            { "code": "$code", "field": "_root", "message": "Pengerjaan tidak ditemukan" }
          ],
          "result": null
        }
    """.trimIndent()

    private fun stamped(message: String, code: String) = "$message ($code)"

    /** The four calls that carry the student's work: a 404 they cannot read is still the end of
     *  the attempt, because there is nowhere left to save the answers either way. */
    private val authoritativeMappers: List<Pair<String, (Int, String?) -> String>> = listOf(
        "get" to CbtErrors::examAttemptErrorMessage,
        "autosave" to CbtErrors::saveAnswersErrorMessage,
        "submit" to CbtErrors::submitErrorMessage,
        "app-switch" to CbtErrors::appSwitchErrorMessage,
    )

    /** The five proctoring calls the runner fires and forgets. A failure here must never interrupt
     *  the exam (AND-52/AND-53 DoD), so only an explicit registry code may end the attempt. */
    private val fireAndForgetMappers: List<Pair<String, (Int, String?) -> String>> = listOf(
        "camera" to CbtErrors::cameraFrameErrorMessage,
        "mic" to CbtErrors::microphoneStateErrorMessage,
        "audio" to CbtErrors::audioChunkErrorMessage,
        "location" to CbtErrors::locationReportErrorMessage,
        "integrity-violation" to CbtErrors::integrityViolationErrorMessage,
    )

    /** Every mapper for a `…/exam-attempts/{attemptId}` call. */
    private val attemptMappers: List<Pair<String, (Int, String?) -> String>> =
        authoritativeMappers + fireAndForgetMappers

    @Test
    fun `every attempt endpoint reports a deleted attempt as a reset`() {
        attemptMappers.forEach { (name, mapper) ->
            val message = mapper(404, body(CbtErrors.ATTEMPT_GONE_CODE))
            assertEquals(name, stamped(CbtErrors.ATTEMPT_GONE, CbtErrors.ATTEMPT_GONE_CODE), message)
            assertTrue(name, CbtErrors.isAttemptGone(message))
            assertTrue(name, CbtErrors.isAttemptUnreachable(message))
        }
    }

    @Test
    fun `every attempt endpoint reports the lost-access refusals as terminal`() {
        // CR-705's other three. E-310001 is the one a student actually reads: denyOrHide answers a
        // dropped participant with the exam's own 404 rather than the roster refusal.
        val lostAccessCodes = listOf(
            CbtErrors.EXAM_GONE_CODE,
            CbtErrors.NOT_ATTEMPT_OWNER_CODE,
            CbtErrors.NOT_ROSTERED_CODE,
        )

        attemptMappers.forEach { (name, mapper) ->
            lostAccessCodes.forEach { code ->
                // The status differs per code (404 for E-310001, 403 for the other two); what the
                // mapper reads is the code, so the status is deliberately the "wrong" one here.
                val message = mapper(403, body(code))
                assertEquals("$name/$code", stamped(CbtErrors.ATTEMPT_ACCESS_LOST, code), message)
                assertTrue("$name/$code", CbtErrors.isAttemptUnreachable(message))
                assertFalse("$name/$code", CbtErrors.isAttemptGone(message))
            }
        }
    }

    @Test
    fun `a benign capture 403 is not terminal`() {
        // E-310038 (cameraMode OFF) and the audio mute-state 403 share their status with E-310035
        // but carry no terminal code, so they must fall through to the "capture disabled" branch —
        // otherwise every camera-off exam would end itself on the first frame upload.
        val cameraOff = CbtErrors.cameraFrameErrorMessage(403, body("E-310038"))
        assertEquals(stamped(CbtErrors.CAMERA_CAPTURE_DISABLED, "E-310038"), cameraOff)
        assertFalse(CbtErrors.isAttemptUnreachable(cameraOff))

        val audioMuted = CbtErrors.audioChunkErrorMessage(403, body("E-310039"))
        assertEquals(stamped(CbtErrors.AUDIO_CAPTURE_DISABLED, "E-310039"), audioMuted)
        assertFalse(CbtErrors.isAttemptUnreachable(audioMuted))
    }

    @Test
    fun `a closed attempt stays closed rather than unreachable`() {
        // E-310008 (no longer IN_PROGRESS) and E-310022 (past the deadline) are terminal for the
        // autosave loop too, but they mean the opposite thing: the attempt is still there, and the
        // student still has to be able to hand it in.
        listOf("E-310008", "E-310022").forEach { code ->
            val message = CbtErrors.saveAnswersErrorMessage(400, body(code))
            assertEquals(stamped(CbtErrors.ATTEMPT_CLOSED, code), message)
            assertTrue(code, CbtErrors.isAttemptClosed(message))
            assertFalse(code, CbtErrors.isAttemptUnreachable(message))
        }
    }

    @Test
    fun `a 404 with no error body still reads as a reset on the calls that carry the answers`() {
        // A proxy's own 404, or a body the envelope can't parse: on the GET, autosave, submit and
        // app-switch routes there is nowhere left to save the student's work either way, so
        // guessing "transient" would only restart a retry loop that can never succeed.
        authoritativeMappers.forEach { (name, mapper) ->
            assertEquals(name, CbtErrors.ATTEMPT_GONE, mapper(404, null))
            assertTrue(name, CbtErrors.isAttemptUnreachable(mapper(404, "not json")))
        }
    }

    @Test
    fun `a 404 with no error body does not end the attempt from a proctoring call`() {
        // AND-133: attemptTerminalMessage is shared by all nine mappers, so the bare-404 fallback
        // was ending live exams — and wiping the local answers — over a route missing from the
        // deployment or an nginx 404 on the 5s mic poll. Without a registry code naming the reset,
        // these five have to fall through to their own branch and let the next tick carry on.
        fireAndForgetMappers.forEach { (name, mapper) ->
            listOf(null, "not json", "").forEach { errorBody ->
                val message = mapper(404, errorBody)
                assertEquals("$name/${errorBody ?: "null"}", CbtErrors.EXAM_ATTEMPT_NOT_FOUND, message)
                assertFalse("$name/${errorBody ?: "null"}", CbtErrors.isAttemptUnreachable(message))
                assertFalse("$name/${errorBody ?: "null"}", CbtErrors.isAttemptGone(message))
            }
        }
    }

    @Test
    fun `the fixed-message predicates survive the appended registry code`() {
        // AND-95 stamps the code onto every message this object returns, so a caller comparing with
        // `==` against the bare constant would silently stop recognising either state.
        assertTrue(CbtErrors.isAttemptGone(stamped(CbtErrors.ATTEMPT_GONE, "E-310002")))
        assertTrue(CbtErrors.isAttemptGone(CbtErrors.ATTEMPT_GONE))

        assertFalse(CbtErrors.isAttemptGone(null))
        assertFalse(CbtErrors.isAttemptUnreachable(null))
        assertFalse(CbtErrors.isAttemptGone(CbtErrors.ATTEMPT_CLOSED))
        assertFalse(CbtErrors.isAttemptClosed(CbtErrors.ATTEMPT_GONE))
    }

    @Test
    fun `a server still on the old CR- prefix is recognised the same way`() {
        // Only the prefix moves in Core's rename (AND-94); the serial is what decides the branch.
        assertTrue(CbtErrors.isAttemptGone(CbtErrors.examAttemptErrorMessage(404, body("CR-310002"))))
        assertTrue(
            CbtErrors.isAttemptAccessLost(CbtErrors.saveAnswersErrorMessage(403, body("CR-310035")))
        )
    }

    @Test
    fun `attempt start keeps its own 404`() {
        // POST /exams/{examId}/attempts is not attempt-scoped: its 404 is the roster guard, and a
        // student who was never rostered has no attempt to be sent back to restart.
        assertEquals(CbtErrors.NOT_ROSTERED, CbtErrors.attemptStartMessage(404, null))
        assertFalse(CbtErrors.isAttemptUnreachable(CbtErrors.attemptStartMessage(404, null)))
    }
}
