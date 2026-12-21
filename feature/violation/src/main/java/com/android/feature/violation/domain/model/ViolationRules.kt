package com.android.feature.violation.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object ViolationRules {
    const val MAX_PHOTOS = 5
    const val MAX_PHOTO_BYTES: Long = 10L * 1024 * 1024
    const val MAX_STUDENTS = 100
    const val MAX_DESCRIPTION_LENGTH = 1000
    const val MAX_REVIEW_NOTE_LENGTH = 1000
    const val MAX_REDUCTION_REASON_LENGTH = 1000
    const val SEARCH_MIN_LENGTH = 3
    const val DEFAULT_PAGE_SIZE = 20

    /** The `type` Core's presign route keys its ability, folder and mime rules on. */
    const val UPLOAD_TYPE = "VIOLATION"

    val ALLOWED_PHOTO_TYPES: List<String> = listOf("image/jpeg", "image/png", "image/webp")
}

/**
 * Core compares the report date with "today" on the school's calendar, not the phone's, so a phone set
 * to another zone must not offer or refuse a day Core would judge differently.
 */
object SchoolCalendar {
    val DEFAULT_ZONE: ZoneId = ZoneId.of("Asia/Makassar")

    fun today(now: Instant, zone: ZoneId = DEFAULT_ZONE): LocalDate = now.atZone(zone).toLocalDate()

    fun isInFuture(date: LocalDate, today: LocalDate): Boolean = date.isAfter(today)
}
