package com.android.feature.classroster.ui

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.EnrollmentStatus
import com.android.feature.classroster.domain.model.EnrollmentType
import com.android.feature.classroster.domain.model.RosterStudent
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.ui.detail.ClassRosterDetailContent
import com.android.feature.classroster.ui.detail.ClassRosterDetailUiState
import com.android.feature.classroster.ui.list.ClassRosterListContent
import com.android.feature.classroster.ui.list.ClassRosterListUiState

// ============================================================================
// Kelola Kelas at all three window widths (SG-39).
//
// COMPACT must look exactly as it does today. From MEDIUM the search pill and the
// academic-year chips share one line, the class cards go two across, and the
// roster's student rows go two then three across — a rombel of 36 is the case the
// screen is opened for, and it fits without scrolling on a tablet in landscape.
// ============================================================================

private fun previewClass(
    id: String,
    name: String,
    grade: Int,
    homeRoomTeacherName: String?,
    studentsCount: Int,
) = SchoolClass(
    id = id,
    name = name,
    grade = grade,
    academicYear = "2026/2027",
    homeRoomTeacherName = homeRoomTeacherName,
    studentsCount = studentsCount,
    subjectsCount = 14,
)

private val previewClasses = listOf(
    previewClass("1", "X-1", 10, "Dra. Siti Nurhaliza, M.Pd.", 36),
    previewClass("2", "X-2", 10, "Bambang Setiawan, S.Si.", 35),
    previewClass("3", "X-3", 10, null, 36),
    previewClass("4", "XI IPA 1", 11, "Yuliana Sari, M.Pd.", 34),
    previewClass("5", "XI IPA 2", 11, "H. Abdul Muis, S.Ag.", 36),
    previewClass("6", "XI IPS 1", 11, "Agus Purnomo, S.Pd.", 32),
    previewClass("7", "XII IPA 1", 12, "Maria Christina Wulandari, S.S.", 33),
    previewClass("8", "XII IPS 2", 12, "Nurul Hidayah, S.Psi.", 31),
)

private fun previewStudent(index: Int, name: String) = RosterStudent(
    id = "student-$index",
    name = name,
    nisn = "005123456$index",
    nipd = "1234$index",
    enrollmentType = EnrollmentType.PROMOTED,
    enrollmentStatus = EnrollmentStatus.ACTIVE,
)

private val previewStudents = listOf(
    "Ahmad Fauzan Gifari", "Aisyah Putri Ramadhani", "Bagas Dwi Prasetyo",
    "Citra Ayu Lestari", "Dimas Anggara Saputra", "Eka Nur Fadilah",
    "Fajar Rizki Nugroho", "Gita Amelia Wijaya", "Hendra Kurniawan",
    "Indah Permata Sari", "Joko Susilo Wibowo", "Kartika Dewi Anggraini",
    "Lukman Hakim Nasution", "Maya Sofia Rahmawati", "Nanda Pratama Yudha",
    "Oktaviani Puspita Sari",
).mapIndexed { index, name -> previewStudent(index, name) }

@AdaptivePreviews
@Composable
private fun ClassRosterListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ClassRosterListContent(
            uiState = ClassRosterListUiState(
                classes = previewClasses,
                academicYears = listOf("2026/2027", "2025/2026", "2024/2025"),
            ),
            onQueryChange = {},
            onAcademicYearChange = {},
            onClassClick = {},
            onRefresh = {},
            onRetry = {},
            onBack = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun ClassRosterDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ClassRosterDetailContent(
            uiState = ClassRosterDetailUiState(
                classDetail = ClassDetail(
                    id = "1",
                    name = "XII IPA 1",
                    grade = 12,
                    academicYear = "2026/2027",
                    homeRoomTeacherName = "Maria Christina Wulandari, S.S.",
                    students = previewStudents,
                ),
                // A selection so the bottom action strip is in the picture too: on a tablet it stays
                // a bounded, centred strip instead of splitting across the whole window.
                selectedStudentIds = setOf("student-0", "student-3"),
            ),
            onBack = {},
            onRefresh = {},
            onRetry = {},
            onToggleStudent = {},
            onOpenAssignSheet = {},
            onDismissAssignSheet = {},
            onAvailableStudentsQueryChange = {},
            onToggleAvailableStudent = {},
            onConfirmAssign = {},
            onOpenMoveSheet = {},
            onDismissMoveSheet = {},
            onMoveTargetQueryChange = {},
            onSelectMoveTarget = {},
            onConfirmMove = {},
            onOpenUnassignDialog = {},
            onDismissUnassignDialog = {},
            onUnassignStatusChange = {},
            onConfirmUnassign = {},
        )
    }
}
