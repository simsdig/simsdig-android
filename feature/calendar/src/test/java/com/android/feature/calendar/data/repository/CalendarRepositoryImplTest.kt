package com.android.feature.calendar.data.repository

import com.android.core.common.Resource
import com.android.feature.calendar.TODAY
import com.android.feature.calendar.data.remote.CalendarApiService
import com.android.feature.calendar.data.remote.dto.CalendarEntryDto
import com.android.feature.calendar.data.remote.dto.CalendarEntryListResponse
import com.android.feature.calendar.data.remote.dto.CalendarEntryResponse
import com.android.feature.calendar.data.remote.dto.CalendarImpactDto
import com.android.feature.calendar.data.remote.dto.CalendarImpactResponse
import com.android.feature.calendar.domain.model.AttendanceStatus
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.StatusCount
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.draft
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class CalendarRepositoryImplTest {

    private val api = mockk<CalendarApiService>()
    private val repository = CalendarRepositoryImpl(api)

    private fun <T> error(code: Int, body: String) =
        Response.error<T>(code, body.toResponseBody("application/json".toMediaType()))

    private val month = TODAY.withDayOfMonth(1) to TODAY.withDayOfMonth(31)

    private fun listResponse() = Response.success(
        CalendarEntryListResponse(
            success = true,
            result = listOf(CalendarEntryDto(id = "e-1", kind = "EVENT", title = "Class Meeting", startDate = "2026-12-14")),
        ),
    )

    /** Core's 409 body for rule 19, with the impact the server measured in `meta.impact`. */
    private val confirmationBody = """
        {"success":false,"message":"Perubahan ini mengubah presensi","meta":{"impact":{
          "touchesPastOrToday":true,"liftsStartedHoliday":false,"startsToday":true,
          "held":{"total":214,"byStatus":{"PRESENT":214}},
          "released":{"total":12,"byStatus":{"PRESENT":10,"ABSENT":2},"absent":2},
          "requiresConfirmation":true}},
         "errors":[{"code":"E-420010","field":"confirm","message":"Perubahan ini mengubah presensi"}]}
    """.trimIndent()

    /**
     * Rule 19's refusal is a question, not a failure: `409 E-420010` carries the impact the server
     * measured in `meta.impact`, so the form can ask the manager with the server's own numbers.
     */
    @Test
    fun `a save refused for confirmation comes back as the question, with both sides of the impact`() = runTest {
        coEvery { api.createEntry(any()) } returns error(409, confirmationBody)

        val result = repository.createEntry(draft(), confirm = false).last()

        val outcome = (result as Resource.Success).data as WriteOutcome.NeedsConfirmation
        assertEquals(listOf(StatusCount(AttendanceStatus.PRESENT, 214)), outcome.impact.held)
        assertEquals(listOf(StatusCount(AttendanceStatus.PRESENT, 10), StatusCount(AttendanceStatus.ABSENT, 2)), outcome.impact.released)
        assertTrue(outcome.impact.startsToday)
    }

    @Test
    fun `the question is recognised by its code, whatever status carries it`() = runTest {
        coEvery { api.updateEntry(any(), any()) } returns error(422, confirmationBody)

        val result = repository.updateEntry("e-1", EntryChanges(endDate = TODAY), confirm = false).last()

        assertTrue((result as Resource.Success).data is WriteOutcome.NeedsConfirmation)
    }

    @Test
    fun `a delete refused for confirmation is a question too`() = runTest {
        coEvery { api.deleteEntry(any(), any()) } returns error(409, confirmationBody)

        val result = repository.deleteEntry("e-1", confirm = false).last()

        assertTrue((result as Resource.Success).data is WriteOutcome.NeedsConfirmation)
    }

    @Test
    fun `another refusal is reported in the server's words with its code`() = runTest {
        coEvery { api.updateEntry(any(), any()) } returns error(
            422,
            """{"success":false,"message":"Libur yang sudah dimulai tidak bisa dibatalkan","errors":[{"code":"E-420009","field":"_root","message":"Libur yang sudah dimulai tidak bisa dibatalkan"}]}""",
        )

        val result = repository.updateEntry("e-1", EntryChanges(endDate = TODAY), confirm = true).last()

        assertEquals("Libur yang sudah dimulai tidak bisa dibatalkan (E-420009)", (result as Resource.Error).message)
    }

    @Test
    fun `a 409 for anything else is an error, not a question`() = runTest {
        coEvery { api.createEntry(any()) } returns error(409, """{"errors":[{"code":"E-999999","message":"Konflik"}]}""")

        assertTrue(repository.createEntry(draft(), confirm = false).last() is Resource.Error)
    }

    @Test
    fun `a write is never retried when the connection drops, and says it was offline`() = runTest {
        coEvery { api.createEntry(any()) } throws IOException("reset")

        val result = repository.createEntry(draft(), confirm = true).last() as Resource.Error

        assertTrue(result.isOffline)
        coVerify(exactly = 1) { api.createEntry(any()) }
    }

    @Test
    fun `a read is retried on a dropped connection before it gives up`() = runTest {
        coEvery { api.getEntries(any(), any()) } throws IOException("reset")

        val result = repository.getEntries(month.first, month.second).last()

        assertTrue((result as Resource.Error).isOffline)
        coVerify(exactly = 3) { api.getEntries(any(), any()) }
    }

    @Test
    fun `a month is read once within the cache window, and again after any write`() = runTest {
        coEvery { api.getEntries(any(), any()) } returns listResponse()
        coEvery { api.deleteEntry(any(), any()) } returns Response.success(Unit)

        repository.getEntries(month.first, month.second).last()
        repository.getEntries(month.first, month.second).last()
        coVerify(exactly = 1) { api.getEntries("2026-12-01", "2026-12-31") }

        val deleted = repository.deleteEntry("e-1", confirm = true).last()
        assertEquals(WriteOutcome.Done(null), (deleted as Resource.Success).data)

        repository.getEntries(month.first, month.second).last()
        coVerify(exactly = 2) { api.getEntries("2026-12-01", "2026-12-31") }
    }

    @Test
    fun `a forced refresh skips the cache`() = runTest {
        coEvery { api.getEntries(any(), any()) } returns listResponse()

        repository.getEntries(month.first, month.second).last()
        repository.getEntries(month.first, month.second, forceRefresh = true).last()

        coVerify(exactly = 2) { api.getEntries(any(), any()) }
    }

    @Test
    fun `a list the server marks unsuccessful is an error, not an empty month`() = runTest {
        coEvery { api.getEntries(any(), any()) } returns Response.success(CalendarEntryListResponse(success = false, message = "Gagal"))

        assertEquals("Gagal", (repository.getEntries(month.first, month.second).last() as Resource.Error).message)
    }

    @Test
    fun `a preview answers the impact, and one with no impact in it is an error`() = runTest {
        coEvery { api.previewImpact(any()) } returns Response.success(
            CalendarImpactResponse(success = true, result = CalendarImpactDto(touchesPastOrToday = false)),
        )
        val clean = repository.previewImpact(ImpactAction.Delete("e-1")).last()
        assertTrue((clean as Resource.Success).data!!.held.isEmpty())

        coEvery { api.previewImpact(any()) } returns Response.success(CalendarImpactResponse(success = true, result = null))
        assertTrue(repository.previewImpact(ImpactAction.Delete("e-1")).last() is Resource.Error)
    }

    @Test
    fun `a save whose answer cannot be read still went through`() = runTest {
        coEvery { api.createEntry(any()) } returns Response.success(CalendarEntryResponse(success = true, result = null))

        assertEquals(WriteOutcome.Done(null), (repository.createEntry(draft(), confirm = false).last() as Resource.Success).data)
    }
}
