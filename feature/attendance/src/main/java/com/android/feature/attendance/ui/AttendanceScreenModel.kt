package com.android.feature.attendance.ui

import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import com.android.feature.attendance.ui.components.MapPoint
import com.android.feature.attendance.ui.components.MarkerStyle
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.components.TimeTone
import com.android.feature.attendance.ui.components.TimelineRowUi

/**
 * What the Presensi screen draws, decided in one place from [AttendanceUiState] — so which of the
 * design's states is on screen is a pure function a test can pin, rather than a chain of `if`s
 * spread through the composables.
 */
data class AttendanceScreenModel(
    val dateLabel: String,
    val body: AttendanceBody,
    /** The reader's last fix, the dot on the map. */
    val position: MapPoint?,
    /** Where the map sits before there is a fix: the school's first zone. */
    val mapFallback: MapPoint?,
    /** The school's zones, each outlined on the map as the area a punch has to be made in. */
    val zones: List<List<MapPoint>> = emptyList(),
    /** Whether the Jadwal action has anything to list: today's slot, or a weekday of the saved week. */
    val hasSchedule: Boolean = true
)

sealed interface AttendanceBody {
    /** Figma "Loading": the skeleton. Also what sits under the "Gagal memuat" dialog. */
    data object Loading : AttendanceBody

    /** The punch flow: the normal states, and every exception that still has a gate to show. */
    data class Punch(
        val timeline: List<TimelineRowUi>,
        val periodic: PeriodicCardUi?,
        val showNote: Boolean,
        val action: ActionUi
    ) : AttendanceBody

    /** Figma "Holiday": a day that owes nothing, named. Also a day with no schedule at all. */
    data class DayOff(val title: String, val subtitle: String) : AttendanceBody

    /** Figma "Leave" and "Leave (from letter)": a status somebody declared for today. */
    data class Leave(val leave: LeaveUi) : AttendanceBody
}

/** Figma "Card / Periodic": the periodic tap, and when the next one is owed. */
data class PeriodicCardUi(val subtitle: String)

/** What the main button does. */
enum class ActionIntent { CHECK_IN, CHECK_OUT, PERIODIC_TAP, REPORT_ABSENCE, RETRY_LOCATION, REQUEST_LOCATION, NONE }

/**
 * The button under the cards and the footnote under the group (Figma "Not open yet"). [isReport] is
 * the orange "Tidak Bisa Hadir" of Figma "Outside zone", standing in for the punch; [offersReport] is
 * the grey "Tidak Bisa Hadir" under a punch button, for a day the reader cannot come in for whatever
 * the window or the zone (iOS `offersReportAsSecondary`).
 */
data class ActionUi(
    val label: String,
    val intent: ActionIntent,
    val enabled: Boolean,
    val helper: String? = null,
    val isReport: Boolean = false,
    val offersReport: Boolean = false
)

/** A status declared for today, as Figma "Card / Leave" lists it. */
data class LeaveUi(
    val status: String,
    val dateRange: String,
    /** Only a status the reader filed carries evidence (Izin, Sakit, …): a photo, or a PDF. */
    val photo: Any? = null,
    /** The evidence is a document, drawn as the PDF glyph rather than as a picture. */
    val isPdf: Boolean = false,
    val note: String? = null,
    /** The letter behind a Dinas Luar or Dispensasi the school approved. */
    val letterNumber: String? = null,
    /** Only the reader's own filing, and only while today has not passed, may be withdrawn. */
    val canCancel: Boolean = false,
    val isCancelling: Boolean = false
)

/** A punch tapped offline, still in the queue, as the timeline shows it. */
data class QueuedPunchUi(
    /** "HH.mm", in the school's timezone. */
    val time: String,
    val note: String?,
    val photoPath: String?
)

internal object AttendancePresenter {

    /** Fewer than three points enclose nothing, so there is no area to outline. */
    private const val MIN_ZONE_POINTS = 3

    /** The Figma "Offline (queued)" footnote: the punch is on the phone and goes on its own. */
    private const val QUEUED_HELPER = "Presensi tersimpan di perangkat dan akan dikirim saat koneksi kembali."

