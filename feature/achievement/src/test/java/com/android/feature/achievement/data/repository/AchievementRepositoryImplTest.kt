package com.android.feature.achievement.data.repository

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.feature.achievement.data.remote.AchievementApiService
import com.android.feature.achievement.data.remote.dto.AchievementDeleteResponse
import com.android.feature.achievement.data.remote.dto.AchievementMemberDto
import com.android.feature.achievement.data.remote.dto.AchievementMemberUserDto
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.AchievementVerifyRequest
import com.android.feature.achievement.data.remote.dto.DeletedAchievement
import com.android.feature.achievement.data.remote.dto.ResultAchievement
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidateDto
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.UpdateAchievement
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * What the achievement repository does with the five answers it can get, and how many times it asks.
 *
 * The count is half the point. `retryWithBackoff` wraps the three reads and neither write, because a
 * `POST` that timed out may already have filed the achievement and a retry would leave a duplicate
 * row the submitter cannot see, let alone delete. Nothing about that asymmetry is visible from the
 * outside — both shapes answer with the same `Resource.Error` — so a well-meaning "wrap the writes
 * too" tidy-up would look like an improvement and pass every test that only reads the result.
 *
 * The routing is the other half: three different failure mappings are in play here, and a
 * copy-paste between two of these methods compiles and behaves plausibly. Each one is pinned to the
 * call that is supposed to use it.
 */
@OptIn(ExperimentalCoroutinesApi::class) // testScheduler.currentTime, for the backoff cost
class AchievementRepositoryImplTest {

    private val api = mockk<AchievementApiService>()

    /** Fresh per test, because the two-minute `SessionScopedValue` lives on the instance. */
    private val repository = AchievementRepositoryImpl(api)

    // ---- getMyAchievements ----

    @Test
    fun `the list is read and mapped, one page wide enough to hold all of it`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns Response.success(
            AchievementsResponse(success = true, result = listOf(row("ach-1"), row("ach-2")))
        )

        val achievements = repository.getMyAchievements().success()

