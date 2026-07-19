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

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Agenda Bulan Ini",
                    fontFamily = CustomFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                )

                Spacer(modifier = Modifier.height(12.dp))

                AgendaSection(
                    uiState = uiState,
                    onEntryClick = onEntryClick,
                    onRetry = onRetry,
                )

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

        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uiState.agenda.forEach { entry ->
                AgendaRow(entry = entry, onClick = { onEntryClick(entry) })
            }
        }
    }
}
