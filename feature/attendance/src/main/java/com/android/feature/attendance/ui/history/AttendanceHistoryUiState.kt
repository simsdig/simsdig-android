package com.android.feature.attendance.ui.history

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecord
import com.android.feature.attendance.ui.badge
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.TimelineRowUi
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AttendanceHistoryUiState(
    /** The month on screen, picked in Figma "History (month picker)". */
    val month: YearMonth = YearMonth.now(),
    /** Every row of [month], newest first. The filter narrows what is shown, not what is loaded. */
    val records: List<AttendanceRecord> = emptyList(),
    /** Figma "History (filter)": one status, or null for "Semua". */
    val filter: AttendanceOutcome? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    /**
     * The school's timezone, so a punch reads the same here as on the attendance screen. Null until
     * config lands (or if it fails), and the formatter falls back to the device's zone.
     */
    val timeZoneId: String? = null
) {
    val rows: List<HistoryRowUi>
        get() = records
            .filter { filter == null || it.outcome == filter }
            .map { it.toRowUi(timeZoneId) }

    /** Figma "History (empty)", in its own words. */
    val emptyMessage: String
        get() {
            val period = month.format(MONTH_YEAR)
            return filter?.let { "Tidak ada status “${it.label}” pada bulan $period." }
                ?: "Tidak ada presensi pada bulan $period."
        }

    companion object {
        /** The statuses Figma "History (filter)" lists, in its order, after "Semua". */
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

/** One row of the Figma "Card / History". */
data class HistoryRowUi(
    /** `yyyy-MM-dd`, what the detail page is opened with. */
    val date: String,
    /** "Senin, 21 September". */
    val title: String,
    /** "07.14 – 15.30", "07.32 – 11.30 · Telat 32 menit", or "–". */
    val subtitle: String,
    val badge: StatusBadgeUi,
    /** A day still running with nothing on it has nothing to open. */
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
    val span = when {
        arrival != null && departure != null -> "$arrival – $departure"
        arrival != null -> arrival
        // The timeline's own placeholder, so the missing arrival reads as a time that is not there.
        departure != null -> "${TimelineRowUi.EMPTY_TIME} – $departure"
        else -> NO_VALUE
    }
    val late = if (isLate && lateMinutes > 0 && arrival != null) " · Telat $lateMinutes menit" else ""
    return HistoryRowUi(
        date = date,
        title = runCatching { LocalDate.parse(date).format(DAY_TITLE) }.getOrDefault(date),
        subtitle = span + late,
        badge = outcome.badge(),
        isOpenable = outcome != AttendanceOutcome.PENDING
    )
}

internal fun String?.asZoneId(): ZoneId =
    this?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

/** An ISO stamp as "HH.mm" in [zone]. */
internal fun String.displayTime(zone: ZoneId): String? = runCatching {
    OffsetDateTime.parse(this).atZoneSameInstant(zone)
}.recoverCatching {
    Instant.parse(this).atZone(zone)
}.getOrNull()?.format(HOUR_MINUTE)
