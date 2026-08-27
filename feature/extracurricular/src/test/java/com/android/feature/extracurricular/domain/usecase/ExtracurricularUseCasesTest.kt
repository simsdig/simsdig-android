package com.android.feature.extracurricular.domain.usecase

import com.android.core.common.Resource
import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.CLUB_SLUG
import com.android.feature.extracurricular.FakeExtracurricularRepository
import com.android.feature.extracurricular.club
import com.android.feature.extracurricular.draftOf
import com.android.feature.extracurricular.listItem
import com.android.feature.extracurricular.member
import com.android.feature.extracurricular.membership
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.JoinOutcome
import com.android.feature.extracurricular.domain.model.MemberStatus
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The read use cases are one line each, and that line is the contract every screen collects against:
 * a `Resource.Loading` first so the spinner can go up, then whatever the repository answered — error
 * included, unwrapped rather than thrown.
 *
 * The writes have no Loading of their own: the screen that calls them is already showing a busy row,
 * and it refetches the club afterwards rather than reading a result.
 */
class ExtracurricularUseCasesTest {

    private val repository = FakeExtracurricularRepository()

    @Test
    fun `the club list emits loading and then the repository's answer`() = runTest {
        repository.listAnswer = { Resource.Success(listOf(listItem())) }

        val emissions = GetExtracurricularsUseCase(repository)(forceRefresh = true).toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(CLUB_ID, (emissions.last() as Resource.Success).data?.single()?.id)
        assertEquals(listOf(true), repository.listCalls)
    }

    @Test
    fun `the club list defaults to the cached read`() = runTest {
        GetExtracurricularsUseCase(repository)().toList()

        assertEquals(listOf(false), repository.listCalls)
    }

    @Test
    fun `a failed club list is emitted rather than thrown`() = runTest {
        repository.listAnswer = { Resource.Error("Masalah koneksi internet") }

        val emissions = GetExtracurricularsUseCase(repository)().toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals("Masalah koneksi internet", (emissions.last() as Resource.Error).message)
    }

    /** The id rides along so a pembina, whom the slug route refuses, can still be answered. */
    @Test
    fun `the detail use case passes both the slug and the id through`() = runTest {
        val emissions = GetExtracurricularDetailUseCase(repository)(CLUB_SLUG, CLUB_ID).toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(CLUB_ID, (emissions.last() as Resource.Success).data?.id)
        assertEquals(CLUB_SLUG to CLUB_ID, repository.detailCalls.single())
    }

    @Test
    fun `the detail use case leaves the id out when it was not given one`() = runTest {
        GetExtracurricularDetailUseCase(repository)(CLUB_SLUG).toList()

        assertEquals(CLUB_SLUG to null, repository.detailCalls.single())
    }

    @Test
    fun `the managed club emits loading and then the record`() = runTest {
        val emissions = GetManagedClubUseCase(repository)(CLUB_ID).toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(CLUB_ID, (emissions.last() as Resource.Success).data?.id)
        assertEquals(listOf(CLUB_ID), repository.managedCalls)
    }

    @Test
    fun `the membership status emits loading and then the row, or none`() = runTest {
        repository.membershipStatusAnswer = { Resource.Success(membership(status = MemberStatus.APPROVED)) }

        val found = GetMembershipStatusUseCase(repository)(CLUB_ID).toList()
        assertTrue(found.first() is Resource.Loading)
        assertEquals(MemberStatus.APPROVED, (found.last() as Resource.Success).data?.status)

        repository.membershipStatusAnswer = { Resource.Success(null) }
        val absent = GetMembershipStatusUseCase(repository)(CLUB_ID).toList()
        assertNull((absent.last() as Resource.Success).data)

        assertEquals(listOf(CLUB_ID, CLUB_ID), repository.membershipStatusCalls)
    }

    @Test
    fun `my memberships emit loading and then the list, forced or not`() = runTest {
        repository.membershipsAnswer = { Resource.Success(listOf(membership())) }

        val emissions = GetMyMembershipsUseCase(repository)(forceRefresh = true).toList()
        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(1, (emissions.last() as Resource.Success).data?.size)

        GetMyMembershipsUseCase(repository)().toList()
        assertEquals(listOf(true, false), repository.membershipsCalls)
    }

    @Test
    fun `joining emits loading and then the outcome`() = runTest {
        repository.joinAnswer = { Resource.Success(JoinOutcome.AlreadyApplied) }

        val emissions = JoinExtracurricularUseCase(repository)(CLUB_ID).toList()

        assertTrue(emissions.first() is Resource.Loading)
        assertEquals(JoinOutcome.AlreadyApplied, (emissions.last() as Resource.Success).data)
        assertEquals(listOf(CLUB_ID), repository.joinCalls)
    }

    // ---------- the advisor's writes ----------

    @Test
    fun `a review carries its verdict and its note straight through`() = runTest {
        ReviewMemberUseCase(repository)(CLUB_ID, "member-1", approve = false, note = "Kuota penuh")

        val call = repository.reviewCalls.single()
        assertEquals(CLUB_ID, call.clubId)
        assertEquals("member-1", call.memberId)
        assertEquals(false, call.approve)
        assertEquals("Kuota penuh", call.note)
    }

    @Test
    fun `an approval defaults to no note at all`() = runTest {
        ReviewMemberUseCase(repository)(CLUB_ID, "member-1", approve = true)

        assertNull(repository.reviewCalls.single().note)
    }

    @Test
    fun `the member writes hand the repository exactly what they were given`() = runTest {
        val row = member(id = "member-1")

        UpdateMemberRoleUseCase(repository)(CLUB_ID, row, ExtracurricularRole.HEAD, "Kapten")
        RemoveMemberUseCase(repository)(CLUB_ID, "member-1")
        AddExternalMemberUseCase(repository)(CLUB_ID, "Pak Andi", ExtracurricularRole.COACH, null)

        val role = repository.roleCalls.single()
        assertEquals(row, role.member)
        assertEquals(ExtracurricularRole.HEAD, role.role)
        assertEquals("Kapten", role.roleLabel)
        assertEquals(CLUB_ID to "member-1", repository.removeCalls.single())
        assertEquals("Pak Andi", repository.addCalls.single().name)
        assertEquals(ExtracurricularRole.COACH, repository.addCalls.single().role)
    }

    /** The record the draft started from travels too — the difference is what gets sent. */
    @Test
    fun `saving the club hands over both the record and the draft`() = runTest {
        val record = club()
        val edited = draftOf(record).copy(title = "Basket Putri")

        UpdateClubUseCase(repository)(CLUB_ID, record, edited)

        val call = repository.updateClubCalls.single()
        assertEquals(record, call.original)
        assertEquals(edited, call.draft)
    }

    @Test
    fun `a failed write comes back as the repository reported it`() = runTest {
        repository.reviewAnswer = { Resource.Error("Anggota tidak ditemukan") }

        val result = ReviewMemberUseCase(repository)(CLUB_ID, "member-1", approve = true)

        assertEquals("Anggota tidak ditemukan", (result as Resource.Error).message)
    }
}
