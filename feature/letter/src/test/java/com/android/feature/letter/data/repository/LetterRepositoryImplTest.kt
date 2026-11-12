package com.android.feature.letter.data.repository

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.letter.data.remote.LetterApiService
import com.android.feature.letter.data.remote.dto.LetterDetailResponse
import com.android.feature.letter.data.remote.dto.LetterResponse
import com.android.feature.letter.data.remote.dto.LettersResponse
import com.android.feature.letter.data.remote.dto.ListRecipientsResponse
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.letterAttachment
import com.android.feature.letter.resultDetail
import com.android.feature.letter.resultLetter
import com.android.feature.letter.resultListRecipients
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * How the letter repository answers, how often it asks, and what it remembers.
 *
 * Three rules run through the whole class. Only `getUserLetters` is wrapped in `retryWithBackoff`,
 * so a dropped connection costs three requests there and exactly one everywhere else. The 2-minute
 * `SessionScopedValue` behind that same call is served without touching the network unless
 * `forceRefresh` is true, and every write invalidates it. And every unwrap walks the same ladder —
 * transport, then body, then `success`, then the mapper — so the reader is told which of the four
 * actually failed.
 *
 * `deleteLetter`'s own 204 contract is covered by `LetterRepositoryDeleteTest`.
 */
class LetterRepositoryImplTest {

    private val apiService = mockk<LetterApiService>()
    private val repository = LetterRepositoryImpl(apiService)

    private val serverRefusal =
        """{"message":"Surat tidak ditemukan","errors":[{"code":"E-100005","field":"_root","message":"Surat tidak ditemukan"}]}"""

    private fun <T> nullBody(): Response<T> = Response.success(null)

    private fun errorBody(json: String) = json.toResponseBody("application/json".toMediaType())

    private fun createLetter() = CreateLetter(
        beginDate = "2026-08-28T07:00:00.000Z",
        reason = "Mengikuti lomba",
        recipientIds = listOf("user-2"),
        attachments = listOf(letterAttachment()),
        endDate = "2026-08-29T15:30:00.000Z",
        subject = "Permohonan Dispensasi",
        isPrinted = false,
        letterType = "DISPENSATION",
    )

    private fun letterActions() = LetterActions(
        beginDate = "2026-08-28T07:00:00.000Z",
        reason = "Mengikuti lomba",
        recipientIds = listOf("user-2"),
        attachments = emptyList(),
        endDate = "2026-08-29T15:30:00.000Z",
        subject = "Permohonan Dispensasi",
        isPrinted = false,
        letterType = "DISPENSATION",
        actions = "RESUBMIT",
    )

    private fun lettersOk() = Response.success(
        LettersResponse(result = listOf(resultLetter()), success = true)
    )

    // ---- the cache ----

    @Test
    fun `a second read inside the window never reaches the network`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns lettersOk()

        val first = repository.getUserLetters()
        val second = repository.getUserLetters()

