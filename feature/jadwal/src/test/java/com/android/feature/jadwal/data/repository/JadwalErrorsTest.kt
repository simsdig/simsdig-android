package com.android.feature.jadwal.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class JadwalErrorsTest {

    /**
     * The server's own copy carries its registry code (AND-95), so a screenshot names one specific
     * refusal instead of a shape of refusal. The status is only the last resort, for a body that
     * said nothing usable — an HTML page from a proxy, or no body at all.
     */
    @Test
    fun `a refusal is rendered as the server's message with its code`() {
        val body = """
            { "success": false, "message": "Request failed",
              "errors": [ { "code": "E-100005", "field": "_root", "message": "Data tidak ditemukan" } ] }
        """.trimIndent()

        assertEquals("Data tidak ditemukan (E-100005)", JadwalErrors.httpErrorWithDetail(404, body))
    }

    @Test
    fun `a refusal with nothing to read falls back to the status`() {
        assertEquals("Terjadi kesalahan: 502", JadwalErrors.httpError(502))
        assertEquals("Terjadi kesalahan: 502", JadwalErrors.httpErrorWithDetail(502, "<html>gateway</html>"))
        assertEquals("Terjadi kesalahan: 500", JadwalErrors.httpErrorWithDetail(500, null))
    }

    // ---- the retry ----

    @Test
    fun `a read that trips over a dropped connection is tried again`() = runTest {
        var attempts = 0

        val result = retryWithBackoff {
            attempts++
            if (attempts < 3) throw IOException("unreachable") else "jadwal"
        }

        assertEquals("jadwal", result)
        assertEquals(3, attempts)
    }

    @Test
    fun `a connection that never comes back gives up after three attempts`() = runTest {
        var attempts = 0

        val thrown = runCatching {
            retryWithBackoff { attempts++; throw IOException("unreachable") }
        }.exceptionOrNull()

        assertTrue("the caller has to hear about it", thrown is IOException)
        assertEquals(3, attempts)
    }

    /**
     * Only a network failure is worth repeating. Anything else — a parse failure, a bug — would come
     * back identical three times over, so it is rethrown on the spot.
     */
    @Test
    fun `anything that is not a network failure is not retried`() = runTest {
        var attempts = 0

        val thrown = runCatching {
            retryWithBackoff { attempts++; throw IllegalStateException("gson blew up") }
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(1, attempts)
    }
}
