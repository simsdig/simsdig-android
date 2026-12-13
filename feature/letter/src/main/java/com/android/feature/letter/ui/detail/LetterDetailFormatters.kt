package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.Appointment
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.text.SimpleDateFormat
import java.util.Locale

// Not DateUtils: in formatDate and formatTime the trailing `Z` is a literal and no zone is set, so
// the wall clock of a period date never shifts. LetterReviseViewModel relies on the same convention
// to round-trip dates. formatTimestamp is the exception: a history entry is a moment, so its `Z` is
// read as UTC and shown on the phone's clock.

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
// `XXX` reads the server's `Z` (or an offset) as a zone, so a history entry made at 17:54 WITA, sent
// as 09:54Z, shows as 17:54. A string with no zone has nothing to convert and keeps its wall clock.
internal fun formatTimestamp(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return ""

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE)
    )

    val outputFormat = SimpleDateFormat("d MMM, HH:mm", INDONESIA_LOCALE)

    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(timestamp)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }

    return timestamp
}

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