    fun present(state: AttendanceUiState): AttendanceScreenModel = AttendanceScreenModel(
        dateLabel = state.currentDate,
        body = body(state),
        position = if (state.latitude != null && state.longitude != null) {
            MapPoint(state.latitude, state.longitude)
        } else {
            null
        },
        mapFallback = state.config?.zones?.firstOrNull()?.points?.takeIf { it.isNotEmpty() }?.let { points ->
            MapPoint(points.map { it.lat }.average(), points.map { it.lng }.average())
        },
        zones = state.config?.zones.orEmpty()
            .filter { it.points.size >= MIN_ZONE_POINTS }
            .map { zone -> zone.points.map { MapPoint(it.lat, it.lng) } },
        hasSchedule = state.activeSlot != null || state.week?.days.orEmpty().any { it.schedules.isNotEmpty() }
    )

    private fun body(state: AttendanceUiState): AttendanceBody {
        if (state.isInitialLoading || state.config == null) return AttendanceBody.Loading
        val holiday = state.holiday
        if (state.isHolidayWithoutObligation && holiday != null) {
            return AttendanceBody.DayOff(title = "Libur", subtitle = holiday.title)
        }
        if (state.hasNoObligationToday) {
            return AttendanceBody.DayOff(title = "Tidak ada presensi", subtitle = "Tidak ada jadwal presensi hari ini.")
        }
        state.leave?.let { leave ->
            if (state.todayRecord?.outcome?.isDeclared == true) return AttendanceBody.Leave(leave)
        }
        return AttendanceBody.Punch(
            timeline = timeline(state),
            periodic = periodicCard(state),
            showNote = canPunch(state),
            action = action(state)
        )
    }

    // ---- Timeline ------------------------------------------------------------------------

    private fun timeline(state: AttendanceUiState): List<TimelineRowUi> {
        val slot = state.activeSlot
        val queuedIn = state.queuedCheckIn
        val queuedOut = state.queuedCheckOut
        val record = state.todayRecord
        val hasArrival = state.hasClockedIn || queuedIn != null
        val hasDeparture = state.hasClockedOut || queuedOut != null
        // The arrival is past once the day has moved on to the departure without one (Figma
        // "Missed check-in"): its marker greys out even though no time was recorded.
        val arrivalPast = hasArrival || slot?.state == SlotState.CHECK_OUT || slot?.state == SlotState.DONE ||
            (slot?.state == SlotState.CLOSED && state.hasEnteredClockOutPeriod) || state.isDepartureWithoutArrival

        val masuk = TimelineRowUi(
            label = "Masuk",
            marker = if (arrivalPast) MarkerStyle.DONE else MarkerStyle.ACTIVE,
            time = state.clockInTime?.asDisplayTime() ?: queuedIn?.time ?: TimelineRowUi.EMPTY_TIME,
            timeTone = when {
                state.clockInTime != null -> TimeTone.RECORDED
                queuedIn != null -> TimeTone.QUEUED
                else -> TimeTone.EMPTY
            },
            flag = record?.takeIf { it.isLate && it.lateMinutes > 0 }?.let { "Terlambat ${durationLabel(it.lateMinutes)}" },
            note = state.checkInEvidence?.note?.takeIf { it.isNotBlank() } ?: queuedIn?.note?.takeIf { it.isNotBlank() },
            photo = state.checkInEvidence?.photoFilePath ?: queuedIn?.photoPath
        )
        if (slot != null && !slot.requiresCheckOut) return listOf(masuk)

        val earlyLeave = record?.takeIf { it.isEarlyLeave && it.earlyLeaveMinutes > 0 && state.hasClockedOut }
        val pulang = TimelineRowUi(
            label = "Pulang",
            marker = when {
                hasDeparture -> MarkerStyle.DONE
                arrivalPast -> MarkerStyle.ACTIVE
                else -> MarkerStyle.PENDING
            },
            time = state.clockOutTime?.asDisplayTime() ?: queuedOut?.time ?: TimelineRowUi.EMPTY_TIME,
            timeTone = when {
                earlyLeave != null -> TimeTone.FLAGGED
                state.clockOutTime != null -> TimeTone.RECORDED
                queuedOut != null -> TimeTone.QUEUED
                else -> TimeTone.EMPTY
            },
            flag = earlyLeave?.let { "Pulang cepat ${durationLabel(it.earlyLeaveMinutes)}" },
            note = state.checkOutEvidence?.note?.takeIf { it.isNotBlank() } ?: queuedOut?.note?.takeIf { it.isNotBlank() },
            photo = state.checkOutEvidence?.photoFilePath ?: queuedOut?.photoPath
        )
        return listOf(masuk, pulang)
    }

