package com.android.feature.attendance.ui

import com.android.feature.attendance.data.local.AttendanceFailedPunch
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.usecase.OfflineDay
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import com.android.feature.attendance.ui.components.MapPoint
import com.android.feature.attendance.ui.components.MarkerStyle
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.components.TimeTone
import com.android.feature.attendance.ui.components.TimelineRowUi
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AttendanceScreenModel(
    val dateLabel: String,
    val body: AttendanceBody,
    val position: MapPoint?,
    val mapFallback: MapPoint?,
    val zones: List<List<MapPoint>> = emptyList(),
    val hasSchedule: Boolean = true,
    val banner: BannerUi? = null
)

/** Only [StatusTone.INFO] (offline) and [StatusTone.WARNING] (a tap still queued) are drawn. */
data class BannerUi(val tone: StatusTone, val title: String, val body: String)

data class NoticeUi(val title: String, val body: String)

sealed interface AttendanceBody {
    data object Loading : AttendanceBody

    data class Punch(
        val timeline: List<TimelineRowUi>,
        val periodic: PeriodicCardUi?,
        val showNote: Boolean,
        val action: ActionUi
    ) : AttendanceBody

    data class DayOff(val title: String, val subtitle: String) : AttendanceBody

    data class Leave(val leave: LeaveUi) : AttendanceBody
}

data class PeriodicCardUi(val subtitle: String)

enum class ActionIntent { CHECK_IN, CHECK_OUT, PERIODIC_TAP, REPORT_ABSENCE, RETRY_LOCATION, REQUEST_LOCATION, NONE }

data class ActionUi(
    val label: String,
    val intent: ActionIntent,
    val enabled: Boolean,
    val helper: String? = null,
    val isReport: Boolean = false,
    val offersReport: Boolean = false
)

data class LeaveUi(
    val status: String,
    val dateRange: String,
    val photo: Any? = null,
    val isPdf: Boolean = false,
    val note: String? = null,
    val letterNumber: String? = null,
    val canCancel: Boolean = false,
    val isCancelling: Boolean = false
)

data class QueuedPunchUi(
    val time: String,
    val note: String?,
    val photoPath: String?
)

internal object AttendancePresenter {

    private const val MIN_ZONE_POINTS = 3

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
        hasSchedule = state.activeSlot != null || state.week?.days.orEmpty().any { it.schedules.isNotEmpty() },
        banner = banner(state)
    )

    /** A tap still on the phone outranks being offline: it is the one with a deadline (KB SG-A-12 rule 106). */
    private fun banner(state: AttendanceUiState): BannerUi? {
        if (state.isInitialLoading || state.config == null) return null
        val queued = listOfNotNull(
            "masuk".takeIf { state.queuedCheckIn != null },
            "pulang".takeIf { state.queuedCheckOut != null }
        )
        if (queued.isNotEmpty()) {
            val dayEnd = state.activeSlot?.let { OfflineDay.dayEnd(it.requiresCheckOut, it.window) }
            val window = if (dayEnd?.isCheckOut == false) "masuk" else "pulang"
            val endMinute = OfflineDay.minutesOf(dayEnd?.time)
            val hasEnded = endMinute != null && state.nowSecondOfDay >= 0 && state.nowSecondOfDay / 60 > endMinute
            return BannerUi(
                tone = StatusTone.WARNING,
                title = "Presensi ${queued.joinToString(" dan ")} belum terkirim",
                body = when {
                    dayEnd == null ->
                        "Sambungkan internet secepatnya. Presensi yang terkirim setelah hari presensi berakhir tidak bisa tercatat lagi."
                    hasEnded ->
                        "Waktu presensi $window sudah ditutup pukul ${dayEnd.time.asDisplayTime()}, jadi presensi ini " +
                            "kemungkinan tidak tercatat. Presensi tetap dikirim saat koneksi kembali."
                    else ->
                        "Sambungkan internet sebelum pukul ${dayEnd.time.asDisplayTime()}. Setelah waktu presensi " +
                            "$window ditutup, presensi ini tidak bisa tercatat lagi."
                }
            )
        }
        val savedAt = state.savedDataTime ?: return null
        return BannerUi(
            tone = StatusTone.INFO,
            title = "Kamu sedang offline",
            body = "Data dari pembaruan terakhir pukul $savedAt. Presensi tetap bisa dilakukan dan dikirim otomatis " +
                "saat koneksi kembali."
        )
    }

    /** A queued tap the server refused once it reached it (KB SG-A-12 rule 107); there is nothing left to do but read it. */
    fun refusedNotice(failed: AttendanceFailedPunch, timeZone: String): NoticeUi {
        val zone = runCatching { ZoneId.of(timeZone) }.getOrNull() ?: ZoneId.systemDefault()
        val tappedAt = Instant.ofEpochMilli(failed.tappedAtEpochMillis).atZone(zone)
        val kind = if (failed.isCheckIn) "masuk" else "pulang"
        val reason = failed.message?.takeIf { it.isNotBlank() }?.let { " Alasan: ${it.trimEnd('.')}." }.orEmpty()
        return NoticeUi(
            title = "Presensi ${kind.replaceFirstChar { it.uppercase() }} Tidak Tercatat",
            body = "Presensi $kind ${tappedAt.format(NOTICE_DATE)} pukul ${tappedAt.format(NOTICE_TIME)} yang tersimpan " +
                "saat offline ditolak server.$reason"
        )
    }

    private val NOTICE_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("id", "ID"))
    private val NOTICE_TIME = DateTimeFormatter.ofPattern("HH.mm", Locale("id", "ID"))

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

    private fun timeline(state: AttendanceUiState): List<TimelineRowUi> {
        val slot = state.activeSlot
        val queuedIn = state.queuedCheckIn
        val queuedOut = state.queuedCheckOut
        val record = state.todayRecord
        val hasArrival = state.hasClockedIn || queuedIn != null
        val hasDeparture = state.hasClockedOut || queuedOut != null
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
        val subtitle = when {
            next != null -> "berikutnya ${PeriodicTapSchedule.formatMinutes(next.startMinute)}"
            state.periodicMet != null && state.periodicRequired != null ->
                "${state.periodicMet} dari ${state.periodicRequired} tercatat"
            else -> "selesai untuk hari ini"
        }
        return PeriodicCardUi(subtitle)
    }

    private fun canPunch(state: AttendanceUiState): Boolean {
        if (state.isDayComplete || state.queuedCheckOut != null) return false
        val slotState = state.activeSlot?.state
        return slotState == SlotState.CHECK_IN || slotState == SlotState.CHECK_OUT
    }

    private fun action(state: AttendanceUiState): ActionUi {
        val slot = state.activeSlot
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

    fun String.asDisplayTime(): String = replace(':', '.')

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