        assertTrue(first is Resource.Success)
        assertEquals(
            (first as Resource.Success).data?.map { it.id },
            (second as Resource.Success).data?.map { it.id }
        )
        coVerify(exactly = 1) { apiService.getUserLetters(any(), any()) }
    }

    @Test
    fun `forceRefresh is the one thing that gets past the cache`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns lettersOk()

        repository.getUserLetters()
        repository.getUserLetters(forceRefresh = true)

        coVerify(exactly = 2) { apiService.getUserLetters(any(), any()) }
    }

    @Test
    fun `creating a letter drops the cached list`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns lettersOk()
        coEvery { apiService.createLetter(any()) } returns Response.success(
            LetterResponse(result = resultLetter(), success = true)
        )

        repository.getUserLetters()
        repository.createLetter(createLetter())
        repository.getUserLetters()

        // Twice, not once: without the invalidation the list would sit on the 2-minute cache and
        // not show the letter that was just filed.
        coVerify(exactly = 2) { apiService.getUserLetters(any(), any()) }
    }

    @Test
    fun `resubmitting a letter drops the cached list too`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns lettersOk()
        coEvery { apiService.updateLetter(any(), any()) } returns Response.success(
            LetterResponse(result = resultLetter(status = "PENDING"), success = true)
        )

        repository.getUserLetters()
        repository.updateLetter("letter-1", letterActions())
        repository.getUserLetters()

        coVerify(exactly = 2) { apiService.getUserLetters(any(), any()) }
    }

    @Test
    fun `a failed write leaves the cache alone`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns lettersOk()
        coEvery { apiService.createLetter(any()) } returns Response.error(422, errorBody(serverRefusal))

        repository.getUserLetters()
        repository.createLetter(createLetter())
        repository.getUserLetters()

        // Nothing changed server-side, so there is nothing to re-fetch.
        coVerify(exactly = 1) { apiService.getUserLetters(any(), any()) }
    }

    // ---- retries ----

    @Test
    fun `a dropped connection costs the list three attempts`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } throws IOException("unreachable")

        val result = repository.getUserLetters()

        // `retryWithBackoff(times = 3)`, and the list is the only call wrapped in it.
        coVerify(exactly = 3) { apiService.getUserLetters(any(), any()) }
        assertTrue(result is Resource.Error)
        assertEquals(ErrorMessages.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `the same drop costs the detail exactly one`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } throws IOException("unreachable")

        val result = repository.getLetterDetail("letter-1")

        coVerify(exactly = 1) { apiService.getLetterById("letter-1") }
        assertEquals(ErrorMessages.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a write is not retried either`() = runTest {
        coEvery { apiService.createLetter(any()) } throws IOException("unreachable")

        val result = repository.createLetter(createLetter())

        // Retrying a POST would risk filing the same letter twice.
        coVerify(exactly = 1) { apiService.createLetter(any()) }
        assertEquals(ErrorMessages.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a list read that eventually succeeds keeps the answer`() = runTest {
        var attempts = 0
        coEvery { apiService.getUserLetters(any(), any()) } answers {
            attempts++
            if (attempts == 1) throw IOException("flaky") else lettersOk()
        }

        val result = repository.getUserLetters()

        assertTrue(result is Resource.Success)
        assertEquals(listOf("letter-1"), (result as Resource.Success).data?.map { it.id })
        coVerify(exactly = 2) { apiService.getUserLetters(any(), any()) }
    }

    @Test
    fun `an HTTP-shaped throw is named as a server problem`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } throws
            HttpException(Response.error<Unit>(500, errorBody("{}")))
        coEvery { apiService.getListRecipients(any(), any(), any(), any()) } throws
            HttpException(Response.error<Unit>(500, errorBody("{}")))

        assertEquals(
            ErrorMessages.SERVER_ERROR,
            (repository.getLetterDetail("letter-1") as Resource.Error).message
        )
        assertEquals(
            ErrorMessages.SERVER_ERROR,
            (repository.getListRecipients() as Resource.Error).message
        )
    }

    @Test
    fun `anything else is reported in its own words`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } throws
            IllegalStateException("Gson gagal membaca body")
        coEvery { apiService.updateLetter(any(), any()) } throws IllegalStateException("boom")

        assertEquals(
            "Gson gagal membaca body",
            (repository.getLetterDetail("letter-1") as Resource.Error).message
        )
        assertEquals(
            "boom",
            (repository.updateLetter("letter-1", letterActions()) as Resource.Error).message
        )
    }

    // ---- the unwrap ladder ----

    @Test
    fun `a non-2xx reports the server's own copy with its registry code`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.error(404, errorBody(serverRefusal))

        val result = repository.getLetterDetail("letter-1")

        // AND-95: a screenshot names one specific refusal instead of a shape of refusal.
        assertEquals("Surat tidak ditemukan (E-100005)", (result as Resource.Error).message)
    }

    @Test
    fun `a write refused over one field carries that field, not just a flattened message`() = runTest {
        val refusal =
            """{"message":"Unprocessable Entity","errors":[{"code":"E-140002","field":"attachments","message":"Lampiran wajib diisi"}]}"""
        coEvery { apiService.createLetter(any()) } returns Response.error(422, errorBody(refusal))
        coEvery { apiService.updateLetter(any(), any()) } returns Response.error(422, errorBody(refusal))

        // Decomposed rather than flattened, so the form can put the refusal under the field it
        // names instead of floating it above the whole thing.
        listOf(
            repository.createLetter(createLetter()),
            repository.updateLetter("letter-1", letterActions()),
        ).forEach { result ->
            val error = result as Resource.Error
            assertEquals(
                "Lampiran wajib diisi (E-140002)",
                error.message
            )
            assertEquals(
                listOf(FieldError("attachments", "Lampiran wajib diisi (E-140002)")),
                error.fieldErrors
            )
        }
    }

    @Test
    fun `a non-2xx with nothing usable in it falls back to the status`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.error(502, errorBody("<html>bad gateway</html>"))

        val result = repository.getLetterDetail("letter-1")

        assertEquals("Terjadi kesalahan: 502", (result as Resource.Error).message)
    }

    @Test
    fun `a 2xx with no body at all is reported as empty`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns nullBody()
        coEvery { apiService.getLetterById("letter-1") } returns nullBody()
        coEvery { apiService.getListRecipients(any(), any(), any(), any()) } returns nullBody()

        assertEquals(
            ErrorMessages.EMPTY_RESPONSE,
            (repository.getUserLetters() as Resource.Error).message
        )
        assertEquals(
            ErrorMessages.EMPTY_RESPONSE,
            (repository.getLetterDetail("letter-1") as Resource.Error).message
        )
        assertEquals(
            ErrorMessages.EMPTY_RESPONSE,
            (repository.getListRecipients() as Resource.Error).message
        )
    }

    @Test
    fun `a 200 carrying success false is reported in the body's own words`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.success(
            LetterDetailResponse(result = null, success = false, message = "Surat sudah dihapus")
        )

        val result = repository.getLetterDetail("letter-1")

        assertEquals("Surat sudah dihapus", (result as Resource.Error).message)
    }

    @Test
    fun `a 200 saying only that it failed still says something`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.success(
            LetterDetailResponse(result = null, success = false, message = null)
        )

        assertEquals(
            ErrorMessages.UNEXPECTED_ERROR,
            (repository.getLetterDetail("letter-1") as Resource.Error).message
        )
    }

    @Test
    fun `a successful body the mapper cannot read is a parse failure, not an empty screen`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.success(
            LetterDetailResponse(result = null, success = true)
        )
        coEvery { apiService.createLetter(any()) } returns Response.success(
            LetterResponse(result = null, success = true)
        )

        assertEquals(
            ErrorMessages.PARSE_ERROR,
            (repository.getLetterDetail("letter-1") as Resource.Error).message
        )
        assertEquals(
            ErrorMessages.PARSE_ERROR,
            (repository.createLetter(createLetter()) as Resource.Error).message
        )
    }

    @Test
    fun `an empty list is a success, not a parse failure`() = runTest {
        coEvery { apiService.getUserLetters(any(), any()) } returns Response.success(
            LettersResponse(result = null, success = true)
        )

        val result = repository.getUserLetters()

        // `toDomainList` answers `emptyList()` where the single-letter mappers answer null, so a
        // reader with no letters sees the empty state rather than "Gagal memproses data".
        assertTrue(result is Resource.Success)
        assertEquals(emptyList<Any>(), (result as Resource.Success).data)
    }

    // ---- recipients: the one call with its own rules ----

    @Test
    fun `the recipient search is sent to the server with the letter type`() = runTest {
        coEvery { apiService.getListRecipients(any(), any(), any(), any()) } returns Response.success(
            ListRecipientsResponse(result = listOf(resultListRecipients()), success = true)
        )

        repository.getListRecipients(search = "  budi ", letterType = LetterType.DISPENSATION)

        // Filtering a downloaded page on the phone loses everyone past it (SG-457).
        coVerify(exactly = 1) { apiService.getListRecipients(1, RECIPIENT_PAGE_SIZE, "budi", "DISPENSATION") }
    }

    @Test
    fun `an empty recipient search sends no search and no type at all`() = runTest {
        coEvery { apiService.getListRecipients(any(), any(), any(), any()) } returns Response.success(
            ListRecipientsResponse(result = listOf(resultListRecipients()), success = true)
        )

        repository.getListRecipients(search = "   ")

        // `search=` with blanks would match nobody rather than everybody.
        coVerify(exactly = 1) { apiService.getListRecipients(1, RECIPIENT_PAGE_SIZE, null, null) }
    }

    @Test
    fun `the recipient list never checks the success flag`() = runTest {
        coEvery { apiService.getListRecipients(any(), any(), any(), any()) } returns Response.success(
            ListRecipientsResponse(result = listOf(resultListRecipients()), success = false, message = "gagal")
        )

        val result = repository.getListRecipients()

        // The only unwrap in the module that skips that rung — a body with `success: false` and a
        // populated `result` is served as if nothing were wrong.
        assertTrue(result is Resource.Success)
        assertEquals(listOf("user-2"), (result as Resource.Success).data?.map { it.id })
    }

    // ---- the happy paths ----

    @Test
    fun `a detail read returns the mapped letter`() = runTest {
        coEvery { apiService.getLetterById("letter-1") } returns Response.success(
            LetterDetailResponse(result = resultDetail(), success = true)
        )

        val result = repository.getLetterDetail("letter-1")

        assertTrue(result is Resource.Success)
        assertEquals("letter-1", (result as Resource.Success).data?.id)
        assertEquals(1, result.data?.history?.size)
    }

    @Test
    fun `a resubmit sends the body the mapper built, against the letter's own id`() = runTest {
        coEvery { apiService.updateLetter(any(), any()) } returns Response.success(
            LetterResponse(result = resultLetter(), success = true)
        )

        repository.updateLetter("letter-1", letterActions())

        coVerify {
            apiService.updateLetter(
                "letter-1",
                match { it.action == "RESUBMIT" && it.attachments == null }
            )
        }
    }
}
