package com.android.feature.violation.domain

import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.PointBand
import com.android.feature.violation.domain.model.PointReductionForm
import com.android.feature.violation.domain.model.PointTone
import com.android.feature.violation.domain.model.StudentHistoryEntry
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.model.StudentPointsFilter
import com.android.feature.violation.domain.model.forFilter
import com.android.feature.violation.reduction
import com.android.feature.violation.report
import com.android.feature.violation.studentPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class StudentPointsRulesTest {

    @Test
    fun `the band follows the web's violationStudentStatus at its edges`() {
        assertEquals(PointBand.SAFE, PointBand.of(0, 100))
        assertEquals(PointBand.SAFE, PointBand.of(79, 100))
        assertEquals(PointBand.NEAR_LIMIT, PointBand.of(80, 100))
        assertEquals(PointBand.NEAR_LIMIT, PointBand.of(99, 100))
        assertEquals(PointBand.AT_LIMIT, PointBand.of(100, 100))
        assertEquals(PointBand.AT_LIMIT, PointBand.of(130, 100))
    }

    @Test
    fun `the band labels are the web's words`() {
        assertEquals(
            listOf("Aman", "Mendekati Batas Maksimal", "Mencapai Batas Maksimal"),
            PointBand.entries.map { it.label }
        )
    }

    @Test
    fun `the total's tone follows the web's violationPointColor`() {
        assertEquals(PointTone.CLEAN, PointTone.of(0, 100))
        assertEquals(PointTone.SOME, PointTone.of(1, 100))
        assertEquals(PointTone.SOME, PointTone.of(49, 100))
        assertEquals(PointTone.HALF, PointTone.of(50, 100))
        assertEquals(PointTone.AT_LIMIT, PointTone.of(100, 100))
        assertEquals(PointTone.HALF, PointTone.of(5, 9))
    }

    @Test
    fun `rombels of several years are listed newest year first and named with their year`() {
        val labels = listOf(
            ClassOption("a", "X IPA 1", 2025),
            ClassOption("b", "XI IPA 1", 2026),
            ClassOption("c", "X IPA 1", 2026)
        ).forFilter().map { it.label }

        assertEquals(listOf("X IPA 1 · 2026/2027", "XI IPA 1 · 2026/2027", "X IPA 1 · 2025/2026"), labels)
    }

    @Test
    fun `rombels of one year keep their bare names, in running-number order`() {
        val labels = listOf("XI-1", "X-10", "X-2", "X-1", "XII-2").map { ClassOption(it, it, 2026) }.forFilter().map { it.label }

        assertEquals(listOf("X-1", "X-2", "X-10", "XI-1", "XII-2"), labels)
    }

    @Test
    fun `a short search is not sent, as for the report list`() {
        assertNull(StudentPointsFilter(search = " ab ").effectiveSearch)
        assertEquals("andi", StudentPointsFilter(search = " andi ").effectiveSearch)
    }

    @Test
    fun `nothing can be taken off a total of zero`() {
        assertFalse(StudentPointsDetail(studentPoints(points = 0), emptyList(), emptyList()).canReduce)
        assertTrue(StudentPointsDetail(studentPoints(points = 1), emptyList(), emptyList()).canReduce)
    }

    @Test
    fun `the timeline puts reports and reductions on one school day order, newest first`() {
        val older = report("vr_old").copy(date = LocalDate.of(2026, 12, 10), createdAt = Instant.parse("2026-12-10T01:00:00Z"))
        val sameDay = report("vr_same").copy(date = LocalDate.of(2026, 12, 16), createdAt = Instant.parse("2026-12-16T01:00:00Z"))
        // 23:30 UTC on the 15th is the morning of the 16th in Makassar, so it sorts within the 16th by its time.
        val lateCut = reduction("red_late", createdAt = "2026-12-16T05:00:00Z")
        val earlyCut = reduction("red_early", createdAt = "2026-12-15T23:30:00Z")
        val detail = StudentPointsDetail(studentPoints(), listOf(older, sameDay), listOf(earlyCut, lateCut))

        val keys = detail.timeline(ZoneId.of("Asia/Makassar")).map { it.key }

        assertEquals(listOf("reduction-red_late", "report-vr_same", "reduction-red_early", "report-vr_old"), keys)
    }

    @Test
    fun `a reduction falls on the school day it was recorded, not the UTC day`() {
        val detail = StudentPointsDetail(studentPoints(), emptyList(), listOf(reduction("r", createdAt = "2026-12-15T17:00:00Z")))

        val entry = detail.timeline(ZoneId.of("Asia/Makassar")).single()

        assertEquals(LocalDate.of(2026, 12, 16), entry.day)
    }

    @Test
    fun `a report row counts only this student's snapshot`() {
        val shared = report("vr_1", students = 2).let { r ->
            r.copy(students = listOf(r.students[0].copy(id = "stu_1", points = 50), r.students[1].copy(points = 50)))
        }
        val pending = report("vr_2").let { r -> r.copy(students = listOf(r.students[0].copy(id = "stu_1", points = null))) }
        val detail = StudentPointsDetail(studentPoints(id = "stu_1"), listOf(shared, pending), emptyList())

        val contributions = detail.timeline(ZoneId.of("Asia/Makassar")).filterIsInstance<StudentHistoryEntry.Report>().associate { it.report.id to it.contribution }

        assertEquals(50, contributions["vr_1"])
        assertNull(contributions["vr_2"])
    }

    @Test
    fun `the points field is refused with the web's wording`() {
        assertEquals("Poin pengurangan wajib diisi", PointReductionForm(pointsText = " ").pointsError(10))
        assertEquals("Poin pengurangan harus berupa angka bulat", PointReductionForm(pointsText = "1.5").pointsError(10))
        assertEquals("Poin pengurangan minimal 1", PointReductionForm(pointsText = "0").pointsError(10))
        assertEquals("Poin pengurangan maksimal 10", PointReductionForm(pointsText = "11").pointsError(10))
        assertEquals("Poin pengurangan maksimal 10", PointReductionForm(pointsText = "99999999999").pointsError(10))
        assertNull(PointReductionForm(pointsText = "10").pointsError(10))
    }

    @Test
    fun `the reason is required and capped at a thousand characters after trimming`() {
        assertEquals("Alasan wajib diisi", PointReductionForm(reason = "   ").reasonError())
        assertEquals("Alasan maksimal 1000 karakter", PointReductionForm(reason = "a".repeat(1001)).reasonError())
        assertNull(PointReductionForm(reason = " " + "a".repeat(1000) + " ").reasonError())
    }

    @Test
    fun `the reduction sent is trimmed and carries the form's key`() {
        val form = PointReductionForm(pointsText = " 5 ", reason = "  Juara  ", achievementId = "ach_1")

        val sent = form.toReduction(currentTotal = 10, idempotencyKey = "key-1", linkable = true)!!

        assertEquals(5, sent.points)
        assertEquals("Juara", sent.reason)
        assertEquals("ach_1", sent.achievementId)
        assertEquals("key-1", sent.idempotencyKey)
    }

    @Test
    fun `a pick is dropped once nothing is linkable, and an invalid form sends nothing`() {
        val form = PointReductionForm(pointsText = "5", reason = "Juara", achievementId = "ach_1")

        assertNull(form.toReduction(10, "k", linkable = false)!!.achievementId)
        assertNull(form.copy(pointsText = "50").toReduction(10, "k", linkable = true))
    }
}
