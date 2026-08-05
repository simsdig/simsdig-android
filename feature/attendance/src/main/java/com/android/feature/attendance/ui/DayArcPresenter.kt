package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow

// ============================================================================
// DAY ARC — the presentation model behind the Kartu Presensi hero.
//
// The screen used to lead with a ticking wall clock, which told the reader
// nothing their phone's status bar didn't already say. This replaces it with
// the one thing a school day actually is: a bounded span with two gates.
//
//   span   = checkInOpenAt .. checkOutCloseAt   (the whole obligation)
//   fill   = span start .. now                  (how much of it has passed)
//   gates  = masuk / pulang, each at its real time position on that span
//   centre = the single number that matters in the current state
//
// Everything here is derived from server-supplied values only. The server owns
// enforcement via SlotState; this file decides nothing, it only phrases what
// SlotState already said. Kept pure and free of Compose so it can be unit
// tested — see DayArcPresenterTest.
// ============================================================================

/** Semantic colour role. Resolved to a real token in composable scope, since the tokens are @Composable getters. */
enum class ArcTone { NEUTRAL, INFO, SUCCESS, WARNING, ERROR }

enum class GateStatus {
    /** Punched — the node is filled and carries a timestamp. */
    PASSED,

    /** The gate the server is accepting right now. */
    ACTIVE,

    /** Still ahead. */
    PENDING,

    /** The window closed without a punch. */
    MISSED
}

data class DayArcGate(
    /** "masuk" / "pulang" — the noun, lowercase, as it reads under the arc. */
    val label: String,
    /** When this gate is open, e.g. "06:30–07:15". Null when the server didn't send both ends. */
    val window: String?,
    /** The punch itself once it lands, else null. */
    val stampedAt: String?,
    /** Where the node sits on the arc, 0f..1f. */
    val position: Float,
    val status: GateStatus
)

data class DayArcState(
    /** The state, in words. The single source of the status headline — nothing else restates it. */
    val headline: String,
    /** The one number worth showing right now: a countdown, time elapsed at school, or an opening time. */
    val metric: String?,
    /** What [metric] is measuring. Never repeats [headline]. */
    val metricCaption: String?,
    val tone: ArcTone,
    /** How far "now" has travelled through the day, 0f..1f. Also where the marker sits. */
    val progress: Float,
    /** True while the state is genuinely changing second to second — drives the marker and the pulse. */
    val isLive: Boolean,
    val gates: List<DayArcGate>,
    /**
     * False when the server didn't send enough window times to place anything on a span. The card
     * then drops the arc and renders the same headline/metric/gates as plain rows, rather than
     * drawing a geometry built on guesses.
     */
    val hasSpan: Boolean
)

object DayArcPresenter {

