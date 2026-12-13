package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.Appointment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Not DateUtils: in formatDate and formatTime the trailing `Z` is a literal and no zone is set, so
// the wall clock of a period date never shifts. LetterReviseViewModel relies on the same convention
// to round-trip dates. formatTimestamp is the exception: a history entry is a moment, so its `Z` is
// read as UTC with java.time and shown on the phone's clock.

internal fun mapLetterType(type: String?): LetterType = LetterType.fromApiKey(type)

private val INDONESIA_LOCALE = Locale.forLanguageTag("id-ID")

// Non-lenient so `2026-13-45` is refused, not rolled into 2027; unparseable input is returned unchanged.
internal fun formatDate(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd", INDONESIA_LOCALE),
        SimpleDateFormat("dd/MM/yyyy", INDONESIA_LOCALE),
        SimpleDateFormat("dd-MM-yyyy", INDONESIA_LOCALE)
    )

    val outputFormat = SimpleDateFormat("d MMM yyyy", INDONESIA_LOCALE)

    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(dateString)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }

    return dateString
}

// Blank is "" (not "-"): the timeline hides the line.
// A history entry is a moment, so a timestamp with `Z` or an offset is shown on the phone's clock: a
// request made at 17:54 WITA, sent as 09:54Z, shows 17:54. java.time reads any number of fraction
// digits (`.000Z`, `.123456Z`) and refuses the whole string or nothing, where SimpleDateFormat would
// stop at a fraction it cannot read and fall back to a pattern that drops the zone. A string with no
// zone has nothing to convert and keeps its wall clock. Anything else is handed back unchanged.
internal fun formatTimestamp(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return ""

    val moment = TIMESTAMP_WITH_ZONE.firstNotNullOfOrNull { format ->
        runCatching { OffsetDateTime.parse(timestamp, format).toInstant() }.getOrNull()
    } ?: TIMESTAMP_WITHOUT_ZONE.firstNotNullOfOrNull { format ->
        runCatching { LocalDateTime.parse(timestamp, format).atZone(ZoneId.systemDefault()) }
            .getOrNull()
            ?.toInstant()
    } ?: return timestamp

    return SimpleDateFormat("d MMM, HH:mm", INDONESIA_LOCALE).format(Date.from(moment))
}

// `+08:00` and `Z` first, then `+0800`. Both are strict, so `2026-02-30` or hour 25 is refused.
private val TIMESTAMP_WITH_ZONE: List<DateTimeFormatter> = listOf(
    DateTimeFormatter.ISO_OFFSET_DATE_TIME,
    DateTimeFormatterBuilder()
        .append(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        .appendOffset("+HHMM", "Z")
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)
        .withChronology(IsoChronology.INSTANCE),
)

private val TIMESTAMP_WITHOUT_ZONE: List<DateTimeFormatter> = listOf(
    DateTimeFormatter.ISO_LOCAL_DATE_TIME,
    DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT),
)

// Falls through to "-", not the raw string: it feeds a "Waktu" row.
internal fun formatTime(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE)
    )

    val outputFormat = SimpleDateFormat("HH:mm", INDONESIA_LOCALE)

    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(dateString)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }

    return "-"
}

private val APPOINTMENT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", INDONESIA_LOCALE)

/** "Jumat, 20 November 2026" from the appointment's `YYYY-MM-DD`; anything else is shown as sent. */
internal fun formatAppointmentDate(date: String?): String {
    if (date.isNullOrBlank()) return "-"
    return runCatching { LocalDate.parse(date.take(10)).format(APPOINTMENT_DAY) }.getOrDefault(date)
}

/** "08:00–11:00 WITA": the school's clock, whatever zone the phone is in. */
internal fun appointmentTimeRange(appointment: Appointment): String =
    "${appointment.startTime}\u2013${appointment.endTime} WITA"
