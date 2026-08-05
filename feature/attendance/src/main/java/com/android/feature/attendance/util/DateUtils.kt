package com.android.feature.attendance.util

/**
 * One helper, for one job that is entirely local.
 *
 * A `parseIsoToMillis`/`formatDate` pair used to live here too, copied from the app module, and the
 * history screen was its only caller — it turned a `date` into millis-since-epoch and rendered it
 * back through a timezone, which is the wrong shape for a calendar day and shifted it by one whenever
 * the device's zone sat east of the school's. That screen reads the day as a `java.time.LocalDate`
 * now, so both are gone rather than left as a trap for the next caller.
 */
object DateUtils {

    /**
     * The calendar day of a date that may still carry a time: `"2026-07-31T00:00:00.000Z"` →
     * `"2026-07-31"`.
     *
     * Never applied to anything the server sends. Every self-service response honours its own
     * `format: date` contract since CR-608, so a fresh one is already a plain day; what still needs
     * this is [com.android.feature.attendance.data.local.AttendanceEvidenceStore], whose on-disk
     * entries from older builds were filed under the raw `DateTime @db.Date` the API used to return,
     * and those rows outlive the upgrade. Cutting the time part off loses nothing (that midnight *is*
     * the day) and makes the two spellings comparable. A value that really is `yyyy-MM-dd` passes
     * through untouched, as does anything shaped unexpectedly.
     */
    fun toCalendarDate(date: String): String =
        if (date.length > 10 && date[10] == 'T') date.take(10) else date
}