    private fun periodicCard(state: AttendanceUiState): PeriodicCardUi? {
        val schedule = state.periodicSchedule ?: return null
        if (!state.hasClockedIn || state.hasClockedOut) return null
        if (state.todayRecord?.outcome?.isDeclared == true) return null
        val minute = state.nowSecondOfDay.takeIf { it >= 0 }?.div(60) ?: return null
        val next = schedule.nextPeriodAfter(minute)
        // The button already says when a tap is owed now; the card says when the next one will be.
        val subtitle = when {
            next != null -> "berikutnya ${PeriodicTapSchedule.formatMinutes(next.startMinute)}"
            state.periodicMet != null && state.periodicRequired != null ->
                "${state.periodicMet} dari ${state.periodicRequired} tercatat"
            else -> "selesai untuk hari ini"
        }
        return PeriodicCardUi(subtitle)
    }

    // ---- The button ----------------------------------------------------------------------

    /**
     * A gate is open now, so the note has a punch to go with (iOS `AttendanceModel.canPunch`). A day
     * waiting for its window, closed or done has nothing to send a note with.
     */
    private fun canPunch(state: AttendanceUiState): Boolean {
        if (state.isDayComplete || state.queuedCheckOut != null) return false
        val slotState = state.activeSlot?.state
        return slotState == SlotState.CHECK_IN || slotState == SlotState.CHECK_OUT
    }

