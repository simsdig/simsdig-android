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
    val timeZoneId: String? = null,
    /** The school's today, `yyyy-MM-dd`, off the server's clock. Null until the config lands. */
    val today: String? = null,
    /** Today carries a schedule, so it owes a punch and leads the list until it is on record. */
    val owesToday: Boolean = false,
    /** The download being built (Figma "History (preparing)"), or null when none is. */
    val export: ExportProgressUi? = null,
    /** Why the last download failed, shown in the "Gagal" dialog until dismissed. */
    val exportError: String? = null
) {
    val rows: List<HistoryRowUi>
        get() {
            val loaded = records
                .filter { filter == null || it.outcome == filter }
                .map { it.toRowUi(timeZoneId) }
            return listOfNotNull(todayRow) + loaded
        }

    /**
     * Figma "History": today first with "Belum Presensi", on the current month unfiltered, while it
     * owes a punch and nothing is on record for it yet (iOS `showsToday`). Nothing to open.
     */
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

    /** The funnel is filled while a status narrows the list. */
    val isFiltered: Boolean
        get() = filter != null

    val isExporting: Boolean
        get() = export != null

    /** "September 2026", as the preparing dialog names the month. */
    val monthLabel: String
        get() = month.format(MONTH_YEAR)

    /** Figma "History (empty)", in its own words. */
    val emptyMessage: String
        get() {
            val period = monthLabel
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

/** A download on its way: the format asked for and how far it has got, 0 to 1. */
data class ExportProgressUi(val format: AttendanceExportFormat, val progress: Float)

sealed interface AttendanceHistoryEffect {
    /** The file is written: hand it to the share sheet. */
    data class Share(val file: File, val format: AttendanceExportFormat) : AttendanceHistoryEffect
}

/** One row of the Figma "Card / History". */
data class HistoryRowUi(
    /** `yyyy-MM-dd`, what the detail page is opened with. */
    val date: String,
    /** "Senin, 21 September". */
    val title: String,
    /** "07.14 – 15.30", "07.32 – 11.30 · Telat 32 menit", "07.14 – –", or "–". */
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

/**
 * The day, its punch times with the lateness appended rather than shown as a status of its own (a
 * late day is still a present day), and one badge. A missing time is a single en dash, and a day with
 * no punches at all is one en dash in all (iOS `subtitle(for:)`).
 */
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

/** An ISO stamp as "HH.mm" in [zone]. */
internal fun String.displayTime(zone: ZoneId): String? = runCatching {
    OffsetDateTime.parse(this).atZoneSameInstant(zone)
}.recoverCatching {
    Instant.parse(this).atZone(zone)
}.getOrNull()?.format(HOUR_MINUTE)
