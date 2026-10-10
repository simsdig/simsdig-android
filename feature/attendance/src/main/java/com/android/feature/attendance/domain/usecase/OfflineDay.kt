package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceConfig
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceWeek
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import java.time.ZonedDateTime

/**
 * Today as Presensi draws it offline when the saved `/me/config` answer is from another day (KB
 * SG-A-12 rules 99, 100 and 103): the saved week says which windows today's weekday has, and the saved
 * holidays whether today is off.
 *
 * Everything else — the zones, what may be filed, the clock the answer arrived on — is the saved
 * config's, since none of it changes with the day. The day's slot is built the way `/me/config`
 * builds it (Core `attendanceSelfService.getConfig`): no slot on a holiday or a weekday with no
 * schedule, otherwise the group's slot on the schedule in force.
 *
 * The slot's `state` is the one piece `/me/config` decides on the server. Offline nobody can ask, so
 * it is worked out here with the server's own rules ([stateOf] mirrors Core's `resolveSlotState`,
 * [scheduleForNow] its namesake), from the windows and the punches still waiting in the queue. It
 * only decides which button the screen offers: a punch tapped from it is queued, replayed with the
 * time it was tapped, and judged by the server (KB SG-A-12 rules 85 and 86).
 */
object OfflineDay {

    /**
     * @param saved the last `/me/config` answer, of another day.
     * @param week the last `/me/schedule` answer.
     * @param now this moment in the school's time zone — the saved config's (KB SG-A-12 rule 73).
     * @param queuedCheckInMinute the minute of day today's queued check-in was tapped, or null.
     * @param hasQueuedCheckOut whether today's check-out is queued too.
     */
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
        // The slot the saved answer had for this group keeps its code and label; a group that changed
        // since is named as the server names it.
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

    /**
     * The schedule the screen shows now: the one the first tap fell in, else the one whose range
     * holds the minute, else the next to open, else the last of the day — Core's `scheduleForNow`.
     */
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

    /** The schedule whose punch range holds [minute]: check-in open to its closing minute, both included. */
    private fun scheduleAt(schedules: List<AttendanceSchedule>, minute: Int): AttendanceSchedule? =
        schedules.firstOrNull { schedule ->
            val opens = schedule.window.checkInOpenAt.minutes() ?: return@firstOrNull false
            val closes = closingMinute(schedule) ?: return@firstOrNull false
            minute in opens..closes
        }

    /** The check-out close when a check-out is owed, else the check-in close (Core `closingMinutes`). */
    private fun closingMinute(schedule: AttendanceSchedule): Int? {
        val window = schedule.window
        return if (schedule.requiresCheckOut) {
            window.checkOutCloseAt.minutes() ?: window.checkInCloseAt.minutes()
        } else {
            window.checkInCloseAt.minutes()
        }
    }

    /** Core's `resolveSlotState`, on what the phone knows offline. */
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

    /** [time] ("HH:mm") as minutes since midnight, or null when it is missing or does not read as a time. */
    internal fun minutesOf(time: String?): Int? = time.minutes()

    /** "HH:mm" as minutes since midnight, or null when it is missing or does not read as a time. */
    private fun String?.minutes(): Int? {
        val parts = this?.split(':')?.takeIf { it.size == 2 } ?: return null
        val hours = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val minutes = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return hours * 60 + minutes
    }
}
