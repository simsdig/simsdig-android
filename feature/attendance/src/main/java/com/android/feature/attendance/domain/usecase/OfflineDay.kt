package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import java.time.ZonedDateTime

object OfflineDay {

    fun config(
        saved: AttendanceConfig,
        week: AttendanceWeek,
        now: ZonedDateTime,
        queuedCheckInMinute: Int? = null,
        hasQueuedCheckOut: Boolean = false
    ): AttendanceConfig {
        val holiday = week.holidayOn(now.toLocalDate())
        val schedules = week.schedulesOn(now.dayOfWeek)
        val groupId = week.groupId
        if (holiday != null || schedules.isEmpty() || groupId == null) {
            return saved.copy(holiday = holiday, slots = emptyList())
        }

        val nowMinute = now.toLocalTime().let { it.hour * 60 + it.minute }
        val inForce = scheduleForNow(schedules, queuedCheckInMinute, nowMinute)
        val known = saved.slots.firstOrNull { it.groupId == groupId || it.slotId == groupId }
        val slot = AttendanceSlot(
            slotId = groupId,
            code = known?.code ?: groupId,
            label = known?.label ?: week.groupName ?: groupId,
            kind = SlotKind.DAILY,
            requiresCheckOut = inForce.requiresCheckOut,
            requiresGeofence = inForce.requiresGeofence,
            photoPolicy = inForce.photoPolicy,
            window = inForce.window,
            state = stateOf(
                schedule = inForce,
                checkedIn = queuedCheckInMinute != null,
                checkedOut = hasQueuedCheckOut,
                nowMinute = nowMinute,
                allowCheckOutWithoutCheckIn = saved.allowCheckOutWithoutCheckIn
            ),
            outcome = null,
            checkInAt = null,
            checkOutAt = null,
            groupId = groupId,
            scheduleId = inForce.scheduleId,
            schedules = schedules
        )
        return saved.copy(holiday = null, slots = listOf(slot))
    }

    internal fun scheduleForNow(
        schedules: List<AttendanceSchedule>,
        firstTapMinute: Int?,
        nowMinute: Int
    ): AttendanceSchedule {
        firstTapMinute?.let { minute -> scheduleAt(schedules, minute)?.let { return it } }
        return scheduleAt(schedules, nowMinute)
            ?: schedules.firstOrNull { (it.window.checkInOpenAt.minutes() ?: Int.MIN_VALUE) > nowMinute }
            ?: schedules.last()
    }

    private fun scheduleAt(schedules: List<AttendanceSchedule>, minute: Int): AttendanceSchedule? =
        schedules.firstOrNull { schedule ->
            val opens = schedule.window.checkInOpenAt.minutes() ?: return@firstOrNull false
            val closes = closingMinute(schedule) ?: return@firstOrNull false
            minute in opens..closes
        }

    private fun closingMinute(schedule: AttendanceSchedule): Int? =
        dayEnd(schedule.requiresCheckOut, schedule.window)?.time.minutes()

    /** The window whose close ends the day ([isCheckOut] says which), as `HH:mm`. */
    data class DayEnd(val time: String, val isCheckOut: Boolean)

    /** The day ends when its last window closes (KB SG-A-12 rule 23), which is also when a queued tap stops counting. */
    fun dayEnd(requiresCheckOut: Boolean, window: SlotWindow): DayEnd? {
        if (requiresCheckOut) window.checkOutCloseAt?.let { return DayEnd(it, isCheckOut = true) }
        return window.checkInCloseAt?.let { DayEnd(it, isCheckOut = false) }
    }

    // Mirrors Core's resolveSlotState; must stay in step with it, as offline nobody can ask the server.
    internal fun stateOf(
        schedule: AttendanceSchedule,
        checkedIn: Boolean,
        checkedOut: Boolean,
        nowMinute: Int,
        allowCheckOutWithoutCheckIn: Boolean
    ): SlotState {
        val window = schedule.window
        if (checkedIn && (checkedOut || !schedule.requiresCheckOut)) return SlotState.DONE
        if (checkedOut && allowCheckOutWithoutCheckIn) return SlotState.DONE

        val checkInOpens = window.checkInOpenAt.minutes()
        val checkInCloses = window.checkInCloseAt.minutes()
        val missedCheckIn = !checkedIn && checkInCloses != null && nowMinute > checkInCloses
        if (checkedIn || (allowCheckOutWithoutCheckIn && schedule.requiresCheckOut && missedCheckIn)) {
            val opens = window.checkOutOpenAt.minutes()
            val closes = window.checkOutCloseAt.minutes()
            if (opens != null && nowMinute < opens) return SlotState.NOT_OPEN
            if (closes != null && nowMinute > closes) return SlotState.CLOSED
            return SlotState.CHECK_OUT
        }

        if (checkInOpens != null && nowMinute < checkInOpens) return SlotState.NOT_OPEN
        if (checkInCloses != null && nowMinute > checkInCloses) return SlotState.CLOSED
        return SlotState.CHECK_IN
    }

    internal fun minutesOf(time: String?): Int? = time.minutes()

    private fun String?.minutes(): Int? {
        val parts = this?.split(':')?.takeIf { it.size == 2 } ?: return null
        val hours = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val minutes = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return hours * 60 + minutes
    }
}
