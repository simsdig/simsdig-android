package com.android.feature.extracurricular.data.repository

import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.CLUB_SLUG
import com.android.feature.extracurricular.FakeExtracurricularApiService
import com.android.feature.extracurricular.club
import com.android.feature.extracurricular.detailBody
import com.android.feature.extracurricular.draftOf
import com.android.feature.extracurricular.faq
import com.android.feature.extracurricular.httpError
import com.android.feature.extracurricular.itemDto
import com.android.feature.extracurricular.listBody
import com.android.feature.extracurricular.member
import com.android.feature.extracurricular.memberBody
import com.android.feature.extracurricular.membershipBody
import com.android.feature.extracurricular.membershipDto
import com.android.feature.extracurricular.ok
import com.android.feature.extracurricular.okWith
import com.android.feature.extracurricular.program
import com.android.feature.extracurricular.schedule
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * The repository is where this feature's two server surfaces are chosen between, and where the
 * pembina's save is turned from "what the form now says" into "what actually changed".
 *
 * Both are decisions no screen can see the result of. A club list assembled from the wrong route
 * simply misses the advisor's DRAFT clubs; a save that resends an untouched array deletes and
 * recreates every row in it. So what is pinned here is the request that travelled, not the state
 * that came back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtracurricularRepositoryImplTest {

    private val api = FakeExtracurricularApiService()
    private val session = mockk<SessionRepository>()

    private fun repository(vararg permissions: String): ExtracurricularRepositoryImpl {
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions.toList()))
        return ExtracurricularRepositoryImpl(apiService = api, sessionRepository = session)
    }

    // ---------- getExtracurriculars: which surface answers ----------

    /**
     * `own:extracurricular` and nothing else. `canBrowseCatalogue` is `canExactly(submit:…)`, which
     * a pembina does not hold, so the catalogue is never asked — and its projection has no
     * `advisorId` anyway, so settling for it would leave them unable to manage their own club.
     */
    @Test
    fun `an advisor reads their own records and never the catalogue`() = runTest {
        val repo = repository("own:extracurricular")

        val result = repo.getExtracurriculars()

        assertEquals(listOf("records"), api.calls)
        assertEquals(CLUB_ID, (result as Resource.Success).data?.single()?.id)
    }

    @Test
    fun `a student reads the catalogue and never the advisor records`() = runTest {
        val repo = repository("submit:extracurricular")

        repo.getExtracurriculars()

        assertEquals(listOf("browse"), api.calls)
    }

    /** A pembina who also holds `submit` is a real shape: both lists, and their own first. */
    @Test
    fun `holding both permissions reads both surfaces, the advisor's first`() = runTest {
        val repo = repository("own:extracurricular", "submit:extracurricular")

        repo.getExtracurriculars()

        assertEquals(listOf("records", "browse"), api.calls)
    }

    /**
     * Neither permission still asks the catalogue: `catalogue = if (browses || !advisor)`, and a
     * user who is not an advisor takes that second branch. The server refuses them, which is the
     * answer the screen shows.
     */
    @Test
    fun `a session with neither permission still asks the catalogue and is refused there`() = runTest {
        api.browseAnswer = { httpError(403) }
        val repo = repository()

        val result = repo.getExtracurriculars()

        assertEquals(listOf("browse"), api.calls)
        assertTrue(result is Resource.Error)
    }

    /**
     * `manage:all` satisfies `can(own:extracurricular)` through the CASL wildcards but not the
     * literal `canExactly(submit:extracurricular)` — so an admin reads the records route alone.
     */
    @Test
    fun `a manage-all admin reads the records route only`() = runTest {
        val repo = repository("manage:all")

        repo.getExtracurriculars()

        assertEquals(listOf("records"), api.calls)
    }

    /**
     * Both surfaces carry the same club, and only the advisor's copy can say it is a draft. The
     * advisor's list is flattened first, so `distinctBy` keeps that one.
     */
    @Test
    fun `the advisor's copy of a club wins over the catalogue's`() = runTest {
        api.advisorListAnswer = { ok(listBody(itemDto(status = "DRAFT"))) }
        api.browseAnswer = { ok(listBody(itemDto(status = null), itemDto(id = "club-2", slug = "futsal"))) }
        val repo = repository("own:extracurricular", "submit:extracurricular")

        val items = (repo.getExtracurriculars() as Resource.Success).data.orEmpty()

        assertEquals(listOf(CLUB_ID, "club-2"), items.map { it.id })
        assertTrue("the DRAFT flag only survives on the advisor's copy", items.first().isDraft)
    }

    /**
     * The half-failure the ticket names: the advisor's route fails, the catalogue answers, and the
     * pembina's DRAFT clubs vanish with nothing said. Pinned as the behaviour it is, so that a
     * future decision to surface it is a deliberate change rather than an accident.
     */
    @Test
    fun `a failed advisor call beside a good catalogue is reported as success, silently`() = runTest {
        api.advisorListAnswer = { httpError(500) }
        api.browseAnswer = { ok(listBody(itemDto(id = "club-2", slug = "futsal"))) }
        val repo = repository("own:extracurricular", "submit:extracurricular")

        val result = repo.getExtracurriculars()

        assertTrue(result is Resource.Success)
        assertEquals(listOf("club-2"), (result as Resource.Success).data.orEmpty().map { it.id })
        assertNull(result.message)
    }

    /** Only when *neither* call produced a usable list does the failure reach the screen. */
    @Test
    fun `both surfaces failing surfaces the catalogue's error`() = runTest {
        api.advisorListAnswer = { httpError(500, """{"message":"records down"}""") }
        api.browseAnswer = { httpError(503, """{"message":"catalogue down"}""") }
        val repo = repository("own:extracurricular", "submit:extracurricular")

        val result = repo.getExtracurriculars()

        assertEquals("catalogue down", (result as Resource.Error).message)
    }

    @Test
    fun `an envelope that says success false is reported with the server's own message`() = runTest {
        api.browseAnswer = { ok(listBody().copy(success = false, message = "Belum ada ekskul")) }
        val repo = repository("submit:extracurricular")

        assertEquals("Belum ada ekskul", (repo.getExtracurriculars() as Resource.Error).message)
    }

    @Test
    fun `a 200 with no body at all is an empty response, not an empty list`() = runTest {
        api.browseAnswer = { ok(null) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            ExtracurricularErrors.EMPTY_RESPONSE,
            (repo.getExtracurriculars() as Resource.Error).message,
        )
    }

    // ---------- getExtracurriculars: the cache ----------

    @Test
    fun `a second read inside the window is served from the cache`() = runTest {
        val repo = repository("submit:extracurricular")

        repo.getExtracurriculars()
        val second = repo.getExtracurriculars()

        assertEquals(1, api.countOf("browse"))
        assertEquals(CLUB_ID, (second as Resource.Success).data?.single()?.id)
    }

    @Test
    fun `forceRefresh goes past the cache`() = runTest {
        val repo = repository("submit:extracurricular")

        repo.getExtracurriculars()
        repo.getExtracurriculars(forceRefresh = true)

        assertEquals(2, api.countOf("browse"))
    }

    @Test
    fun `a failed read caches nothing`() = runTest {
        api.browseAnswer = { httpError(500) }
        val repo = repository("submit:extracurricular")

        repo.getExtracurriculars()
        repo.getExtracurriculars()

        assertEquals(2, api.countOf("browse"))
    }

    /** The cards carry the title, the banner and the schedules, so a saved club invalidates them. */
    @Test
    fun `a saved club clears the list cache`() = runTest {
        val repo = repository("own:extracurricular")
        repo.getExtracurriculars()

        repo.updateClub(CLUB_ID, club(), draftOf().copy(title = "Basket Putri"))
        repo.getExtracurriculars()

        assertEquals(2, api.countOf("records"))
    }

    @Test
    fun `a save that failed leaves the list cache standing`() = runTest {
        api.updateClubAnswer = { httpError(500) }
        val repo = repository("own:extracurricular")
        repo.getExtracurriculars()

        repo.updateClub(CLUB_ID, club(), draftOf().copy(title = "Basket Putri"))
        repo.getExtracurriculars()

        assertEquals(1, api.countOf("records"))
    }

    // ---------- getExtracurricularDetail ----------

    @Test
    fun `an advisor with an id is answered by the club's own record`() = runTest {
        val repo = repository("own:extracurricular")

        val result = repo.getExtracurricularDetail(CLUB_SLUG, CLUB_ID)

        assertEquals(listOf("byId"), api.calls)
        assertEquals(CLUB_ID, (result as Resource.Success).data?.id)
    }

    @Test
    fun `a blank id is no id at all, so the slug route answers`() = runTest {
        val repo = repository("own:extracurricular")

        repo.getExtracurricularDetail(CLUB_SLUG, "   ")

        assertEquals(listOf("browseDetail"), api.calls)
    }

    /** A 403 on the record means they advise some *other* club; the student page is still right. */
    @Test
    fun `a refused record falls through to the slug route`() = runTest {
        api.byIdAnswer = { httpError(403) }
        val repo = repository("own:extracurricular")

        val result = repo.getExtracurricularDetail(CLUB_SLUG, CLUB_ID)

        assertEquals(listOf("byId", "browseDetail"), api.calls)
        assertTrue(result is Resource.Success)
    }

    /**
     * The reverse fallback, and its one condition: it fires only when the record was never asked
     * for — the ability had not resolved when the screen opened — not when it was asked and refused.
     */
    @Test
    fun `a 403 from the slug route retries the record, but only when it was never tried`() = runTest {
        api.browseDetailAnswer = { httpError(403) }
        val repo = repository("submit:extracurricular")

        val result = repo.getExtracurricularDetail(CLUB_SLUG, CLUB_ID)

        assertEquals(listOf("browseDetail", "byId"), api.calls)
        assertTrue(result is Resource.Success)
    }

    @Test
    fun `a record that was already refused is not retried after the slug route also refuses`() = runTest {
        api.byIdAnswer = { httpError(403) }
        api.browseDetailAnswer = { httpError(403) }
        val repo = repository("own:extracurricular")

        repo.getExtracurricularDetail(CLUB_SLUG, CLUB_ID)

        assertEquals(listOf("byId", "browseDetail"), api.calls)
    }

    /** 404 is the club, not the transport, so it is named before the generic http message. */
    @Test
    fun `a missing club is named rather than reported as a status code`() = runTest {
        api.browseDetailAnswer = { httpError(404, """{"message":"Not Found"}""") }
        val repo = repository("submit:extracurricular")

        assertEquals(
            ExtracurricularErrors.NOT_FOUND,
            (repo.getExtracurricularDetail(CLUB_SLUG) as Resource.Error).message,
        )
    }

    @Test
    fun `a 200 whose envelope carries no club is an empty response`() = runTest {
        api.browseDetailAnswer = { ok(detailBody(dto = null)) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            ExtracurricularErrors.EMPTY_RESPONSE,
            (repo.getExtracurricularDetail(CLUB_SLUG) as Resource.Error).message,
        )
    }

    @Test
    fun `a detail envelope that says success false is reported with its own message`() = runTest {
        api.browseDetailAnswer = { ok(detailBody().copy(success = false, message = "Ekskul diarsipkan")) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            "Ekskul diarsipkan",
            (repo.getExtracurricularDetail(CLUB_SLUG) as Resource.Error).message,
        )
    }

    // ---------- retries ----------

    /** Every read is wrapped in `retryWithBackoff(times = 3)`, so a dropped connection costs three. */
    @Test
    fun `a read retries three times before reporting a connection problem`() = runTest {
        api.browseAnswer = { throw IOException("no route to host") }
        val repo = repository("submit:extracurricular")

        val result = repo.getExtracurriculars()

        assertEquals(3, api.countOf("browse"))
        assertEquals(ExtracurricularErrors.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a read that recovers on the third attempt returns the list`() = runTest {
        var attempts = 0
        api.browseAnswer = {
            attempts++
            if (attempts < 3) throw IOException("flaky") else ok(listBody(itemDto()))
        }
        val repo = repository("submit:extracurricular")

        assertTrue(repo.getExtracurriculars() is Resource.Success)
        assertEquals(3, attempts)
    }

    /** A POST must never be blindly re-sent — a retried join would be a duplicate application. */
    @Test
    fun `a join is attempted exactly once`() = runTest {
        api.joinAnswer = { throw IOException("no route to host") }
        val repo = repository("submit:extracurricular")

        val result = repo.join(CLUB_ID)

        assertEquals(1, api.countOf("join"))
        assertEquals(ExtracurricularErrors.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a write is attempted exactly once`() = runTest {
        api.reviewAnswer = { throw IOException("no route to host") }
        val repo = repository("own:extracurricular")

        val result = repo.reviewMember(CLUB_ID, "member-1", approve = true)

        assertEquals(1, api.countOf("review"))
        assertEquals(ExtracurricularErrors.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    // ---------- join ----------

    @Test
    fun `an approved join carries the status the server settled on`() = runTest {
        api.joinAnswer = { ok(memberBody(status = "APPROVED")) }
        val repo = repository("submit:extracurricular")

        val outcome = (repo.join(CLUB_ID) as Resource.Success).data

        assertEquals(JoinOutcome.Applied(MemberStatus.APPROVED), outcome)
    }

    @Test
    fun `a 201 is an application just as much as a 200`() = runTest {
        api.joinAnswer = { okWith(201, memberBody(status = "PENDING")) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            JoinOutcome.Applied(MemberStatus.PENDING),
            (repo.join(CLUB_ID) as Resource.Success).data,
        )
    }

    @Test
    fun `a status the app does not know reads as pending rather than failing`() = runTest {
        api.joinAnswer = { ok(memberBody(status = "WAITLISTED")) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            JoinOutcome.Applied(MemberStatus.PENDING),
            (repo.join(CLUB_ID) as Resource.Success).data,
        )
    }

    @Test
    fun `a 200 with no member row at all still reads as pending`() = runTest {
        api.joinAnswer = { ok(memberBody().copy(result = null)) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            JoinOutcome.Applied(MemberStatus.PENDING),
            (repo.join(CLUB_ID) as Resource.Success).data,
        )
    }

    /**
     * The one refusal that is not an error. A 409 means the row already exists — the student has
     * applied before — and telling them so is a successful outcome, not a failure to report.
     */
    @Test
    fun `a conflict is a success, not an error`() = runTest {
        api.joinAnswer = { httpError(409, """{"message":"Already a member"}""") }
        val repo = repository("submit:extracurricular")

        val result = repo.join(CLUB_ID)

        assertTrue(result is Resource.Success)
        assertEquals(JoinOutcome.AlreadyApplied, (result as Resource.Success).data)
    }

    @Test
    fun `a 401 and a 404 on join each say their own thing`() = runTest {
        val repo = repository("submit:extracurricular")

        api.joinAnswer = { httpError(401) }
        assertEquals(ExtracurricularErrors.SESSION_EXPIRED, (repo.join(CLUB_ID) as Resource.Error).message)

        api.joinAnswer = { httpError(404) }
        assertEquals(ExtracurricularErrors.NOT_FOUND, (repo.join(CLUB_ID) as Resource.Error).message)
    }

    @Test
    fun `any other join failure carries the server's own explanation`() = runTest {
        api.joinAnswer = { httpError(422, """{"errors":[{"message":"Kuota penuh"}]}""") }
        val repo = repository("submit:extracurricular")

        assertEquals("Kuota penuh", (repo.join(CLUB_ID) as Resource.Error).message)
    }

    /** Whatever the outcome, the membership list the app holds is now stale. */
    @Test
    fun `a join clears the membership cache whichever way it went`() = runTest {
        val repo = repository("submit:extracurricular")
        repo.getMyMemberships()
        assertEquals(1, api.countOf("me"))

        api.joinAnswer = { httpError(409) }
        repo.join(CLUB_ID)
        repo.getMyMemberships()

        assertEquals(2, api.countOf("me"))
    }

    // ---------- memberships ----------

    @Test
    fun `memberships are cached until they are forced`() = runTest {
        val repo = repository("submit:extracurricular")

        repo.getMyMemberships()
        repo.getMyMemberships()
        assertEquals(1, api.countOf("me"))

        repo.getMyMemberships(forceRefresh = true)
        assertEquals(2, api.countOf("me"))
    }

    /** The detail screen reads this right after a join, so a cached list would still say "belum". */
    @Test
    fun `the membership status of one club is always read fresh`() = runTest {
        val repo = repository("submit:extracurricular")
        repo.getMyMemberships()

        val result = repo.getMembershipStatus(CLUB_ID)

        assertEquals(2, api.countOf("me"))
        assertEquals(MemberStatus.PENDING, (result as Resource.Success).data?.status)
    }

    @Test
    fun `a club the student never applied to has no membership row`() = runTest {
        api.membershipsAnswer = { ok(membershipBody(membershipDto(clubId = "club-2"))) }
        val repo = repository("submit:extracurricular")

        assertNull((repo.getMembershipStatus(CLUB_ID) as Resource.Success).data)
    }

    @Test
    fun `a failed membership read is a failed status read`() = runTest {
        api.membershipsAnswer = { httpError(403, """{"message":"Bukan siswa"}""") }
        val repo = repository("own:extracurricular")

        assertEquals("Bukan siswa", (repo.getMembershipStatus(CLUB_ID) as Resource.Error).message)
    }

    @Test
    fun `a membership envelope that says success false is reported with its own message`() = runTest {
        api.membershipsAnswer = { ok(membershipBody().copy(success = false, message = "Sesi habis")) }
        val repo = repository("submit:extracurricular")

        assertEquals("Sesi habis", (repo.getMyMemberships() as Resource.Error).message)
    }

    @Test
    fun `a membership read with no body is an empty response`() = runTest {
        api.membershipsAnswer = { ok(null) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            ExtracurricularErrors.EMPTY_RESPONSE,
            (repo.getMyMemberships() as Resource.Error).message,
        )
    }

    // ---------- getManagedClub ----------

    @Test
    fun `the managed club is read straight from the record with no fallback`() = runTest {
        val repo = repository("own:extracurricular")

        val result = repo.getManagedClub(CLUB_ID)

        assertEquals(listOf("byId"), api.calls)
        assertEquals(CLUB_ID, (result as Resource.Success).data?.id)
    }

    @Test
    fun `a managed club that is gone is named, and one with no body is empty`() = runTest {
        val repo = repository("own:extracurricular")

        api.byIdAnswer = { httpError(404) }
        assertEquals(ExtracurricularErrors.NOT_FOUND, (repo.getManagedClub(CLUB_ID) as Resource.Error).message)

        api.byIdAnswer = { ok(detailBody(dto = null)) }
        assertEquals(
            ExtracurricularErrors.EMPTY_RESPONSE,
            (repo.getManagedClub(CLUB_ID) as Resource.Error).message,
        )
    }


    /**
     * A non-IOException from the transport — Retrofit's own wrapper around a failed response — is
     * not retried and reports the server rather than the connection. Every entry point has its own
     * copy of the ladder, so each one is asked separately.
     */
    @Test
    fun `an HttpException reports the server, once, on every entry point`() = runTest {
        val boom = { throw HttpException(Response.error<Any>(500, "".toResponseBody(null))) }
        val repo = repository("submit:extracurricular")

        api.browseAnswer = { boom() }
        assertEquals(
            ExtracurricularErrors.SERVER_ERROR,
            (repo.getExtracurriculars() as Resource.Error).message,
        )
        assertEquals(1, api.countOf("browse"))

        api.browseDetailAnswer = { boom() }
        assertEquals(
            ExtracurricularErrors.SERVER_ERROR,
            (repo.getExtracurricularDetail(CLUB_SLUG) as Resource.Error).message,
        )

        api.joinAnswer = { boom() }
        assertEquals(ExtracurricularErrors.SERVER_ERROR, (repo.join(CLUB_ID) as Resource.Error).message)

        api.membershipsAnswer = { boom() }
        assertEquals(
            ExtracurricularErrors.SERVER_ERROR,
            (repo.getMyMemberships() as Resource.Error).message,
        )

        api.reviewAnswer = { boom() }
        assertEquals(
            ExtracurricularErrors.SERVER_ERROR,
            (repo.reviewMember(CLUB_ID, "member-1", approve = true) as Resource.Error).message,
        )
    }

    @Test
    fun `a detail read retries three times before reporting a connection problem`() = runTest {
        api.browseDetailAnswer = { throw IOException("no route to host") }
        val repo = repository("submit:extracurricular")

        val result = repo.getExtracurricularDetail(CLUB_SLUG)

        assertEquals(3, api.countOf("browseDetail"))
        assertEquals(ExtracurricularErrors.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    @Test
    fun `a membership read retries three times before reporting a connection problem`() = runTest {
        api.membershipsAnswer = { throw IOException("no route to host") }
        val repo = repository("submit:extracurricular")

        val result = repo.getMyMemberships()

        assertEquals(3, api.countOf("me"))
        assertEquals(ExtracurricularErrors.CONNECTION_ERROR, (result as Resource.Error).message)
    }

    /** A 200 with no body at all is not a club, and it is not an empty club either. */
    @Test
    fun `a detail read with no body at all is an empty response`() = runTest {
        api.browseDetailAnswer = { ok(null) }
        val repo = repository("submit:extracurricular")

        assertEquals(
            ExtracurricularErrors.EMPTY_RESPONSE,
            (repo.getExtracurricularDetail(CLUB_SLUG) as Resource.Error).message,
        )
    }

    @Test
    fun `a managed club that fails for any other reason carries the server's message`() = runTest {
        api.byIdAnswer = { httpError(503, """{"errors":[{"message":"Sedang perbaikan"}]}""") }
        val repo = repository("own:extracurricular")

        assertEquals("Sedang perbaikan", (repo.getManagedClub(CLUB_ID) as Resource.Error).message)
    }

    // ---------- the write ladder ----------

    /**
     * A 404 is not always the member. The add-member and edit-club routes name no member at all,
     * and their 404 is the club failing to load before the permission check even runs.
     */
    @Test
    fun `a 404 names the member on the member routes and the club on the others`() = runTest {
        val repo = repository("own:extracurricular")

        api.reviewAnswer = { httpError(404) }
        assertEquals(
            ExtracurricularErrors.MEMBER_NOT_FOUND,
            (repo.reviewMember(CLUB_ID, "member-1", approve = true) as Resource.Error).message,
        )

        api.removeMemberAnswer = { httpError(404) }
        assertEquals(
            ExtracurricularErrors.MEMBER_NOT_FOUND,
            (repo.removeMember(CLUB_ID, "member-1") as Resource.Error).message,
        )

        api.addMemberAnswer = { httpError(404) }
        assertEquals(
            ExtracurricularErrors.NOT_FOUND,
            (repo.addExternalMember(CLUB_ID, "Pak Andi", ExtracurricularRole.COACH, null) as Resource.Error)
                .message,
        )

        api.updateClubAnswer = { httpError(404) }
        assertEquals(
            ExtracurricularErrors.NOT_FOUND,
            (repo.updateClub(CLUB_ID, club(), draftOf().copy(title = "Basket Putri")) as Resource.Error)
                .message,
        )
    }

    @Test
    fun `401 and 403 on a write are the session and the club, in that order`() = runTest {
        val repo = repository("own:extracurricular")

        api.reviewAnswer = { httpError(401) }
        assertEquals(
            ExtracurricularErrors.SESSION_EXPIRED,
            (repo.reviewMember(CLUB_ID, "member-1", approve = true) as Resource.Error).message,
        )

        api.reviewAnswer = { httpError(403) }
        assertEquals(
            ExtracurricularErrors.NOT_ADVISOR,
            (repo.reviewMember(CLUB_ID, "member-1", approve = true) as Resource.Error).message,
        )
    }

    @Test
    fun `any other write failure carries the server's own explanation`() = runTest {
        api.reviewAnswer = { httpError(400, """{"errors":[{"message":"Sudah diproses"}]}""") }
        val repo = repository("own:extracurricular")

        assertEquals(
            "Sudah diproses",
            (repo.reviewMember(CLUB_ID, "member-1", approve = true) as Resource.Error).message,
        )
    }

    // ---------- member writes ----------

    @Test
    fun `an approval carries no note and a rejection carries the one it was given`() = runTest {
        val repo = repository("own:extracurricular")

        repo.reviewMember(CLUB_ID, "member-1", approve = true, note = "   ")
        repo.reviewMember(CLUB_ID, "member-1", approve = false, note = "Kuota penuh")

        assertEquals("APPROVED", api.reviewPayloads[0].status)
        assertNull("a blank note is no note at all", api.reviewPayloads[0].note)
        assertEquals("REJECTED", api.reviewPayloads[1].status)
        assertEquals("Kuota penuh", api.reviewPayloads[1].note)
    }

    /**
     * The server revalidates an edit with the same schema as an add, so the identity has to ride
     * along untouched even though nothing about it is changing.
     */
    @Test
    fun `editing a member with an account resends the account id`() = runTest {
        val repo = repository("own:extracurricular")

        repo.updateMemberRole(CLUB_ID, member(userId = "user-9"), ExtracurricularRole.HEAD, "Kapten")

        val payload = api.memberPayloads.single()
        assertEquals("user-9", payload.userId)
        assertNull("the free-text name belongs to a member with no account", payload.name)
        assertEquals("HEAD", payload.role)
        assertEquals("Kapten", payload.roleLabel)
    }

    @Test
    fun `editing a member with no account resends the free-text name instead`() = runTest {
        val repo = repository("own:extracurricular")

        repo.updateMemberRole(
            CLUB_ID,
            member(userId = null, name = "Pak Andi"),
            ExtracurricularRole.COACH,
            "  ",
        )

        val payload = api.memberPayloads.single()
        assertNull(payload.userId)
        assertEquals("Pak Andi", payload.name)
        assertNull("a blank label is an absent key, never an empty string", payload.roleLabel)
    }

    /** A row the student projection handed over has no id, so there is nothing to address. */
    @Test
    fun `a member row with no id cannot be edited and never reaches the network`() = runTest {
        val repo = repository("own:extracurricular")

        val result = repo.updateMemberRole(CLUB_ID, member(id = null), ExtracurricularRole.HEAD, null)

        assertEquals(ExtracurricularErrors.MEMBER_NOT_EDITABLE, (result as Resource.Error).message)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `an external member is added by name with the role that was picked`() = runTest {
        val repo = repository("own:extracurricular")

        repo.addExternalMember(CLUB_ID, "Pak Andi", ExtracurricularRole.COACH, "Pelatih Kepala")

        val payload = api.memberPayloads.single()
        assertNull(payload.userId)
        assertEquals("Pak Andi", payload.name)
        assertEquals("COACH", payload.role)
        assertEquals("Pelatih Kepala", payload.roleLabel)
    }

    // ---------- updateClub: the diff ----------

    /** The draft still equals the record, so there is nothing to say and nothing is said. */
    @Test
    fun `a draft that still matches the record makes no request at all`() = runTest {
        val original = club()
        val repo = repository("own:extracurricular")

        val result = repo.updateClub(CLUB_ID, original, draftOf(original))

        assertTrue(result is Resource.Success)
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun `only the scalar that moved is sent`() = runTest {
        val original = club()
        val repo = repository("own:extracurricular")

        repo.updateClub(CLUB_ID, original, draftOf(original).copy(title = "Basket Putri"))

        val payload = api.clubPayloads.single()
        assertEquals("Basket Putri", payload.title)
        assertNull(payload.shortDescription)
        assertNull("the publish switch did not move", payload.status)
        assertEquals(Patchable.Unset, payload.contactPhone)
        assertEquals(Patchable.Unset, payload.contactEmail)
        assertNull(payload.schedules)
        assertNull(payload.programs)
        assertNull(payload.faqs)
    }

    /**
     * The three states a nullable scalar has to be able to express. A plain nullable string could
     * only ever say two of them, and the one it would lose is "erase this".
     */
    @Test
    fun `an untouched field is unset, a cleared one is an explicit null, a new one is a value`() = runTest {
        val original = club(contactPhone = "08120000000", contactEmail = "a@b.c", instagramUrl = null)
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(contactEmail = null, instagramUrl = "https://instagram.com/basket"),
        )

        val payload = api.clubPayloads.single()
        assertEquals(Patchable.Unset, payload.contactPhone)
        assertEquals(Patchable.Null, payload.contactEmail)
        assertEquals(Patchable.Value("https://instagram.com/basket"), payload.instagramUrl)
    }

    @Test
    fun `flipping the publish switch travels as the status the server names`() = runTest {
        val published = club(isPublished = true)
        val repo = repository("own:extracurricular")

        repo.updateClub(CLUB_ID, published, draftOf(published).copy(isPublished = false))
        assertEquals("DRAFT", api.clubPayloads.single().status)

        api.clubPayloads.clear()
        val draftClub = club(isPublished = false)
        repo.updateClub(CLUB_ID, draftClub, draftOf(draftClub).copy(isPublished = true))
        assertEquals("PUBLISHED", api.clubPayloads.single().status)
    }

    /**
     * The server replaces every array it receives wholesale, so an untouched one has to be left out
     * completely: `null` fails validation and `[]` would delete every row the club has.
     */
    @Test
    fun `an untouched array is omitted entirely`() = runTest {
        val original = club(
            schedules = listOf(schedule()),
            programs = listOf(program()),
            faqs = listOf(faq(), faq(question = "Ada biaya?", answer = "Tidak.")),
        )
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(
                faqs = listOf(faq(answer = "Kelas X dan XI."), faq(question = "Ada biaya?", answer = "Tidak.")),
            ),
        )

        val payload = api.clubPayloads.single()
        assertNull("nobody touched the schedule", payload.schedules)
        assertNull("nobody touched the programs", payload.programs)
        assertEquals("one edited row resends the whole array", 2, payload.faqs?.size)
        assertEquals("Kelas X dan XI.", payload.faqs?.first()?.answer)
        assertEquals("Ada biaya?", payload.faqs?.last()?.question)
    }

    @Test
    fun `an added schedule resends the array it belongs to and nothing else`() = runTest {
        val original = club(schedules = listOf(schedule()))
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(
                schedules = listOf(schedule(), schedule(dayOfWeek = 4, location = "   ")),
            ),
        )

        val payload = api.clubPayloads.single()
        assertEquals(2, payload.schedules?.size)
        assertEquals(4, payload.schedules?.last()?.dayOfWeek)
        assertNull("a blank location is an absent key", payload.schedules?.last()?.location)
        assertNull(payload.programs)
        assertNull(payload.faqs)
    }

    /**
     * The banner and the programs travel as storage keys. The server prefixes the CDN host itself,
     * so a resolved URL would come back doubled — and the local `content://` preview would be
     * meaningless to anyone but the device that picked it.
     */
    @Test
    fun `a picked picture travels as its storage key, never as the local preview`() = runTest {
        val original = club(imageKey = "core/extracurricular/basket.webp", programs = listOf(program()))
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(
                imageKey = "temp/EXTRACURRICULAR/new-banner.webp",
                imageUrl = "content://media/external/images/media/42",
                programs = listOf(
                    program(
                        imageKey = "temp/EXTRACURRICULAR/new-program.webp",
                        imageUrl = "content://media/external/images/media/43",
                    )
                ),
            ),
        )

        val payload = api.clubPayloads.single()
        assertEquals(Patchable.Value("temp/EXTRACURRICULAR/new-banner.webp"), payload.image)
        assertEquals("temp/EXTRACURRICULAR/new-program.webp", payload.programs?.single()?.image)
        assertFalse(
            "no content:// uri may reach the wire",
            api.clubPayloads.toString().contains("content://"),
        )
    }

    /**
     * `ExtracurricularProgram.imageUrl` counts towards the data class's equality but is never sent,
     * so picking a picture is enough on its own to make the array differ.
     */
    @Test
    fun `a program whose only change is its picture still resends the array`() = runTest {
        val original = club(programs = listOf(program(imageKey = "core/a.webp", imageUrl = "https://cdn/a.webp")))
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(
                programs = listOf(
                    program(imageKey = "temp/b.webp", imageUrl = "content://media/42")
                ),
            ),
        )

        assertEquals("temp/b.webp", api.clubPayloads.single().programs?.single()?.image)
    }

    @Test
    fun `a program with no description sends none rather than an empty string`() = runTest {
        val original = club(programs = emptyList())
        val repo = repository("own:extracurricular")

        repo.updateClub(
            CLUB_ID,
            original,
            draftOf(original).copy(programs = listOf(program(description = "   ", imageKey = null))),
        )

        val sent = api.clubPayloads.single().programs?.single()
        assertEquals("Latihan rutin", sent?.title)
        assertNull(sent?.description)
        assertNull(sent?.image)
    }

    @Test
    fun `clearing the banner is an explicit null`() = runTest {
        val original = club(imageKey = "core/extracurricular/basket.webp")
        val repo = repository("own:extracurricular")

        repo.updateClub(CLUB_ID, original, draftOf(original).copy(imageKey = null))

        assertEquals(Patchable.Null, api.clubPayloads.single().image)
    }
}