    fun derive(state: AttendanceUiState): DayArcState {
        val role = state.role
        val slot = state.activeSlot
        val window = slot?.window
        val now = state.nowSecondOfDay

        val span = spanOf(window)
        val progress = span.fractionAt(now)

        val gates = buildGates(state, window, span)

        // Time already spent at school: from the check-in stamp to the check-out stamp, or to now
        // while the day is still running.
        val elapsedSeconds = state.clockInTime?.toSecondOfDay()?.let { checkedInAt ->
            val until = state.clockOutTime?.toSecondOfDay() ?: now
            (until - checkedInAt).takeIf { it >= 0 }
        }

        // Seconds left in whichever window the server currently has open.
        val remainingSeconds = when (slot?.state) {
            SlotState.CHECK_IN -> window?.checkInCloseAt
            SlotState.CHECK_OUT -> window?.checkOutCloseAt
            else -> null
        }?.toSecondOfDay()?.let { closesAt -> (closesAt - now).takeIf { it >= 0 } }

        // Display-only lateness, before any punch lands. The server still owns the verdict (it
        // returns isLate on the record); this exists so the reader finds out while there's still
        // time to hurry, instead of after the fact.
        val pendingLateSeconds = if (!state.hasClockedIn && slot?.state == SlotState.CHECK_IN) {
            window?.startAt?.toSecondOfDay()?.let { startsAt ->
                (now - startsAt - window.lateToleranceMinutes * 60).takeIf { it > 0 }
            }
        } else {
            null
        }

        // Read, never recomputed. This file used to derive its own `hasClockedIn && !hasClockedOut`,
        // which disagreed with the shared predicate whenever the server opened the check-out gate
        // without a check-in stamp (a missed morning): the action bar offered a live "Presensi
        // pulang" while the card underneath it said "Belum ada jadwal presensi".
        val isCheckOutMode = state.isCheckOutMode
        val outsideZoneTone = if (role.outsideZoneIsRoutine) ArcTone.INFO else ArcTone.WARNING

        // Location trouble outranks everything: none of the states below can be acted on without a
        // trustworthy fix, so saying anything else first would be misleading.
        val verdict: Verdict = when {
            state.isMockLocationDetected ->
                Verdict("Lokasi palsu terdeteksi", null, null, ArcTone.ERROR, live = false)

            state.locationState == LocationFetchState.Error ->
                Verdict("Lokasi bermasalah", null, null, ArcTone.ERROR, live = false)

            state.locationState != LocationFetchState.Success ->
                Verdict("Menentukan lokasi", null, null, ArcTone.INFO, live = true)

            state.hasClockedOut -> Verdict(
                headline = "Presensi hari ini selesai",
                metric = elapsedSeconds?.asDurationText(),
                caption = "di sekolah",
                tone = ArcTone.NEUTRAL,
                live = false
            )

            // Leaving from outside the zone cannot be done at all (CR-611) — a departure takes no
            // reason, so the fence is the whole rule. The card names the position rather than a flat
            // "ready" the reader would then be stopped on, and the action bar underneath carries the
            // part about coming back inside. Warning tone even for GTK: unlike an arrival on dinas
            // luar, this one is not a routine path but a blocked one.
            isCheckOutMode && slot?.state == SlotState.CHECK_OUT && !state.isUserInsideZone -> Verdict(
                headline = if (role.outsideZoneIsRoutine) "Di luar area sekolah" else "Kamu di luar area sekolah",
                metric = elapsedSeconds?.asDurationText(),
                caption = elapsedSeconds?.let { "di sekolah" },
                tone = ArcTone.WARNING,
                live = true
            )

            isCheckOutMode && slot?.state == SlotState.CHECK_OUT -> Verdict(
                headline = "Siap presensi ${role.checkOutNoun}",
                metric = elapsedSeconds?.asDurationText(),
                caption = "di sekolah",
                tone = ArcTone.SUCCESS,
                live = true
            )

            isCheckOutMode -> Verdict(
                headline = "Belum waktu ${role.checkOutNoun}",
                metric = elapsedSeconds?.asDurationText(),
                caption = "di sekolah",
                tone = ArcTone.NEUTRAL,
                live = true
            )

            slot?.state == SlotState.CHECK_IN && !state.isUserInsideZone -> Verdict(
                headline = if (role.outsideZoneIsRoutine) "Di luar area sekolah" else "Kamu di luar area sekolah",
                metric = remainingSeconds?.asCountdownText(),
                caption = remainingSeconds?.let { "sisa waktu masuk" },
                tone = outsideZoneTone,
                live = true
            )

            slot?.state == SlotState.CHECK_IN && pendingLateSeconds != null -> Verdict(
                headline = "Kamu terlambat",
                metric = pendingLateSeconds.asDurationText(),
                caption = "dari jam masuk",
                tone = ArcTone.WARNING,
                live = true
            )

            slot?.state == SlotState.CHECK_IN -> Verdict(
                headline = "Siap presensi masuk",
                metric = remainingSeconds?.asCountdownText(),
                caption = remainingSeconds?.let { "sisa waktu masuk" },
                tone = ArcTone.SUCCESS,
                live = true
            )

            slot?.state == SlotState.NOT_OPEN -> Verdict(
                headline = "Presensi belum dibuka",
                metric = window?.checkInOpenAt,
                caption = window?.checkInOpenAt?.let { "jam dibuka" },
                tone = ArcTone.NEUTRAL,
                live = false
            )

            slot?.state == SlotState.CLOSED -> Verdict(
                headline = "Presensi masuk terlewat",
                metric = null,
                caption = null,
                tone = ArcTone.ERROR,
                live = false
            )

            slot?.state == SlotState.DONE -> Verdict(
                headline = "Presensi hari ini selesai",
                metric = elapsedSeconds?.asDurationText(),
                caption = "di sekolah",
                tone = ArcTone.NEUTRAL,
                live = false
            )

            else -> Verdict(
                headline = "Belum ada jadwal presensi",
                metric = null,
                caption = null,
                tone = ArcTone.NEUTRAL,
                live = false
            )
        }

        return DayArcState(
            headline = verdict.headline,
            metric = verdict.metric,
            metricCaption = verdict.caption,
            tone = verdict.tone,
            progress = progress,
            // A live label on a day with no span would animate a marker that has nowhere to travel,
            // so liveness genuinely needs both — it isn't enough for the comment to say so.
            isLive = verdict.live && span != null,
            gates = gates,
            hasSpan = span != null
        )
    }

