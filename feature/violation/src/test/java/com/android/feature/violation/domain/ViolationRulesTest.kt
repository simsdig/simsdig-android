package com.android.feature.violation.domain

import com.android.feature.violation.USER_ID
import com.android.feature.violation.data.mapper.ViolationMapper
import com.android.feature.violation.detailResponse
import com.android.feature.violation.domain.model.SchoolCalendar
import com.android.feature.violation.domain.model.ViolationReportFilter
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.ViolationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ViolationRulesTest {

    private val approved = ViolationMapper.toReport(detailResponse().result)!!
    private val pending = approved.copy(status = ViolationStatus.PENDING)

    @Test
    fun `a reporter can delete only their own report, and only while pending`() {
        assertTrue(pending.canBeDeletedBy(USER_ID))
        assertFalse(pending.canBeDeletedBy("someone_else"))
        assertFalse(pending.canBeDeletedBy(null))
        assertFalse(approved.canBeDeletedBy(USER_ID))
        assertFalse(approved.copy(status = ViolationStatus.REJECTED).canBeDeletedBy(USER_ID))
    }

    @Test
    fun `a report whose reporter account is gone is owned by nobody`() {
        val orphan = pending.copy(reportedById = null)

        assertFalse(orphan.isOwnedBy(USER_ID))
        assertFalse(orphan.canBeDeletedBy(null))
    }

    @Test
    fun `a manager can delete any reporter's report, but only while pending`() {
        assertTrue(pending.canBeDeletedBy("someone_else", isManager = true))
        assertTrue(pending.copy(reportedById = null).canBeDeletedBy(null, isManager = true))
        assertFalse(approved.canBeDeletedBy("someone_else", isManager = true))
    }

    @Test
    fun `only a manager reviews, and only a pending report`() {
        assertTrue(pending.canBeReviewedBy(isManager = true))
        assertFalse(pending.canBeReviewedBy(isManager = false))
        assertFalse(approved.canBeReviewedBy(isManager = true))
        assertFalse(approved.copy(status = ViolationStatus.REJECTED).canBeReviewedBy(isManager = true))
    }

    @Test
    fun `school today follows the school's zone, not the phone, near midnight UTC`() {
        val lateEveningUtc = Instant.parse("2026-11-03T17:00:00Z")

        assertEquals(LocalDate.of(2026, 11, 4), SchoolCalendar.today(lateEveningUtc, ZoneId.of("Asia/Makassar")))
        assertEquals(LocalDate.of(2026, 11, 3), SchoolCalendar.today(lateEveningUtc, ZoneId.of("UTC")))
    }

    @Test
    fun `today passes and tomorrow does not`() {
        val today = LocalDate.of(2026, 11, 4)

        assertFalse(SchoolCalendar.isInFuture(today, today))
        assertFalse(SchoolCalendar.isInFuture(today.minusDays(400), today))
        assertTrue(SchoolCalendar.isInFuture(today.plusDays(1), today))
    }

    @Test
    fun `photo limits match what Core enforces`() {
        assertEquals(5, ViolationRules.MAX_PHOTOS)
        assertEquals(10_485_760L, ViolationRules.MAX_PHOTO_BYTES)
        assertEquals(listOf("image/jpeg", "image/png", "image/webp"), ViolationRules.ALLOWED_PHOTO_TYPES)
        assertEquals("VIOLATION", ViolationRules.UPLOAD_TYPE)
    }

    @Test
    fun `the filter drops a search Core would refuse`() {
        assertNull(ViolationReportFilter(search = null).effectiveSearch)
        assertNull(ViolationReportFilter(search = " ab ").effectiveSearch)
        assertEquals("abc", ViolationReportFilter(search = " abc ").effectiveSearch)
    }
}
