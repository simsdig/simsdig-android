package com.android.feature.attendance.ui.preview

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.attendance.data.local.AttendancePunchEvidence
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.ui.components.MapPoint
import com.android.feature.attendance.ui.history.AttendanceHistoryContent
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailContent
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailUiState
import com.android.feature.attendance.ui.history.AttendanceHistoryDetailViewModel
import com.android.feature.attendance.ui.history.AttendanceHistoryUiState
import com.android.feature.attendance.ui.history.ExportProgressCard
import com.android.feature.attendance.ui.history.MonthPickerContent
import com.android.feature.attendance.ui.preview.AttendancePreviewData.record
import java.time.YearMonth

/* Figma "Attendance History / Android", light and dark. */

private fun stamp(date: String, time: String) = "${date}T$time:00+08:00"

private val september = listOf(
    record(AttendanceOutcome.PENDING, date = "2026-09-22"),
    record(date = "2026-09-21", checkInAt = stamp("2026-09-21", "07:14"), checkOutAt = stamp("2026-09-21", "15:30")),
    record(date = "2026-09-18", checkInAt = stamp("2026-09-18", "07:32"), checkOutAt = stamp("2026-09-18", "11:30"), lateMinutes = 32),
    record(date = "2026-09-17", checkInAt = stamp("2026-09-17", "07:05"), checkOutAt = stamp("2026-09-17", "15:31")),
    record(AttendanceOutcome.SICK, date = "2026-09-16"),
    record(date = "2026-09-15", checkInAt = stamp("2026-09-15", "07:10"), checkOutAt = stamp("2026-09-15", "15:29")),
    record(AttendanceOutcome.ABSENT, date = "2026-09-14"),
    record(date = "2026-09-12", checkInAt = stamp("2026-09-12", "07:20"), checkOutAt = stamp("2026-09-12", "12:02")),
    record(AttendanceOutcome.OFFICIAL_DUTY, date = "2026-09-11")
)

private val historyState = AttendanceHistoryUiState(
    month = YearMonth.of(2026, 9),
    records = september,
    timeZoneId = "Asia/Makassar"
)

@Composable
private fun HistoryPreview(
    state: AttendanceHistoryUiState,
    filterOpen: Boolean = false,
    downloadOpen: Boolean = false
) = PreviewFrame {
    AttendanceHistoryContent(
        uiState = state,
        onBack = {},
        onSelectMonth = {},
        onSelectFilter = {},
        onOpenDay = {},
        onRefresh = {},
        initialFilterOpen = filterOpen,
        initialDownloadOpen = downloadOpen
    )
}

@StatePreviews @Composable
private fun HistoryDownloadPreview() = HistoryPreview(historyState, downloadOpen = true)

@StatePreviews @Composable
private fun HistoryPreparingPreview() = PreviewFrame {
    AttendanceHistoryContent(
        uiState = historyState,
        onBack = {},
        onSelectMonth = {},
        onSelectFilter = {},
        onOpenDay = {},
        onRefresh = {}
    )
    Scrim {
        ExportProgressCard(
            monthLabel = historyState.monthLabel,
            progress = 0.6f,
            onCancel = {},
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = Spacing.xxxxl)
        )
    }
}

@StatePreviews @Composable
private fun HistoryErrorPreview() = HistoryPreview(
    historyState.copy(records = emptyList(), error = "Masalah koneksi internet")
)

@StatePreviews @Composable
private fun HistoryListPreview() = HistoryPreview(historyState)

@StatePreviews @Composable
private fun HistoryMonthPickerPreview() = PreviewFrame {
    AttendanceHistoryContent(
        uiState = historyState,
        onBack = {},
        onSelectMonth = {},
        onSelectFilter = {},
        onOpenDay = {},
        onRefresh = {}
    )
    Scrim {
        PreviewSheet(BackgroundPaperLight) {
            MonthPickerContent(selected = YearMonth.of(2026, 9), onApply = {}, onCancel = {})
        }
    }
}

@StatePreviews @Composable
private fun HistoryFilterPreview() = HistoryPreview(historyState, filterOpen = true)

@StatePreviews @Composable
private fun HistoryEmptyPreview() = HistoryPreview(
    historyState.copy(records = september.filter { it.outcome != AttendanceOutcome.SICK }, filter = AttendanceOutcome.SICK)
)

private val detailRecord = record(
    date = "2026-09-18",
    checkInAt = stamp("2026-09-18", "07:32"),
    checkOutAt = stamp("2026-09-18", "11:30"),
    lateMinutes = 32,
    note = "Macet di jalan"
)

@StatePreviews @Composable
private fun HistoryDetailPreview() = PreviewFrame {
    val evidence = listOf(true, false).map { isCheckIn ->
        AttendancePunchEvidence("2026-09-18", "group-1", isCheckIn, "preview.jpg", null, 0L)
    }
    AttendanceHistoryDetailContent(
        uiState = AttendanceHistoryDetailUiState(
            isLoading = false,
            detail = AttendanceHistoryDetailViewModel.detailOf(detailRecord, "Asia/Makassar", evidence).copy(
                periodic = "6 dari 8 tercatat",
                position = MapPoint(-0.4955, 117.1450)
            )
        ),
        isDark = LocalAppColors.current == DarkAppColors,
        onBack = {},
        onRetry = {}
    )
}

@StatePreviews @Composable
private fun HistoryDetailNoPeriodicPreview() = PreviewFrame {
    AttendanceHistoryDetailContent(
        uiState = AttendanceHistoryDetailUiState(
            isLoading = false,
            detail = AttendanceHistoryDetailViewModel.detailOf(detailRecord, "Asia/Makassar", emptyList()).copy(
                position = MapPoint(-0.4955, 117.1450)
            )
        ),
        isDark = LocalAppColors.current == DarkAppColors,
        onBack = {},
        onRetry = {}
    )
}
