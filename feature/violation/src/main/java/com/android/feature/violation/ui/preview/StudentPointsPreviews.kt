package com.android.feature.violation.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.common.time.SchoolTimeZone
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.ClassOption
import com.android.feature.violation.domain.model.PointReduction
import com.android.feature.violation.domain.model.PointReductionForm
import com.android.feature.violation.domain.model.StudentPoints
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.ui.points.ViolationPointsActions
import com.android.feature.violation.ui.points.ViolationPointsContent
import com.android.feature.violation.ui.points.ViolationPointsUiState
import com.android.feature.violation.ui.student.ReductionDialogState
import com.android.feature.violation.ui.student.ViolationStudentActions
import com.android.feature.violation.ui.student.ViolationStudentContent
import com.android.feature.violation.ui.student.ViolationStudentUiState
import java.time.Instant
import java.time.LocalDate

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class PointsPreviews

private fun previewPoints(index: Int, points: Int) = StudentPoints(
    studentId = "stu_$index",
    name = "Siswa Contoh $index",
    nisn = "00123456$index",
    className = "XI IPA ${index % 3 + 1}",
    points = points,
    limit = 100
)

private fun previewDetail(points: Int): StudentPointsDetail {
    val student = previewPoints(1, points)
    return StudentPointsDetail(
        student = student,
        history = listOf(
            previewReport("r1", ViolationStatus.APPROVED, students = 1).let {
                it.copy(students = it.students.map { row -> row.copy(id = student.studentId) })
            },
            previewReport("r2", ViolationStatus.PENDING, students = 1)
        ),
        reductions = listOf(
            PointReduction(
                id = "red_1",
                points = 5,
                reason = "Juara lomba debat tingkat provinsi",
                createdAt = Instant.parse("2026-12-18T02:00:00Z"),
                recorderName = "Pak Waka",
                achievementName = "Lomba Debat Provinsi"
            )
        )
    )
}

@PointsPreviews
@Composable
private fun PointsListPreview() {
    CoreAppTheme {
        ViolationPointsContent(
            uiState = ViolationPointsUiState(
                isLoading = false,
                students = listOf(previewPoints(1, 100), previewPoints(2, 85), previewPoints(3, 40), previewPoints(4, 0)),
                classes = listOf(ClassOption("c1", "XI IPA 1"), ClassOption("c2", "XI IPA 2")),
                classId = "c1"
            ),
            actions = ViolationPointsActions()
        )
    }
}

@PointsPreviews
@Composable
private fun StudentHistoryPreview() {
    val detail = previewDetail(points = 85)
    CoreAppTheme {
        ViolationStudentContent(
            uiState = ViolationStudentUiState(
                isLoading = false,
                detail = detail,
                timeline = detail.timeline(SchoolTimeZone.FALLBACK)
            ),
            actions = ViolationStudentActions()
        )
    }
}

@PointsPreviews
@Composable
private fun StudentAtZeroPreview() {
    val detail = previewDetail(points = 0).copy(history = emptyList(), reductions = emptyList())
    CoreAppTheme {
        ViolationStudentContent(
            uiState = ViolationStudentUiState(isLoading = false, detail = detail, timeline = emptyList()),
            actions = ViolationStudentActions()
        )
    }
}

@PointsPreviews
@Composable
private fun ReductionDialogPreview() {
    val detail = previewDetail(points = 85)
    CoreAppTheme {
        ViolationStudentContent(
            uiState = ViolationStudentUiState(
                isLoading = false,
                detail = detail,
                timeline = detail.timeline(SchoolTimeZone.FALLBACK),
                reduction = ReductionDialogState(
                    isVisible = true,
                    form = PointReductionForm(pointsText = "90", reason = "Prestasi lomba"),
                    pointsError = "Poin pengurangan maksimal 85",
                    achievements = listOf(AchievementOption("a1", "Lomba Debat Provinsi", LocalDate.of(2026, 11, 20))),
                    achievementsLoaded = true
                )
            ),
            actions = ViolationStudentActions()
        )
    }
}
