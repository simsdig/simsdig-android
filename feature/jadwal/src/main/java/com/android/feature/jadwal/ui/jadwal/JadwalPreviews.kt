package com.android.feature.jadwal.ui.jadwal

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.jadwal.domain.model.ScheduleEntry

// ============================================================================
// One timetable at all three window widths (SG-39). Compact must look exactly as
// it does today; MEDIUM puts the day tabs and the class filter on one line; from
// EXPANDED the day is split into two chronological columns so a full day fits
// without scrolling.
//
// The screen deliberately has no notion of "today" — it opens on the first day
// that has entries — so the previews open there too.
// ============================================================================

private fun previewEntry(
    id: String,
    order: Int,
    subjectName: String,
    subjectCode: String?,
    teacherName: String?,
    startTime: String,
    endTime: String,
    className: String = "XII IPA 1",
    classId: String = "class-1",
    dayOfWeek: Int = 1,
) = ScheduleEntry(
    id = id,
    dayOfWeek = dayOfWeek,
    classId = classId,
    className = className,
    grade = 12,
    subjectName = subjectName,
    subjectCode = subjectCode,
    teacherName = teacherName,
    timeSlotName = "Jam ke-$order",
    startTime = startTime,
    endTime = endTime,
    order = order,
    academicPeriodName = "Semester Ganjil 2026/2027",
)

private val previewEntries = listOf(
    previewEntry("1", 1, "Pendidikan Agama dan Budi Pekerti", "PAI", "H. Abdul Muis, S.Ag.", "07:00", "07:45"),
    previewEntry("2", 2, "Matematika Tingkat Lanjut", "MAT-L", "Dra. Siti Nurhaliza", "07:45", "08:30"),
    previewEntry("3", 3, "Bahasa Indonesia", "BIN", "Yuliana Sari, M.Pd.", "08:30", "09:15"),
    previewEntry("4", 4, "Fisika", "FIS", "Bambang Setiawan, S.Si.", "09:30", "10:15"),
    previewEntry("5", 5, "Kimia", "KIM", null, "10:15", "11:00"),
    previewEntry("6", 6, "Biologi", "BIO", "Ratna Dewi, S.Pd.", "11:00", "11:45"),
    previewEntry("7", 7, "Sejarah", "SEJ", "Agus Purnomo, S.Pd.", "12:30", "13:15"),
    previewEntry("8", 8, "Bahasa Inggris", "BIG", "Maria Christina, S.S.", "13:15", "14:00"),
    previewEntry("9", 9, "Bimbingan Konseling", null, "Nurul Hidayah, S.Psi.", "14:00", "14:45"),
)

/** A teacher's timetable: more than one class, so the filter earns its place. */
private val previewTeacherEntries = previewEntries + listOf(
    previewEntry("10", 1, "Matematika", "MAT", "Dra. Siti Nurhaliza", "07:00", "07:45", "XI IPA 2", "class-2"),
    previewEntry("11", 2, "Matematika", "MAT", "Dra. Siti Nurhaliza", "07:45", "08:30", "XI IPA 2", "class-2"),
    previewEntry("12", 3, "Matematika", "MAT", "Dra. Siti Nurhaliza", "08:30", "09:15", "X IPS 1", "class-3"),
)

@AdaptivePreviews
@Composable
private fun JadwalContentStudentPreview() {
    CoreAppTheme(darkTheme = false) {
        JadwalContent(
            uiState = JadwalUiState(allEntries = previewEntries, selectedDay = 1),
            onDaySelected = {},
            onClassSelected = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun JadwalContentTeacherPreview() {
    CoreAppTheme(darkTheme = false) {
        JadwalContent(
            uiState = JadwalUiState(allEntries = previewTeacherEntries, selectedDay = 1),
            onDaySelected = {},
            onClassSelected = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
        )
    }
}
