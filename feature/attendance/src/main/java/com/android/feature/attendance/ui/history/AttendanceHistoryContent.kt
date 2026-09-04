package com.android.feature.attendance.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.WindowWidth
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.adaptive.rememberWindowWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.ui.components.MonthRecapCard
import com.android.feature.attendance.ui.components.MonthYearPicker
import com.android.feature.attendance.ui.components.TopBarGeneral
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================================
// RIWAYAT PRESENSI
//
// The page used to open on a bare paginated list: one card per day, each holding
// two boxed sub-cards for Masuk and Keluar, and no answer anywhere to the
// question people actually come here with — how did this month go. The month's
// totals now lead, from the recap endpoint the feature already had wired but
// never called, and each day collapses to a single row: a date block tinted by
// its outcome, the two times as one span, and only the flags that apply.
// ============================================================================

@Composable
fun AttendanceHistoryContent(
    uiState: AttendanceHistoryUiState,
    onMonthYearChanged: (month: Int, year: Int) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Summary and detail are two answers to the same question, so from EXPANDED they sit next to
    // each other: the month's tally stays on screen while the reader scans the days behind it,
    // instead of scrolling out of sight the moment the list starts. Below that there is not enough
    // room for two useful columns, so the page stays one bounded column — a 9dp meter drawn 1200dp
    // wide and a date block with 700dp of nothing beside it are not uses of the space.
    val sideBySide = rememberWindowWidth() == WindowWidth.EXPANDED

    Scaffold(
        topBar = {
            TopBarGeneral(title = "Riwayat Presensi", onBackClick = onNavigateBack)
        },
        containerColor = BackgroundDefaultLight
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 24.dp)
                .then(if (sideBySide) Modifier else Modifier.contentWidth()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        SummaryPane(uiState = uiState, onMonthYearChanged = onMonthYearChanged)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        DetailPane(uiState = uiState, onLoadMore = onLoadMore, onRefresh = onRefresh)
                    }
                }
            } else {
                SummaryPane(uiState = uiState, onMonthYearChanged = onMonthYearChanged)
                DetailPane(uiState = uiState, onLoadMore = onLoadMore, onRefresh = onRefresh)
            }
        }
    }
}

/** The period picker and the month's tally — what the reader came here to know. */
@Composable
private fun SummaryPane(
    uiState: AttendanceHistoryUiState,
    onMonthYearChanged: (month: Int, year: Int) -> Unit
) {
    MonthYearPicker(
        selectedMonth = uiState.selectedMonth,
        selectedYear = uiState.selectedYear,
        onMonthYearChanged = onMonthYearChanged
    )

    // The summary leads: it answers the question in one glance, and the list is the detail behind it
    // rather than the other way round — beside it on a wide window, below it otherwise.
    MonthRecapCard(
        recap = uiState.recap,
        monthLabel = uiState.recapPeriodLabel
    )
}

/** The days behind the tally, one row each. */
@Composable
private fun DetailPane(
    uiState: AttendanceHistoryUiState,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit
) {
    when {
        uiState.isLoading -> LoadingBlock()

        !uiState.historyError.isNullOrBlank() && uiState.attendanceRecords.isEmpty() ->
            HistoryErrorCard(message = uiState.historyError, onRetry = onRefresh)

        uiState.attendanceRecords.isEmpty() -> EmptyBlock()

        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("RINCIAN HARIAN")

                uiState.attendanceRecords.forEachIndexed { index, record ->
                    AttendanceHistoryRow(record = record, zoneId = uiState.timeZoneId)

                    if (index == uiState.attendanceRecords.lastIndex - 2 &&
                        !uiState.isEndReached &&
                        !uiState.isLoadingMore
                    ) {
                        LaunchedEffect(uiState.attendanceRecords.size) { onLoadMore() }
                    }
                }

                if (uiState.isLoadingMore) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Primary,
                            strokeWidth = 2.dp
                        )
                    }
                }

                if (uiState.isEndReached) {
                    Text(
                        text = "Semua riwayat bulan ini sudah ditampilkan",
                        fontFamily = CustomFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = TextSecondaryLight,
        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
    )
}

/**
 * One day, one row. The date block carries the outcome as a tint and the badge names it, so the
 * verdict is never colour-only. Times read as a single span because that's how a day is remembered —
 * not as two independent stamps in two separate boxes.
 */
