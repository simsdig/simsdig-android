package com.android.feature.violation.data.mapper

import com.android.feature.violation.achievementOptionsResponse
import com.android.feature.violation.classesResponse
import com.android.feature.violation.domain.model.NewPointReduction
import com.android.feature.violation.domain.model.PointBand
import com.android.feature.violation.studentDetailResponse
import com.android.feature.violation.studentPointsResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class StudentPointsMapperTest {

    @Test
    fun `the ranking keeps Core's order and drops a row with no student id`() {
        val rows = studentPointsResponse().result.orEmpty().mapNotNull(ViolationMapper::toStudentPoints)

        assertEquals(listOf("stu_1", "stu_2", "stu_3"), rows.map { it.studentId })
        assertEquals(PointBand.AT_LIMIT, rows[0].band)
        assertEquals(PointBand.NEAR_LIMIT, rows[1].band)
        assertNull(rows[1].className)
        assertEquals(100, rows[2].limit)
    }

    @Test
    fun `the ranking page reads Core's meta`() {
        val body = studentPointsResponse()
        val page = ViolationMapper.toPage(body.result.orEmpty().mapNotNull(ViolationMapper::toStudentPoints), body.meta, 1)

        assertEquals(41, page.total)
        assertEquals(true, page.hasMore)
    }

    @Test
    fun `the student detail carries the total, every report and every valid reduction`() {
        val detail = ViolationMapper.toStudentPointsDetail(studentDetailResponse().result)!!

        assertEquals("stu_9", detail.student.studentId)
        assertEquals(45, detail.student.points)
        assertEquals(listOf("vr_3", "vr_4"), detail.history.map { it.id })
        assertEquals(Instant.parse("2026-11-02T04:00:00Z"), detail.history[0].createdAt)
        // A reduction of 0 points cannot exist on Core (CHECK points > 0), so a row claiming one is not shown.
        val only = detail.reductions.single()
        assertEquals("red_1", only.id)
        assertEquals("Juara lomba debat", only.reason)
        assertEquals("Pak Waka", only.recorderName)
        assertEquals("Lomba Debat Provinsi", only.achievementName)
    }

    @Test
    fun `missing points and limit fall back to a clean record under the default cap`() {
        val detail = ViolationMapper.toStudentPointsDetail(
            studentDetailResponse().result!!.copy(points = null, limit = null, history = null, reductions = null)
        )!!

        assertEquals(0, detail.student.points)
        assertEquals(100, detail.student.limit)
        assertFalse(detail.canReduce)
        assertEquals(emptyList<Any>(), detail.history)
    }

    @Test
    fun `a detail with no student id is unreadable`() {
        assertNull(ViolationMapper.toStudentPointsDetail(studentDetailResponse().result!!.copy(studentId = " ")))
        assertNull(ViolationMapper.toStudentPointsDetail(null))
    }

    @Test
    fun `achievement options drop a nameless one and read the day`() {
        val options = ViolationMapper.toAchievementOptions(achievementOptionsResponse().result)

        assertEquals(listOf("ach_1"), options.map { it.id })
        assertEquals(LocalDate.of(2026, 10, 20), options.single().date)
    }

    @Test
    fun `class options keep id and name`() {
        val classes = ViolationMapper.toClassOptions(classesResponse().result)

        assertEquals(listOf("XI IPS 2", "X IPA 1"), classes.map { it.name })
    }

    @Test
    fun `the request leaves out an unlinked achievement and carries the key`() {
        val json = Gson().toJson(
            ViolationMapper.toReductionRequest(NewPointReduction(5, " Juara ", null, "6f1c2a3e-0b7d-4c5e-9a8f-1d2e3f4a5b6c"))
        )

        assertEquals("""{"points":5,"reason":"Juara","idempotencyKey":"6f1c2a3e-0b7d-4c5e-9a8f-1d2e3f4a5b6c"}""", json)
    }
}
