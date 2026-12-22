package com.android.core.common.time

import com.android.core.common.SchoolProvider
import java.time.ZoneId

/**
 * The school's `attendance.timezone`, the zone Core decides "today" in. Only the Presensi endpoints carry it, and a
 * feature cannot depend on another, so Presensi reports it here and any feature that needs the school's day reads it.
 *
 * A zone is kept for the school it came from: after switching schools the next one is on [FALLBACK] until its own
 * zone arrives, never on the previous school's.
 */
class SchoolTimeZone(private val school: () -> String? = SchoolProvider::getCurrentBaseUrl) {

    private class Heard(val school: String?, val zone: ZoneId)

    @Volatile
    private var heard: Heard? = null

    /** A missing or unknown zone is ignored: Core answers with its own fallback, so it says nothing new. */
    fun onSchoolZone(id: String?) {
        val zone = id?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: return
        heard = Heard(school(), zone)
    }

    fun zone(): ZoneId = heard?.takeIf { it.school == school() }?.zone ?: FALLBACK

    companion object {
        /** Core's own fallback when a school has no `attendance.timezone`. */
        val FALLBACK: ZoneId = ZoneId.of("Asia/Makassar")
    }
}
