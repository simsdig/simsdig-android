package com.android.feature.violation.ui.components

import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.student
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ViolationFormatTest {

    @Test
    fun `dates read day, Indonesian month abbreviation, year`() {
        assertEquals("16 Des 2026", ViolationFormat.date(LocalDate.of(2026, 12, 16)))
        assertEquals("1 Mei 2026", ViolationFormat.date(LocalDate.of(2026, 5, 1)))
        assertEquals("17 Agu 2026", ViolationFormat.date(LocalDate.of(2026, 8, 17)))
    }

    @Test
    fun `status labels are Indonesian`() {
        assertEquals("Menunggu", ViolationFormat.statusLabel(ViolationStatus.PENDING))
        assertEquals("Disetujui", ViolationFormat.statusLabel(ViolationStatus.APPROVED))
        assertEquals("Ditolak", ViolationFormat.statusLabel(ViolationStatus.REJECTED))
    }

    @Test
    fun `students summary names the first two and counts the rest`() {
        assertEquals("Tidak ada siswa", ViolationFormat.studentsSummary(emptyList()))
        assertEquals("Siswa 0", ViolationFormat.studentsSummary(listOf(student(0))))
        assertEquals("Siswa 0, Siswa 1", ViolationFormat.studentsSummary(List(2) { student(it) }))
        assertEquals("Siswa 0, Siswa 1 +3 lainnya", ViolationFormat.studentsSummary(List(5) { student(it) }))
    }
}
