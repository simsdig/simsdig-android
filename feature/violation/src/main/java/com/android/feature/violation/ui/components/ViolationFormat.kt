package com.android.feature.violation.ui.components

import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.ViolationStatus
import java.time.LocalDate

object ViolationFormat {

    // A fixed table instead of a Locale: the phone's locale decides "Des" or "Dec", and the screen must read Indonesian either way.
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    fun date(date: LocalDate): String = "${date.dayOfMonth} ${MONTHS[date.monthValue - 1]} ${date.year}"

    fun statusLabel(status: ViolationStatus): String = when (status) {
        ViolationStatus.PENDING -> "Menunggu"
        ViolationStatus.APPROVED -> "Disetujui"
        ViolationStatus.REJECTED -> "Ditolak"
    }

    fun points(points: Int): String = "$points poin"

    fun studentsSummary(students: List<ReportedStudent>, shown: Int = 2): String {
        if (students.isEmpty()) return "Tidak ada siswa"
        val names = students.take(shown).joinToString(", ") { it.name }
        val rest = students.size - shown
        return if (rest > 0) "$names +$rest lainnya" else names
    }
}
