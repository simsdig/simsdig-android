package com.android.feature.violation.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.violation.domain.model.ReportedStudent
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.model.ViolationTypeRef
import com.android.feature.violation.ui.components.ViolationPhotoUrls
import com.android.feature.violation.ui.list.ViolationListActions
import com.android.feature.violation.ui.list.ViolationListContent
import com.android.feature.violation.ui.list.ViolationListUiState
import java.time.LocalDate

internal fun previewStudent(index: Int, points: Int? = null) = ReportedStudent(
    id = "s$index",
    name = listOf("Andi Saputra", "Budi Hartono", "Citra Dewi", "Dewi Lestari")[index % 4],
    nisn = "00123456${70 + index}",
    className = "X IPA ${index % 3 + 1}",
    points = points
)

internal fun previewReport(
    id: String,
    status: ViolationStatus,
    students: Int = 2,
    photos: Int = 2,
    reviewNote: String? = null,
    reportedById: String? = "u1"
) = ViolationReport(
    id = id,
    date = LocalDate.of(2026, 12, 16),
    status = status,
    description = "Terlambat masuk kelas tiga kali berturut-turut.",
    photos = List(photos) { "violations/$it.jpg" },
    reviewNote = reviewNote,
    reportedById = reportedById,
    reporterName = "Bu Rina",
    reviewerName = if (status == ViolationStatus.PENDING) null else "Pak Waka",
    type = ViolationTypeRef(id = "t1", name = "Terlambat", points = 5),
    students = List(students) { previewStudent(it, points = if (status == ViolationStatus.APPROVED) 5 else null) }
)

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class ListPreviews

@ListPreviews
@Composable
private fun ListWithReportsPreview() {
    CoreAppTheme {
        ViolationListContent(
            uiState = ViolationListUiState(
                isLoading = false,
                reports = listOf(
                    previewReport("1", ViolationStatus.PENDING),
                    previewReport("2", ViolationStatus.APPROVED, students = 4),
                    previewReport("3", ViolationStatus.REJECTED, photos = 0)
                ),
                loadMoreError = "Masalah koneksi internet"
            ),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationListActions()
        )
    }
}

@ListPreviews
@Composable
private fun ListLoadingPreview() {
    CoreAppTheme {
        ViolationListContent(
            uiState = ViolationListUiState(isLoading = true),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationListActions()
        )
    }
}

@ListPreviews
@Composable
private fun ListEmptyPreview() {
    CoreAppTheme {
        ViolationListContent(
            uiState = ViolationListUiState(isLoading = false),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationListActions()
        )
    }
}

@ListPreviews
@Composable
private fun ListErrorPreview() {
    CoreAppTheme {
        ViolationListContent(
            uiState = ViolationListUiState(isLoading = false, error = "Masalah koneksi internet"),
            photoUrls = ViolationPhotoUrls.None,
            actions = ViolationListActions()
        )
    }
}
