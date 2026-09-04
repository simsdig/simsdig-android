package com.android.feature.calendar.ui.calendar

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.SchoolCalendarType
import java.time.LocalDate
import java.time.YearMonth

// ============================================================================
// The school calendar at all three window widths (SG-39).
//
// COMPACT must look exactly as it does today. MEDIUM keeps the grid full width
// and pairs the agenda cards up. From EXPANDED the month and the agenda sit side
// by side — a full-width square month grid would be over a thousand dp tall on a
// tablet and would push the agenda off the page.
// ============================================================================

private val previewMonth = YearMonth.of(2026, 9)

private fun previewEntry(
    id: String,
    day: Int,
    type: SchoolCalendarType,
    title: String,
    description: String? = null,
    appliesToRoles: List<String> = emptyList(),
) = CalendarEntry(
    id = id,
    date = previewMonth.atDay(day),
    type = type,
    title = title,
    description = description,
    appliesToRoles = appliesToRoles,
)

private val previewEntries = listOf(
    previewEntry(
        "1", 1, SchoolCalendarType.EVENT, "Upacara pembukaan bulan bahasa",
        "Seluruh siswa mengenakan pakaian adat.",
    ),
    previewEntry("2", 7, SchoolCalendarType.EVENT, "Penilaian tengah semester", appliesToRoles = listOf("STUDENT")),
    previewEntry("3", 8, SchoolCalendarType.EVENT, "Penilaian tengah semester", appliesToRoles = listOf("STUDENT")),
    previewEntry("4", 12, SchoolCalendarType.SCHOOL_HOLIDAY, "Libur jeda tengah semester"),
    previewEntry("5", 17, SchoolCalendarType.NATIONAL_HOLIDAY, "Maulid Nabi Muhammad SAW"),
    previewEntry("6", 21, SchoolCalendarType.EVENT, "Rapat wali murid kelas XII"),
    previewEntry("7", 23, SchoolCalendarType.OTHER, "Pengumpulan rapor tengah semester"),
    previewEntry("8", 28, SchoolCalendarType.EVENT, "Gelar karya proyek P5"),
)

@AdaptivePreviews
@Composable
private fun CalendarContentPreview() {
    CoreAppTheme(darkTheme = false) {
        CalendarContent(
            uiState = CalendarUiState(currentMonth = previewMonth, entries = previewEntries),
            onPreviousMonth = {},
            onNextMonth = {},
            onRefresh = {},
            onBack = {},
            onDayClick = {},
            onEntryClick = {},
            onSheetDismiss = {},
            onRetry = {},
        )
    }
}

/** A quiet month: the grid still has to hold the space, the agenda says there is nothing in it. */
@AdaptivePreviews
@Composable
private fun CalendarContentEmptyPreview() {
    CoreAppTheme(darkTheme = false) {
        CalendarContent(
            uiState = CalendarUiState(currentMonth = YearMonth.from(LocalDate.of(2026, 12, 1))),
            onPreviousMonth = {},
            onNextMonth = {},
            onRefresh = {},
            onBack = {},
            onDayClick = {},
            onEntryClick = {},
            onSheetDismiss = {},
            onRetry = {},
        )
    }
}