        assertEquals(listOf("ach-1", "ach-2"), achievements.map { it.id })
        // The screen filters by type/level/year in memory, so a server default of 10 would silently
        // hide the eleventh prestasi behind a filter that claims to see everything.
        coVerify(exactly = 1) { api.getMyAchievements(page = 1, limit = 1000) }
    }

    @Test
    fun `a second read inside the two-minute window never reaches the network`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = listOf(row("ach-1"))))

        repository.getMyAchievements()
        val second = repository.getMyAchievements().success()

        coVerify(exactly = 1) { api.getMyAchievements(any(), any()) }
        assertEquals(listOf("ach-1"), second.map { it.id })
    }

    @Test
    fun `a pull to refresh goes past the cache`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))

        repository.getMyAchievements()
        repository.getMyAchievements(forceRefresh = true)

        coVerify(exactly = 2) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `a failed read is not cached, so the next one actually asks again`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns errorResponse(500, "<html>gateway</html>")
        repository.getMyAchievements().error()

        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = listOf(row("ach-1"))))

        assertEquals(listOf("ach-1"), repository.getMyAchievements().success().map { it.id })
    }

    @Test
    fun `a 200 the server itself calls a failure is one`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns Response.success(
            AchievementsResponse(success = false, message = "Gagal memuat prestasi", result = emptyList())
        )

        assertEquals("Gagal memuat prestasi", repository.getMyAchievements().error().message)
    }

    @Test
    fun `a 200 that calls itself a failure and explains nothing still says something`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = false, message = null))

        assertEquals(AchievementErrors.UNEXPECTED_ERROR, repository.getMyAchievements().error().message)
    }

    @Test
    fun `a 200 with no body at all is not an empty list of prestasi`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns Response.success<AchievementsResponse>(null)

        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.getMyAchievements().error().message)
    }

    @Test
    fun `a 200 carrying no result is an empty list rather than a failure`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = null))

        assertEquals(emptyList<Any>(), repository.getMyAchievements().success())
    }

    /**
     * The reads are retried three times over three seconds of backoff. That cost is deliberate on a
     * flaky school connection, and it is also why the writes below must never inherit it.
     */
    @Test
    fun `a dropped connection on a read costs three attempts`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } throws IOException("unreachable")

        val error = repository.getMyAchievements().error()

        assertEquals(AchievementErrors.CONNECTION_ERROR, error.message)
        coVerify(exactly = 3) { api.getMyAchievements(any(), any()) }
        assertEquals("1s then 2s of backoff between the three", 3000L, testScheduler.currentTime)
    }

    /**
     * `retryWithBackoff` catches `IOException` and nothing else, and a non-2xx `Response` is not an
     * exception in Retrofit at all — so a server that is up and refusing answers once, while a
     * server that is unreachable costs three. The two look identical from the screen.
     */
    @Test
    fun `a 500 is delivered on the first attempt, unlike a dropped connection`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns errorResponse(500, "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 500", repository.getMyAchievements().error().message)
        coVerify(exactly = 1) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `a thrown HTTP failure is reported as a server error`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))

        assertEquals(AchievementErrors.SERVER_ERROR, repository.getMyAchievements().error().message)
        coVerify(exactly = 1) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `anything else thrown still reaches the screen as a sentence`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.getMyAchievements().error().message)

        coEvery { api.getMyAchievements(any(), any()) } throws NullPointerException()
        assertEquals(
            AchievementErrors.UNEXPECTED_ERROR,
            repository.getMyAchievements(forceRefresh = true).error().message
        )
    }

    // ---- which failure mapping each call uses ----

    /**
     * The list route flattens a refusal through `httpErrorWithDetail`: the server's own copy with
     * its registry code, and no field-level decomposition — there is no form here to write onto.
     */
    @Test
    fun `a refusal on the list route arrives as the server's own copy, code attached`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            errorResponse(403, envelope("E-120009", "_root", "Bukan peserta prestasi ini"))

        val error = repository.getMyAchievements().error()

        assertEquals("Bukan peserta prestasi ini (E-120009)", error.message)
        assertEquals(emptyList<FieldError>(), error.fieldErrors)
    }

    /**
     * The same body on the detail route reads differently on purpose. `detailError` keys off the
     * registry code rather than the status, so `E-120009` — a **403 on a row that exists** — says
     * the achievement is out of reach instead of repeating the server's phrasing, and never says
     * "tidak ditemukan", which a participant would read as "yours was deleted".
     */
    @Test
    fun `the same refusal on the detail route is routed through detailError instead`() = runTest {
        coEvery { api.getAchievement(any()) } returns
            errorResponse(403, envelope("E-120009", "_root", "Bukan peserta prestasi ini"))

        val error = repository.getAchievement("ach-1").error()

        assertTrue(error.message!!.startsWith(AchievementErrors.DETAIL_FORBIDDEN))
        assertTrue(AchievementErrors.isDetailForbidden(error.message))
    }

    /**
     * A write decomposes instead of flattening: Core names the input at fault in `errors[]`, and the
     * form has a slot for each of them, so "photoKey" belongs under the photo picker rather than in
     * a toast floating over the whole form (CR-727).
     */
    @Test
    fun `a refused create names the input at fault`() = runTest {
        coEvery { api.createAchievement(any()) } returns
            errorResponse(400, envelope("E-120010", "photoKey", "Berkas tidak dikenali"))

        val error = repository.createAchievement(createRequest()).error()

        assertEquals(
            listOf(FieldError("photoKey", "Berkas tidak dikenali (E-120010)")),
            error.fieldErrors
        )
        assertEquals("Berkas tidak dikenali (E-120010)", error.message)
    }

    @Test
    fun `a refused edit names its input the same way`() = runTest {
        coEvery { api.updateAchievement(any(), any()) } returns
            errorResponse(400, envelope("E-120006", "attachmentKey", "Hanya verifikator yang dapat menghapus"))

        val error = repository.updateAchievement(updateRequest()).error()

        assertEquals(
            listOf(FieldError("attachmentKey", "Hanya verifikator yang dapat menghapus (E-120006)")),
            error.fieldErrors
        )
    }

    /**
     * The one refusal shape that belongs to no input. It is left on the message for the toast rather
     * than pinned to whichever field happened to be first.
     */
    @Test
    fun `a root refusal on a write stays off the fields`() = runTest {
        coEvery { api.createAchievement(any()) } returns
            errorResponse(403, envelope("E-120007", "_root", "Hanya verifikator yang dapat mencatat prestasi sekolah"))

        val error = repository.createAchievement(createRequest()).error()

        assertEquals(emptyList<FieldError>(), error.fieldErrors)
        assertEquals("Hanya verifikator yang dapat mencatat prestasi sekolah (E-120007)", error.message)
    }

    @Test
    fun `every call treats a 200 that says success false as a failure`() = runTest {
        coEvery { api.getAchievement(any()) } returns
            Response.success(AchievementResponse(success = false, message = "Tidak boleh"))
        assertEquals("Tidak boleh", repository.getAchievement("ach-1").error().message)

        coEvery { api.createAchievement(any()) } returns
            Response.success(AchievementResponse(success = false, message = "Tidak boleh"))
        assertEquals("Tidak boleh", repository.createAchievement(createRequest()).error().message)

        coEvery { api.updateAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = false, message = "Tidak boleh"))
        assertEquals("Tidak boleh", repository.updateAchievement(updateRequest()).error().message)

        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns
            Response.success(TeamMemberCandidatesResponse(success = false, message = "Tidak boleh"))
        assertEquals("Tidak boleh", repository.getTeamMemberCandidates().error().message)

        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = false, message = "Tidak boleh"))
        assertEquals("Tidak boleh", repository.getMyAchievements().error().message)
    }

    // ---- getAchievement ----

    @Test
    fun `the detail is read by the id it was asked for`() = runTest {
        coEvery { api.getAchievement(any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-7")))

        assertEquals("ach-7", repository.getAchievement("ach-7").success().id)
        coVerify(exactly = 1) { api.getAchievement("ach-7") }
    }

    /**
     * Never served from the cached list, even when that list holds the very row being asked for:
     * `/me` is scoped to the reader's own participations, while a verifier's detail read is not, and
     * a row opened from a notification may not be in `/me` at all.
     */
    @Test
    fun `the detail is not answered out of the list the cache is already holding`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = listOf(row("ach-1"))))
        coEvery { api.getAchievement(any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1")))

        repository.getMyAchievements()
        repository.getAchievement("ach-1")

        coVerify(exactly = 1) { api.getAchievement("ach-1") }
    }

    @Test
    fun `a detail whose result is missing is a parse failure, not an empty screen`() = runTest {
        coEvery { api.getAchievement(any()) } returns
            Response.success(AchievementResponse(success = true, result = null))

        assertEquals(AchievementErrors.PARSE_ERROR, repository.getAchievement("ach-1").error().message)
    }

    @Test
    fun `a detail with no body at all reports the empty response`() = runTest {
        coEvery { api.getAchievement(any()) } returns Response.success<AchievementResponse>(null)

        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.getAchievement("ach-1").error().message)
    }

    @Test
    fun `a dropped connection on the detail read costs three attempts too`() = runTest {
        coEvery { api.getAchievement(any()) } throws IOException("unreachable")

        assertEquals(AchievementErrors.CONNECTION_ERROR, repository.getAchievement("ach-1").error().message)
        coVerify(exactly = 3) { api.getAchievement("ach-1") }
    }

    @Test
    fun `a 500 on the detail read is answered once`() = runTest {
        coEvery { api.getAchievement(any()) } returns errorResponse(500, "<html>gateway</html>")

        assertEquals("Terjadi kesalahan: 500", repository.getAchievement("ach-1").error().message)
        coVerify(exactly = 1) { api.getAchievement("ach-1") }
    }

    @Test
    fun `the detail read reports a thrown HTTP failure as a server error`() = runTest {
        coEvery { api.getAchievement(any()) } throws HttpException(errorResponse<Unit>(503, "unavailable"))

        assertEquals(AchievementErrors.SERVER_ERROR, repository.getAchievement("ach-1").error().message)
    }

    // ---- createAchievement / updateAchievement: the writes are never retried ----

    /**
     * One attempt, and only one. A `POST` that timed out may have reached Core and filed the
     * achievement anyway; retrying it would leave a duplicate row nothing in this app can show the
     * submitter, let alone delete. Better to report the failure and let them look.
     */
    @Test
    fun `a dropped connection while filing is not retried`() = runTest {
        coEvery { api.createAchievement(any()) } throws IOException("unreachable")

        assertEquals(
            AchievementErrors.CONNECTION_ERROR,
            repository.createAchievement(createRequest()).error().message
        )
        coVerify(exactly = 1) { api.createAchievement(any()) }
        assertEquals("no backoff at all on a write", 0L, testScheduler.currentTime)
    }

    @Test
    fun `a dropped connection while saving an edit is not retried either`() = runTest {
        coEvery { api.updateAchievement(any(), any()) } throws IOException("unreachable")

        assertEquals(
            AchievementErrors.CONNECTION_ERROR,
            repository.updateAchievement(updateRequest()).error().message
        )
        coVerify(exactly = 1) { api.updateAchievement(any(), any()) }
    }

    @Test
    fun `a 500 on either write is answered once`() = runTest {
        coEvery { api.createAchievement(any()) } returns errorResponse(500, "<html>gateway</html>")
        assertEquals("Terjadi kesalahan: 500", repository.createAchievement(createRequest()).error().message)
        coVerify(exactly = 1) { api.createAchievement(any()) }

        coEvery { api.updateAchievement(any(), any()) } returns errorResponse(500, "<html>gateway</html>")
        assertEquals("Terjadi kesalahan: 500", repository.updateAchievement(updateRequest()).error().message)
        coVerify(exactly = 1) { api.updateAchievement(any(), any()) }
    }

    @Test
    fun `an edit is addressed to the record it names`() = runTest {
        coEvery { api.updateAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-9")))

        assertEquals("ach-9", repository.updateAchievement(updateRequest(id = "ach-9")).success().id)
        coVerify(exactly = 1) { api.updateAchievement("ach-9", any()) }
    }

    @Test
    fun `a write whose result never arrives is a parse failure`() = runTest {
        coEvery { api.createAchievement(any()) } returns
            Response.success(AchievementResponse(success = true, result = null))
        assertEquals(AchievementErrors.PARSE_ERROR, repository.createAchievement(createRequest()).error().message)

        coEvery { api.updateAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = null))
        assertEquals(AchievementErrors.PARSE_ERROR, repository.updateAchievement(updateRequest()).error().message)
    }

    @Test
    fun `a write with no body at all reports the empty response`() = runTest {
        coEvery { api.createAchievement(any()) } returns Response.success<AchievementResponse>(null)
        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.createAchievement(createRequest()).error().message)

        coEvery { api.updateAchievement(any(), any()) } returns Response.success<AchievementResponse>(null)
        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.updateAchievement(updateRequest()).error().message)
    }

    @Test
    fun `the writes report a thrown failure the same way the reads do`() = runTest {
        coEvery { api.createAchievement(any()) } throws HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals(AchievementErrors.SERVER_ERROR, repository.createAchievement(createRequest()).error().message)

        coEvery { api.updateAchievement(any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))
        assertEquals(AchievementErrors.SERVER_ERROR, repository.updateAchievement(updateRequest()).error().message)

        coEvery { api.updateAchievement(any(), any()) } throws IllegalStateException("gson blew up")
        assertEquals("gson blew up", repository.updateAchievement(updateRequest()).error().message)
    }

    // ---- the cache, from the write side ----

    /**
     * A newly filed achievement has to appear in the list the submitter is sent back to. Without the
     * invalidation the cached `/me` answers for up to two minutes and the prestasi they just filed
     * is simply missing — which reads as a failed save.
     */
    @Test
    fun `filing an achievement drops the cached list so the next read refetches`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))
        coEvery { api.createAchievement(any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1")))

        repository.getMyAchievements()
        repository.createAchievement(createRequest())
        repository.getMyAchievements()

        coVerify(exactly = 2) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `saving an edit drops it too`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))
        coEvery { api.updateAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1")))

        repository.getMyAchievements()
        repository.updateAchievement(updateRequest())
        repository.getMyAchievements()

        coVerify(exactly = 2) { api.getMyAchievements(any(), any()) }
    }

    /** Nothing changed server-side, so throwing away a good list would only cost a round trip. */
    @Test
    fun `a write that failed leaves the cached list alone`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = listOf(row("ach-1"))))
        coEvery { api.createAchievement(any()) } returns errorResponse(400, envelope("E-120008", "members", "Jumlah peserta"))

        repository.getMyAchievements()
        repository.createAchievement(createRequest()).error()
        repository.getMyAchievements()

        coVerify(exactly = 1) { api.getMyAchievements(any(), any()) }
    }

    // ---- moderation ----

    @Test
    fun `the school-wide list carries the status and is never answered from the cache`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = listOf(row("ach-1"))))

        repository.getAchievements(status = "PENDING")
        val second = repository.getAchievements(status = "PENDING").success()

        assertEquals(listOf("ach-1"), second.map { it.id })
        coVerify(exactly = 2) { api.getAchievements(page = 1, limit = 1000, status = "PENDING") }
    }

    @Test
    fun `no status is a null query rather than an empty one`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))

        repository.getAchievements(status = null).success()

        coVerify(exactly = 1) { api.getAchievements(page = 1, limit = 1000, status = null) }
    }

    @Test
    fun `a refused school-wide read arrives as the server's copy`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } returns
            errorResponse(403, envelope("E-120002", "_root", "Tidak berwenang"))

        assertEquals("Tidak berwenang (E-120002)", repository.getAchievements().error().message)
    }

    @Test
    fun `a dropped connection on the school-wide read is a connection error after three attempts`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } throws IOException("unreachable")

        assertEquals(AchievementErrors.CONNECTION_ERROR, repository.getAchievements().error().message)
        coVerify(exactly = 3) { api.getAchievements(any(), any(), any()) }
    }

    @Test
    fun `a school-wide read with no body reports the empty response`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } returns Response.success<AchievementsResponse>(null)

        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.getAchievements().error().message)
    }

    @Test
    fun `a school-wide read the server calls a failure is one`() = runTest {
        coEvery { api.getAchievements(any(), any(), any()) } returns
            Response.success(AchievementsResponse(success = false, message = "Gagal memuat prestasi"))

        assertEquals("Gagal memuat prestasi", repository.getAchievements().error().message)
    }

    @Test
    fun `an approval sends APPROVED with no note and returns the new state`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1").copy(status = "APPROVED")))

        val achievement = repository.verifyAchievement("ach-1", approve = true, note = null).success()

        assertEquals("APPROVED", achievement.status)
        coVerify(exactly = 1) { api.verifyAchievement("ach-1", AchievementVerifyRequest("APPROVED", null)) }
    }

    @Test
    fun `a rejection sends REJECTED with its note`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1").copy(status = "REJECTED")))

        repository.verifyAchievement("ach-1", approve = false, note = "Foto buram").success()

        coVerify(exactly = 1) { api.verifyAchievement("ach-1", AchievementVerifyRequest("REJECTED", "Foto buram")) }
    }

    @Test
    fun `a refused verification names the input at fault`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } returns
            errorResponse(400, envelope("E-120011", "note", "Catatan wajib diisi"))

        val error = repository.verifyAchievement("ach-1", approve = false, note = "x").error()

        assertEquals(listOf(FieldError("note", "Catatan wajib diisi (E-120011)")), error.fieldErrors)
    }

    @Test
    fun `verifying an achievement that is no longer pending surfaces the server's message`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } returns
            errorResponse(409, envelope("E-120003", "_root", "Prestasi sudah diverifikasi"))

        val error = repository.verifyAchievement("ach-1", approve = true, note = null).error()

        assertEquals("Prestasi sudah diverifikasi (E-120003)", error.message)
        assertEquals("E-120003", error.code)
    }

    @Test
    fun `a verification is not retried when the connection drops`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } throws IOException("boom")

        assertEquals(AchievementErrors.CONNECTION_ERROR, repository.verifyAchievement("ach-1", true, null).error().message)
        coVerify(exactly = 1) { api.verifyAchievement(any(), any()) }
    }

    @Test
    fun `a verification with no result is a parse failure`() = runTest {
        coEvery { api.verifyAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = null))

        assertEquals(AchievementErrors.PARSE_ERROR, repository.verifyAchievement("ach-1", true, null).error().message)
    }

    @Test
    fun `a verification drops the cached list`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))
        coEvery { api.verifyAchievement(any(), any()) } returns
            Response.success(AchievementResponse(success = true, result = row("ach-1")))

        repository.getMyAchievements()
        repository.verifyAchievement("ach-1", approve = true, note = null).success()
        repository.getMyAchievements()

        coVerify(exactly = 2) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `a deletion addresses the record and drops the cached list`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))
        coEvery { api.deleteAchievement(any()) } returns
            Response.success(AchievementDeleteResponse(success = true, result = DeletedAchievement("ach-1")))

        repository.getMyAchievements()
        repository.deleteAchievement("ach-1").success()
        repository.getMyAchievements()

        coVerify(exactly = 1) { api.deleteAchievement("ach-1") }
        coVerify(exactly = 2) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `a refused deletion carries the server's message and keeps the cache`() = runTest {
        coEvery { api.getMyAchievements(any(), any()) } returns
            Response.success(AchievementsResponse(success = true, result = emptyList()))
        coEvery { api.deleteAchievement(any()) } returns
            errorResponse(403, envelope("E-120002", "_root", "Tidak dapat menghapus"))

        repository.getMyAchievements()
        val error = repository.deleteAchievement("ach-1").error()
        repository.getMyAchievements()

        assertEquals("Tidak dapat menghapus (E-120002)", error.message)
        coVerify(exactly = 1) { api.getMyAchievements(any(), any()) }
    }

    @Test
    fun `a 404 on a deletion with no envelope still carries the not-found code`() = runTest {
        coEvery { api.deleteAchievement(any()) } returns errorResponse(404, "<html>not found</html>")

        assertEquals(AchievementErrors.RECORD_NOT_FOUND_CODE, repository.deleteAchievement("ach-1").error().code)
    }

    @Test
    fun `a deletion is not retried and reports an empty or failed answer`() = runTest {
        coEvery { api.deleteAchievement(any()) } throws IOException("boom")
        assertEquals(AchievementErrors.CONNECTION_ERROR, repository.deleteAchievement("ach-1").error().message)
        coVerify(exactly = 1) { api.deleteAchievement(any()) }

        coEvery { api.deleteAchievement(any()) } returns Response.success(null)
        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.deleteAchievement("ach-1").error().message)

        coEvery { api.deleteAchievement(any()) } returns
            Response.success(AchievementDeleteResponse(success = false, message = "Gagal"))
        assertEquals("Gagal", repository.deleteAchievement("ach-1").error().message)
    }

    // ---- getTeamMemberCandidates ----

    /**
     * The picker's typed filter has to reach the server: the school-wide list is a page wide, and a
     * search the route never sees narrows nothing.
     */
    @Test
    fun `the typed search reaches the candidates route`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns Response.success(
            TeamMemberCandidatesResponse(
                success = true,
                result = listOf(TeamMemberCandidateDto(id = "user-2", name = "Rani"))
            )
        )

        val candidates = repository.getTeamMemberCandidates("rani").success()

        assertEquals(listOf("Rani"), candidates.map { it.name })
        coVerify(exactly = 1) { api.getTeamMemberCandidates(page = 1, limit = 1000, search = "rani") }
    }

    @Test
    fun `no search at all is a null rather than an empty filter`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns
            Response.success(TeamMemberCandidatesResponse(success = true, result = emptyList()))

        repository.getTeamMemberCandidates()

        coVerify(exactly = 1) { api.getTeamMemberCandidates(page = 1, limit = 1000, search = null) }
    }

    @Test
    fun `the candidates route flattens its refusal like the list route does`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns
            errorResponse(403, envelope("E-100015", "_root", "Unable to authorize you."))

        val error = repository.getTeamMemberCandidates().error()

        assertEquals("Unable to authorize you. (E-100015)", error.message)
        assertFalse("this route has no detail-forbidden wording", AchievementErrors.isDetailForbidden(error.message))
    }

    @Test
    fun `a dropped connection while listing candidates costs three attempts`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } throws IOException("unreachable")

        assertEquals(AchievementErrors.CONNECTION_ERROR, repository.getTeamMemberCandidates().error().message)
        coVerify(exactly = 3) { api.getTeamMemberCandidates(any(), any(), any()) }
    }

    @Test
    fun `the candidates route reports a thrown failure as a server error`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } throws
            HttpException(errorResponse<Unit>(503, "unavailable"))

        assertEquals(AchievementErrors.SERVER_ERROR, repository.getTeamMemberCandidates().error().message)
    }

    @Test
    fun `candidates with no body and candidates with no result are told apart`() = runTest {
        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns
            Response.success<TeamMemberCandidatesResponse>(null)
        assertEquals(AchievementErrors.EMPTY_RESPONSE, repository.getTeamMemberCandidates().error().message)

        coEvery { api.getTeamMemberCandidates(any(), any(), any()) } returns
            Response.success(TeamMemberCandidatesResponse(success = true, result = null))
        assertEquals(emptyList<Any>(), repository.getTeamMemberCandidates().success())
    }

    // ---- helpers ----

    private fun row(id: String) = ResultAchievement(
        id = id,
        name = "Juara 1 OSN",
        participantType = "INDIVIDUAL",
        submittedById = "user-self",
        members = listOf(
            AchievementMemberDto(
                id = "member-1",
                user = AchievementMemberUserDto(id = "user-self", name = "Fauzan")
            )
        ),
        type = "SAINS",
        level = "PROVINSI",
        date = "2026-05-10T00:00:00.000Z",
        organizer = "Dinas Pendidikan Provinsi",
        rank = 1,
        status = "PENDING"
    )

    private fun createRequest() = CreateAchievement(
        participantType = "INDIVIDUAL",
        memberIds = listOf("user-self"),
        type = "SAINS",
        level = "PROVINSI",
        name = "Juara 1 OSN",
        date = "2026-05-10T00:00:00.000Z",
        organizer = "Dinas Pendidikan Provinsi",
        rank = 1,
        photoKey = "uploads/foto.jpg"
    )

    private fun updateRequest(id: String = "ach-1") = UpdateAchievement(id = id, name = "Juara 2 OSN")

    private fun <T> errorResponse(code: Int, body: String): Response<T> =
        Response.error(code, body.toResponseBody("application/json".toMediaType()))

    private fun envelope(code: String, field: String, message: String) = """
        { "success": false, "message": "Request failed",
          "errors": [ { "code": "$code", "field": "$field", "message": "$message" } ] }
    """.trimIndent()

    private fun <T> Resource<T>.success(): T {
        assertTrue("expected a success, got a ${this::class.simpleName}", this is Resource.Success)
        return (this as Resource.Success).data!!
    }

    private fun <T> Resource<T>.error(): Resource.Error<T> {
        assertTrue("expected a refusal, got a ${this::class.simpleName}", this is Resource.Error)
        return this as Resource.Error<T>
    }
}
