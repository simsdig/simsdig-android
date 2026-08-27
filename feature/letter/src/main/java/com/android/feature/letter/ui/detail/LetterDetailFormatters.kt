package com.android.feature.letter.ui.detail

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.ui.components.LetterStatus
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * The non-Compose half of the detail screen: the status/type lookups and the three date formatters
 * `LetterDetailContent` hands down to its cards and to `LetterHistoryTimeline`.
 *
 * They live in their own file — the `DirectoryDetailSections.kt` precedent — because a `private`
 * top-level function is file-private in Kotlin, so as long as they sat next to the `@Composable`s
 * nothing could call them but that file. `internal` here keeps them off the module's public surface
 * while making the rules below assertable.
 *
 * **These are not `DateUtils`.** `DateUtils.parseIsoToMillis` reads a trailing `Z` as UTC and then
 * formats in the device zone, so the list card shifts a timestamp by the device offset. Everything
 * here treats the `Z` as a *literal* and sets no zone at all, so the detail screen reads the wall
 * clock as local and never shifts: `2026-08-27T20:00:00.000Z` is `28 Agu 2026` on a list card and
 * `27 Agu 2026` on the detail screen of the same UTC+8 phone. `LetterReviseViewModel` is on this
 * convention too, which is why a revised letter round-trips its own dates unchanged.
 */

/**
 * The status label the screen colours on. Anything unrecognised — a status the server added since
 * this build shipped — reads as [LetterStatus.PENDING] ("Menunggu") rather than failing.
 *
 * A second copy of this same six-way `when` lives in `LetterUiMapper` for the list card. They are
 * free to drift apart; both are pinned by tests.
 */
internal fun mapStatus(status: String?): LetterStatus {
    return when (status?.uppercase()) {
        "PENDING" -> LetterStatus.PENDING
        "PROCESS" -> LetterStatus.PROCESS
        "APPROVED" -> LetterStatus.APPROVED
        "REJECTED" -> LetterStatus.REJECTED
        "REVISION" -> LetterStatus.REVISION
        "CANCELLED" -> LetterStatus.CANCELLED
        else -> LetterStatus.PENDING
    }
}

internal fun mapLetterType(type: String?): LetterType = LetterType.fromApiKey(type)

private val INDONESIA_LOCALE = Locale.forLanguageTag("id-ID")

/**
 * A date as `d MMM yyyy` ("27 Agu 2026"), tried against seven accepted shapes in order.
 *
 * `isLenient = false` on every attempt, so `2026-13-45` is refused rather than rolled forward into
 * 2027. A string none of the seven accept is returned **unchanged** — the reader sees the raw value
 * instead of a wrong date — while a null or blank one is `"-"`.
 */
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

/**
 * A history entry's moment as `d MMM, HH:mm` ("27 Agu, 08:30"). Only the four date-*time* shapes are
 * accepted — a bare `yyyy-MM-dd` has no clock to show — and an unparseable value is returned
 * unchanged. Blank is `""`, not `"-"`: the timeline hides the line entirely rather than showing a dash.
 */
internal fun formatTimestamp(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return ""

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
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

/**
 * The clock half of a period, `HH:mm`. Unlike [formatDate] and [formatTimestamp] the fall-through is
 * `"-"` rather than the raw string: this one feeds a "Waktu" row, where echoing an ISO string back
 * at the reader would say nothing.
 */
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