    private data class Verdict(
        val headline: String,
        val metric: String?,
        val caption: String?,
        val tone: ArcTone,
        val live: Boolean
    )

    // ---- geometry -----------------------------------------------------------

    /** The arc's full extent in seconds-of-day, or null when the server didn't send a usable pair. */
    private fun spanOf(window: SlotWindow?): IntRange? {
        val start = window?.checkInOpenAt?.toSecondOfDay() ?: return null
        val end = window.checkOutCloseAt?.toSecondOfDay()
            ?: window.endAt?.toSecondOfDay()
            ?: window.checkInCloseAt?.toSecondOfDay()
            ?: return null
        return if (end > start) start..end else null
    }

    private fun IntRange?.fractionAt(secondOfDay: Int): Float {
        if (this == null || secondOfDay < 0) return 0f
        return ((secondOfDay - first).toFloat() / (last - first)).coerceIn(0f, 1f)
    }

    private fun buildGates(
        state: AttendanceUiState,
        window: SlotWindow?,
        span: IntRange?
    ): List<DayArcGate> {
        val slot = state.activeSlot

        // A node sits where the punch actually happened once there is one, and at the scheduled
        // moment until then — so a gate cleared early visibly sits early on the arc.
        val checkInPosition = span.fractionAt(
            state.clockInTime?.toSecondOfDay()
                ?: window?.startAt?.toSecondOfDay()
                ?: window?.checkInOpenAt?.toSecondOfDay()
                ?: -1
        )
        val checkIn = DayArcGate(
            label = "masuk",
            window = rangeText(window?.checkInOpenAt, window?.checkInCloseAt),
            stampedAt = state.clockInTime,
            position = checkInPosition,
            status = when {
                state.hasClockedIn -> GateStatus.PASSED
                slot?.state == SlotState.CHECK_IN -> GateStatus.ACTIVE
                slot?.state == SlotState.CLOSED || slot?.state == SlotState.DONE -> GateStatus.MISSED
                // The server already moved on to the check-out gate and nothing was stamped here —
                // the morning is gone, not still ahead of the reader.
                slot?.state == SlotState.CHECK_OUT -> GateStatus.MISSED
                state.hasClockedOut -> GateStatus.MISSED
                else -> GateStatus.PENDING
            }
        )

        // Some slots are check-in only — offering an empty second gate would imply an obligation
        // the server never asked for.
        if (slot?.requiresCheckOut == false) return listOf(checkIn)

        val checkOutPosition = span.fractionAt(
            state.clockOutTime?.toSecondOfDay()
                ?: window?.endAt?.toSecondOfDay()
                ?: window?.checkOutCloseAt?.toSecondOfDay()
                ?: -1
        )
        val checkOut = DayArcGate(
            label = state.role.checkOutNoun,
            window = rangeText(window?.checkOutOpenAt, window?.checkOutCloseAt),
            stampedAt = state.clockOutTime,
            position = checkOutPosition,
            status = when {
                state.hasClockedOut -> GateStatus.PASSED
                slot?.state == SlotState.CHECK_OUT -> GateStatus.ACTIVE
                slot?.state == SlotState.CLOSED -> GateStatus.MISSED
                else -> GateStatus.PENDING
            }
        )

        return listOf(checkIn, checkOut)
    }

    private fun rangeText(from: String?, to: String?): String? = when {
        from != null && to != null -> "$from–$to"
        from != null -> from
        to != null -> "s.d. $to"
        else -> null
    }
}

// ---- formatting -------------------------------------------------------------

/** Parses the server's "HH:mm" window times. Returns null on anything unexpected rather than guessing. */
internal fun String.toSecondOfDay(): Int? {
    val parts = split(':')
    if (parts.size < 2) return null
    val hour = parts[0].trim().toIntOrNull() ?: return null
    val minute = parts[1].trim().toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 3600 + minute * 60
}

/**
 * A span someone has already spent: "8j 21m", or "45 mnt" under an hour. Minute resolution —
 * seconds would flicker without telling anyone anything.
 */
internal fun Int.asDurationText(): String {
    val totalMinutes = this / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}j ${minutes}m" else "$totalMinutes mnt"
}

/**
 * A span someone is waiting out: "04:32" mm:ss under the hour, because that's the stretch where the
 * seconds are the point, then "1j 05m" above it where they aren't.
 */
internal fun Int.asCountdownText(): String {
    val hours = this / 3600
    if (hours > 0) return "${hours}j ${(this % 3600) / 60}m"
    val minutes = this / 60
    val seconds = this % 60
    return "%02d:%02d".format(minutes, seconds)
}
