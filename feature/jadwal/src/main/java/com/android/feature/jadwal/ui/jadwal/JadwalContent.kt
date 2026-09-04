package com.android.feature.jadwal.ui.jadwal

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
import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.ui.components.ClassFilterDropdown
import com.android.feature.jadwal.ui.components.DayTabRow
import com.android.feature.jadwal.ui.components.ScheduleRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JadwalContent(
    uiState: JadwalUiState,
    onDaySelected: (Int) -> Unit,
    onClassSelected: (String?) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Jadwal Pelajaran",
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
            when {
                uiState.isLoading -> LoadingState()
                uiState.showError -> ErrorState(message = uiState.error, onRetry = onRetry)
                uiState.isEmpty -> EmptyState(text = "Belum ada jadwal yang tersedia.")
                else -> LoadedState(
                    uiState = uiState,
                    onDaySelected = onDaySelected,
                    onClassSelected = onClassSelected,
                )
            }
        }
    }
}

@Composable
private fun LoadedState(
    uiState: JadwalUiState,
    onDaySelected: (Int) -> Unit,
    onClassSelected: (String?) -> Unit,
) {
    val windowWidth = rememberWindowWidth()

    // Day tabs and the class filter narrow the same list, so on a tablet they share one line
    // instead of stacking and pushing the timetable itself further down the page.
    val filtersShareALine = windowWidth != WindowWidth.COMPACT

    // A day of the timetable reads top to bottom, so extra width buys a second chronological
    // column rather than a wider card. Two columns only from EXPANDED: at the low end of MEDIUM
    // (600dp) two of them leave under 180dp for a subject name — narrower than a phone gives it.
    val timetableColumns = windowWidth.columns(compact = 1, medium = 1, expanded = 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        if (filtersShareALine && uiState.showClassFilter) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DayTabRow(
                    days = uiState.availableDays,
                    selectedDay = uiState.selectedDay,
                    onDaySelected = onDaySelected,
                    modifier = Modifier.weight(1f),
                )
                ClassFilterDropdown(
                    classes = uiState.classes,
                    selectedClassId = uiState.selectedClassId,
                    selectedClassName = uiState.selectedClassName,
                    onClassSelected = onClassSelected,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        } else {
            DayTabRow(
                days = uiState.availableDays,
                selectedDay = uiState.selectedDay,
                onDaySelected = onDaySelected,
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.showClassFilter) {
                ClassFilterDropdown(
                    classes = uiState.classes,
                    selectedClassId = uiState.selectedClassId,
                    selectedClassName = uiState.selectedClassName,
                    onClassSelected = onClassSelected,
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        if (uiState.isDayEmpty) {
            EmptyState(text = "Tidak ada jadwal pada hari ini.")
        } else {
            Timetable(entries = uiState.visibleEntries, columns = timetableColumns)
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * The selected day's slots. One column is the phone layout, untouched. Beyond that the day is split
 * *by column*, not by row, so each column keeps the day's own order top to bottom the way a printed
 * timetable is read, instead of zig-zagging left, right, left.
 */
@Composable
private fun Timetable(entries: List<ScheduleEntry>, columns: Int) {
    if (columns <= 1 || entries.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            entries.forEach { entry ->
                ScheduleRow(entry = entry)
            }
        }
        return
    }

    val perColumn = (entries.size + columns - 1) / columns
    val chunks = entries.chunked(perColumn)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        chunks.forEach { columnEntries ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                columnEntries.forEach { entry ->
                    ScheduleRow(entry = entry)
                }
            }
        }
        // Fewer entries than columns: the ones that exist keep their column width rather than
        // stretching to fill the row and breaking alignment with the fuller days.
        repeat(columns - chunks.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = Primary)
    }
}

@Composable
private fun ErrorState(message: String?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message ?: "Terjadi kesalahan",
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
}

@Composable
private fun EmptyState(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        fontFamily = CustomFontFamily,
        fontSize = 14.sp,
        color = TextSecondaryLight,
        textAlign = TextAlign.Center,
    )
}