    private fun action(state: AttendanceUiState): ActionUi {
        val slot = state.activeSlot
        // A departure waiting in the offline queue settles the day as much as a sent one: offering
        // Pulang again would write a second event once both arrive (iOS `displayState`).
        if (state.isDayComplete || state.queuedCheckOut != null) {
            return ActionUi(
                label = "Selesai",
                intent = ActionIntent.NONE,
                enabled = false,
                helper = QUEUED_HELPER.takeIf { state.queuedCheckOut != null }
            )
        }

        val hasArrival = state.hasClockedIn || state.queuedCheckIn != null
        val busy = state.isSubmitting || state.isPeriodicSubmitting
        val arrivalGate = !hasArrival && slot?.state != SlotState.CHECK_OUT && !state.isDepartureWithoutArrival
        val gateLabel = if (arrivalGate) "Masuk" else "Pulang"
        val gateIntent = if (arrivalGate) ActionIntent.CHECK_IN else ActionIntent.CHECK_OUT
        // Whether the report can be filed at all: a check-in, sent or queued, settles today as Hadir.
        val offersReport = state.canReportAbsence && state.holiday == null && slot != null && !hasArrival

        if (state.isLocationPermissionMissing) {
            return ActionUi(
                label = gateLabel,
                intent = ActionIntent.REQUEST_LOCATION,
                enabled = true,
                helper = "Presensi butuh akses lokasi.",
                offersReport = offersReport
            )
        }
        if (state.locationState == LocationFetchState.Error && !state.isMockLocationDetected) {
            return ActionUi(
                label = "Muat ulang lokasi",
                intent = ActionIntent.RETRY_LOCATION,
                enabled = true,
                helper = state.locationErrorMessage,
                offersReport = offersReport
            )
        }

        // Someone outside every zone with a check-in due is offered the one thing they can do (Figma
        // "Outside zone"): file Izin, Sakit, Dinas Luar or Cuti instead. A plain punch from there is
        // refused outright, so it is not offered beside it.
        val knowsPosition = state.locationState == LocationFetchState.Success
        if (offersReport && knowsPosition && !state.isUserInsideZone && arrivalGate && slot?.state == SlotState.CHECK_IN) {
            return ActionUi(
                label = "Tidak Bisa Hadir",
                intent = ActionIntent.REPORT_ABSENCE,
                enabled = !busy,
                helper = "Kamu di luar area sekolah. Laporkan kalau tidak bisa hadir hari ini.",
                isReport = true
            )
        }

        val periodicDue = state.currentPeriod != null && !state.isCurrentPeriodTapped && state.hasClockedIn &&
            slot?.state != SlotState.CHECK_OUT
        if (periodicDue) {
            return ActionUi("Konfirmasi Hadir", ActionIntent.PERIODIC_TAP, enabled = !busy && knowsPosition)
        }

        val window = slot?.window
        val gate = when (slot?.state) {
            SlotState.CHECK_IN, SlotState.CHECK_OUT -> {
                // The window open now is the other gate's: an arrival already made while the
                // check-in window still runs (Figma "Between windows").
                val open = (slot.state == SlotState.CHECK_IN) == arrivalGate
                when {
                    !open -> ActionUi(gateLabel, gateIntent, enabled = false, helper = opensAt(arrivalGate, window?.checkOutOpenAt))
                    !knowsPosition -> ActionUi(gateLabel, gateIntent, enabled = false, helper = "Mencari lokasi…")
                    !state.isUserInsideZone -> ActionUi(
                        gateLabel,
                        gateIntent,
                        enabled = false,
                        helper = "Presensi ini hanya bisa dilakukan di area sekolah."
                    )
                    state.queuedCheckIn != null -> ActionUi(gateLabel, gateIntent, enabled = !busy, helper = QUEUED_HELPER)
                    // A departure with no arrival behind it goes through, but the day keeps no arrival
                    // time, and the reader should know that before tapping.
                    !arrivalGate && !state.hasClockedIn -> ActionUi(
                        gateLabel,
                        gateIntent,
                        enabled = !busy,
                        helper = "Kamu belum melakukan presensi masuk hari ini. Kepulangan tetap tercatat, " +
                            "tetapi hari ini tersimpan tanpa jam masuk."
                    )
                    else -> ActionUi(gateLabel, gateIntent, enabled = !busy)
                }
            }
            SlotState.NOT_OPEN -> ActionUi(
                gateLabel,
                gateIntent,
                enabled = false,
                helper = opensAt(arrivalGate, if (arrivalGate) window?.checkInOpenAt else window?.checkOutOpenAt)
            )
            SlotState.CLOSED -> ActionUi(gateLabel, gateIntent, enabled = false, helper = "Waktu presensi sudah lewat.")
            SlotState.DONE, null -> return ActionUi("Selesai", ActionIntent.NONE, enabled = false)
        }
        return gate.copy(offersReport = offersReport)
    }

    private fun opensAt(arrival: Boolean, time: String?): String? =
        time?.let { "Presensi ${if (arrival) "masuk" else "pulang"} dibuka pukul ${it.asDisplayTime()}." }

    // ---- Wording shared with the other screens -------------------------------------------

    /** "HH:mm" as the design writes a time, "HH.mm". */
    fun String.asDisplayTime(): String = replace(':', '.')

    /** "32 menit", "1 jam 51 menit", "2 jam". */
    fun durationLabel(minutes: Int): String {
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours == 0 -> "$rest menit"
            rest == 0 -> "$hours jam"
            else -> "$hours jam $rest menit"
        }
    }
}

/**
 * The Figma "Status badge" tone of a day's status: Hadir is success, Sakit warning, Alfa error, the
 * statuses somebody declared info, and a day still running neutral.
 */
fun AttendanceOutcome.badge(): StatusBadgeUi = StatusBadgeUi(
    label = label,
    tone = when (this) {
        AttendanceOutcome.PRESENT -> StatusTone.SUCCESS
        AttendanceOutcome.SICK -> StatusTone.WARNING
        AttendanceOutcome.ABSENT -> StatusTone.ERROR
        AttendanceOutcome.EXCUSED, AttendanceOutcome.OFFICIAL_DUTY,
        AttendanceOutcome.LEAVE, AttendanceOutcome.DISPENSATION -> StatusTone.INFO
        AttendanceOutcome.PENDING -> StatusTone.NEUTRAL
    }
)
