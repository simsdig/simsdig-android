package com.android.feature.attendance.ui.history

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.ui.badge
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.util.export.AttendanceExportFormat
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AttendanceHistoryUiState(
    val month: YearMonth = YearMonth.now(),
    val records: List<AttendanceRecord> = emptyList(),
    val filter: AttendanceOutcome? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val timeZoneId: String? = null,
    val today: String? = null,
    val owesToday: Boolean = false,
    val export: ExportProgressUi? = null,
    val exportError: String? = null
) {
    val rows: List<HistoryRowUi>
        get() {
            val loaded = records
                .filter { filter == null || it.outcome == filter }
                .map { it.toRowUi(timeZoneId) }
            return listOfNotNull(todayRow) + loaded
        }

    private val todayRow: HistoryRowUi?
        get() {
            val date = today ?: return null
            if (filter != null || !owesToday || records.any { it.date == date }) return null
            val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
            if (YearMonth.from(day) != month) return null
            return HistoryRowUi(
                date = date,
                title = day.format(DAY_TITLE),
                subtitle = NO_VALUE,
                badge = AttendanceOutcome.PENDING.badge(),
                isOpenable = false
            )
        }

    val isFiltered: Boolean
        get() = filter != null

    val isExporting: Boolean
        get() = export != null

    val monthLabel: String
        get() = month.format(MONTH_YEAR)

    val emptyMessage: String
        get() {
            val period = monthLabel
            return filter?.let { "Tidak ada status “${it.label}” pada bulan $period." }
                ?: "Tidak ada presensi pada bulan $period."
        }

    companion object {
        val FILTERS = listOf(
            AttendanceOutcome.PRESENT,
            AttendanceOutcome.OFFICIAL_DUTY,
            AttendanceOutcome.DISPENSATION,
            AttendanceOutcome.LEAVE,
            AttendanceOutcome.EXCUSED,
            AttendanceOutcome.SICK,
            AttendanceOutcome.ABSENT
        )
    }
}

data class ExportProgressUi(val format: AttendanceExportFormat, val progress: Float)

sealed interface AttendanceHistoryEffect {
    data class Share(val file: File, val format: AttendanceExportFormat) : AttendanceHistoryEffect
}

data class HistoryRowUi(
    val date: String,
    val title: String,
    val subtitle: String,
    val badge: StatusBadgeUi,
    val isOpenable: Boolean
)

private val ID = Locale("id", "ID")
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", ID)
private val DAY_TITLE = DateTimeFormatter.ofPattern("EEEE, d MMMM", ID)
private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH.mm", ID)

internal const val NO_VALUE = "–"

internal fun AttendanceRecord.toRowUi(zoneId: String?): HistoryRowUi {
    val zone = zoneId.asZoneId()
    val arrival = checkInAt?.displayTime(zone)
    val departure = checkOutAt?.displayTime(zone)
    val subtitle = if (arrival == null && departure == null) {
        NO_VALUE
    } else {
        val times = "${arrival ?: NO_VALUE} – ${departure ?: NO_VALUE}"
        if (isLate && lateMinutes > 0) "$times · Telat $lateMinutes menit" else times
    }
    return HistoryRowUi(
        date = date,
        title = runCatching { LocalDate.parse(date).format(DAY_TITLE) }.getOrDefault(date),
        subtitle = subtitle,
        badge = outcome.badge(),
        isOpenable = outcome != AttendanceOutcome.PENDING
    )
}

internal fun String?.asZoneId(): ZoneId =
    this?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

internal fun String.displayTime(zone: ZoneId): String? = runCatching {
    OffsetDateTime.parse(this).atZoneSameInstant(zone)
}.recoverCatching {
    Instant.parse(this).atZone(zone)
}.getOrNull()?.format(HOUR_MINUTE)