@Composable
private fun AttendanceHistoryRow(
    record: AttendanceRecord,
    zoneId: String?,
    modifier: Modifier = Modifier
) {
    val day = record.date.asCalendarDate()
    val outcome = record.outcome.presentation()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DateBlock(day = day, tint = outcome.color)

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = day.format("EEEE"),
                    fontFamily = CustomFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight
                )
                OutcomeBadge(label = outcome.label, color = outcome.color)
            }

            Spacer(Modifier.height(3.dp))

            TimeSpan(record = record, zoneId = zoneId)

            val flags = record.flags()
            if (flags != null) {
                Text(
                    text = flags,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarningDark,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }

            if (!record.note.isNullOrBlank()) {
                Text(
                    text = record.note,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondaryLight.copy(alpha = 0.85f),
                    maxLines = 2,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun DateBlock(day: LocalDate?, tint: Color) {
    Column(
        modifier = Modifier
            .size(width = 44.dp, height = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = day.format("d"),
            fontFamily = CustomFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Text(
            text = day.format("MMM").uppercase(),
            fontFamily = CustomFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = TextSecondaryLight
        )
    }
}

@Composable
private fun TimeSpan(record: AttendanceRecord, zoneId: String?) {
    val checkIn = record.checkInAt?.displayTime(zoneId)
    val checkOut = record.checkOutAt?.displayTime(zoneId)

    if (checkIn == null && checkOut == null) {
        Text(
            text = "Tidak ada presensi",
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextDisabledLight
        )
        return
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = checkIn ?: "--:--",
            fontFamily = CustomFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (checkIn != null) TextPrimaryLight else TextDisabledLight,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Icon(
            painter = painterResource(R.drawable.ic_arrow_forward_24),
            contentDescription = "sampai",
            tint = TextSecondaryLight.copy(alpha = 0.6f),
            modifier = Modifier.size(13.dp).padding(horizontal = 1.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = checkOut ?: "--:--",
            fontFamily = CustomFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (checkOut != null) TextPrimaryLight else TextDisabledLight,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        record.workMinutes?.takeIf { it > 0 }?.let { minutes ->
            Spacer(Modifier.width(8.dp))
            Text(
                text = "· ${minutes.asWorkDuration()}",
                fontFamily = CustomFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun OutcomeBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun LoadingBlock() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(30.dp),
            color = Primary,
            strokeWidth = 3.dp
        )
    }
}

@Composable
private fun EmptyBlock() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .padding(vertical = 34.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar_24),
            contentDescription = null,
            tint = TextDisabledLight,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Belum ada riwayat presensi",
            fontFamily = CustomFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Text(
            text = "Pilih bulan lain untuk melihat periode sebelumnya.",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

@Composable
private fun HistoryErrorCard(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Error.copy(alpha = 0.06f))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_error_24),
            contentDescription = null,
            tint = Error,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Riwayat gagal dimuat",
            fontFamily = CustomFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight
        )
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 3.dp)
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Primary)
                .clickable { onRetry() }
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh_24),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Coba lagi",
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

// ---- presentation helpers ---------------------------------------------------

private data class OutcomePresentation(val label: String, val color: Color)

/** Colour is this screen's business; the wording is [AttendanceOutcome.label]'s, so a verdict can't be named one thing here and another in a toast. */
@Composable
private fun AttendanceOutcome.presentation(): OutcomePresentation = OutcomePresentation(
    label = label,
    color = when (this) {
        AttendanceOutcome.PRESENT -> Success
        AttendanceOutcome.PERMIT -> Info
        AttendanceOutcome.ABSENT -> Error
        AttendanceOutcome.PENDING -> WarningDark
    }
)

/**
 * Only the exceptions, joined into one line. A day where nothing went sideways says nothing here,
 * which is what makes the days that did stand out.
 */
private fun AttendanceRecord.flags(): String? {
    val parts = buildList {
        if (isLate && lateMinutes > 0) add("Terlambat $lateMinutes menit")
        if (isEarlyLeave && earlyLeaveMinutes > 0) add("Pulang cepat $earlyLeaveMinutes menit")
        if (missingCheckIn) add("Tanpa presensi masuk")
        if (missingCheckOut) add("Tanpa presensi keluar")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun Int.asWorkDuration(): String {
    val hours = this / 60
    val minutes = this % 60
    return if (hours > 0) "${hours}j ${minutes}m" else "${minutes}m"
}

/**
 * The record's `date` as the calendar day it is.
 *
 * No timezone is involved, and that is the point. This used to go through millis-since-epoch and then
 * back out through the school's zone, which was a workaround for a `date` the API sent as a full UTC
 * datetime — and it shifted the day by one whenever the device's zone sat east of the school's, since
 * the parse and the render disagreed about which zone the value belonged to. Indonesia spans three
 * zones, so a WIT phone at a WIB school met it. CR-608 made `/me/history` honour `format: date`, so
 * the day is simply read as a day. Returns null on anything unparseable rather than a made-up date.
 */
private fun String.asCalendarDate(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

/** A date part in Indonesian, or an em dash when there was no date to read. */
private fun LocalDate?.format(pattern: String): String =
    this?.format(DateTimeFormatter.ofPattern(pattern, Locale("id", "ID"))) ?: "—"

/**
 * The school's zone, or the device's while config hasn't landed. Used for the punch *stamps*, which
 * really are instants — unlike the day above.
 *
 * Deliberately not `TimeZone.getTimeZone`, which answers GMT for anything it doesn't recognise —
 * silently, and seven hours off for this audience. [ZoneId.of] throws on garbage instead.
 */
private fun String?.asZoneId(): ZoneId =
    runCatching { ZoneId.of(this) }.getOrElse { ZoneId.systemDefault() }

/**
 * An ISO 8601 instant as "HH:mm" in [zoneId] — the school's timezone, so a punch reads the same here
 * as it does on the attendance screen. Falls back to the device's zone when config hasn't landed.
 * Returns null on anything unparseable rather than showing a guess.
 */
private fun String.displayTime(zoneId: String?): String? {
    val zone = zoneId.asZoneId()
    return runCatching { OffsetDateTime.parse(this).atZoneSameInstant(zone) }
        .recoverCatching { Instant.parse(this).atZone(zone) }
        .getOrNull()
        ?.format(DateTimeFormatter.ofPattern("HH:mm", Locale("id", "ID")))
}
