package com.android.feature.calendar.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.WindowWidth
import com.android.core.designsystem.adaptive.columns
import com.android.core.designsystem.adaptive.rememberWindowWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.ui.components.AgendaRow
import com.android.feature.calendar.ui.components.CalendarEntryBottomSheet
import com.android.feature.calendar.ui.components.CalendarLegend
import com.android.feature.calendar.ui.components.MonthCalendarGrid
import com.android.feature.calendar.ui.util.CalendarDateUtils
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarContent(
    uiState: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onEntryClick: (CalendarEntry) -> Unit,
    onSheetDismiss: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val entriesByDate = remember(uiState.entries) { uiState.entries.groupBy { it.date } }
    val windowWidth = rememberWindowWidth()

    // A month grid grows square: at 1280dp a full-width one would be over a thousand dp tall and
    // push the agenda off the page entirely. From EXPANDED the two halves of the screen sit side by
    // side instead — the month keeps a sane cell size and the agenda is visible next to it, which is
    // how a month view is read on a tablet.
    val sideBySide = windowWidth == WindowWidth.EXPANDED

    // Below EXPANDED the agenda stays under the grid, and MEDIUM pairs the cards up rather than
    // stretching one date block across 760dp.
    val agendaColumns = if (sideBySide) 1 else windowWidth.columns(compact = 1, medium = 2, expanded = 2)

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kalender Sekolah",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                if (sideBySide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            MonthPane(
                                uiState = uiState,
                                entriesByDate = entriesByDate,
                                today = today,
                                onPreviousMonth = onPreviousMonth,
                                onNextMonth = onNextMonth,
                                onDayClick = onDayClick,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AgendaPane(
                                uiState = uiState,
                                columns = agendaColumns,
                                onEntryClick = onEntryClick,
                                onRetry = onRetry,
                            )
                        }
                    }
                } else {
                    MonthPane(
                        uiState = uiState,
                        entriesByDate = entriesByDate,
                        today = today,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onDayClick = onDayClick,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    AgendaPane(
                        uiState = uiState,
                        columns = agendaColumns,
                        onEntryClick = onEntryClick,
                        onRetry = onRetry,
                    )
                }

                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    if (uiState.showSheet) {
        CalendarEntryBottomSheet(
            date = uiState.sheetDate,
            entries = uiState.sheetEntries,
            onDismiss = onSheetDismiss,
        )
    }
}

/** The month itself: its navigation header, the grid, and the legend that explains the markers. */
@Composable
private fun MonthPane(
    uiState: CalendarUiState,
    entriesByDate: Map<LocalDate, List<CalendarEntry>>,
    today: LocalDate,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
) {
    MonthHeader(
        title = CalendarDateUtils.monthTitle(uiState.currentMonth),
        onPrevious = onPreviousMonth,
        onNext = onNextMonth,
    )

    Spacer(modifier = Modifier.height(12.dp))

    MonthCalendarGrid(
        month = uiState.currentMonth,
        entriesByDate = entriesByDate,
        today = today,
        onDayClick = onDayClick,
    )

    Spacer(modifier = Modifier.height(16.dp))

    CalendarLegend()
}

/** The month's entries as a list, with its own heading. */
@Composable
private fun AgendaPane(
    uiState: CalendarUiState,
    columns: Int,
    onEntryClick: (CalendarEntry) -> Unit,
    onRetry: () -> Unit,
) {
    Text(
        text = "Agenda Bulan Ini",
        modifier = Modifier.fillMaxWidth(),
        fontFamily = CustomFontFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimaryLight,
    )

    Spacer(modifier = Modifier.height(12.dp))

    AgendaSection(
        uiState = uiState,
        columns = columns,
        onEntryClick = onEntryClick,
        onRetry = onRetry,
    )
}

@Composable
private fun MonthHeader(
    title: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.Filled.ChevronLeft,
                contentDescription = "Bulan sebelumnya",
                tint = Primary,
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontFamily = CustomFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Bulan berikutnya",
                tint = Primary,
            )
        }
    }
}

@Composable
private fun AgendaSection(
    uiState: CalendarUiState,
    columns: Int,
    onEntryClick: (CalendarEntry) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        uiState.isLoading -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Primary)
        }

        uiState.showError -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = uiState.error ?: "Terjadi kesalahan",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onRetry) {
                Text(text = "Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
            }
        }

        uiState.isEmpty -> Text(
            text = "Tidak ada libur atau acara pada bulan ini.",
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
        )

        columns <= 1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uiState.agenda.forEach { entry ->
                AgendaRow(entry = entry, onClick = { onEntryClick(entry) })
            }
        }

        // Wider than one card needs: rows of [columns] cards, still ascending by date left to
        // right. Short final rows keep the column width instead of stretching to fill.
        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uiState.agenda.chunked(columns).forEach { rowEntries ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowEntries.forEach { entry ->
                        AgendaRow(
                            entry = entry,
                            onClick = { onEntryClick(entry) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowEntries.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
