package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.push.PushNotificationPresenter
import com.android.feature.attendance.domain.usecase.PeriodicPeriod
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Today's periodic tap, as the attendance screen last read it: which school day, in which zone, cut
 * into which periods, and for which group. Everything the reminder needs to run with the app closed.
 */
data class PeriodicReminderPlan(
    val date: LocalDate,
    val zoneId: ZoneId,
    val schedule: PeriodicTapSchedule,
    val groupId: String,
    /** The account the plan was made for. A reminder that finds anyone else signed in stays silent. */
    val userId: String,
    /** Server time minus device time when the plan was made, so "now" here is the school's now. */
    val serverOffsetMillis: Long
) {
    fun now(): ZonedDateTime =
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(System.currentTimeMillis() + serverOffsetMillis), zoneId)

    fun toData(): Data = workDataOf(
        KEY_DATE to date.toString(),
        KEY_ZONE to zoneId.id,
        KEY_START to schedule.startMinute,
        KEY_END to schedule.endMinute,
        KEY_INTERVAL to schedule.intervalMinutes,
        KEY_GROUP to groupId,
        KEY_USER to userId,
        KEY_OFFSET to serverOffsetMillis
    )

    companion object {
        private const val KEY_DATE = "date"
        private const val KEY_ZONE = "zone"
        private const val KEY_START = "start"
        private const val KEY_END = "end"
        private const val KEY_INTERVAL = "interval"
        private const val KEY_GROUP = "group"
        private const val KEY_USER = "user"
        private const val KEY_OFFSET = "offset"

        fun from(data: Data): PeriodicReminderPlan? = runCatching {
            val interval = data.getInt(KEY_INTERVAL, 0).takeIf { it > 0 } ?: return null
            PeriodicReminderPlan(
                date = LocalDate.parse(data.getString(KEY_DATE) ?: return null),
                zoneId = ZoneId.of(data.getString(KEY_ZONE) ?: return null),
                schedule = PeriodicTapSchedule(
                    startMinute = data.getInt(KEY_START, 0),
                    endMinute = data.getInt(KEY_END, 0),
                    intervalMinutes = interval
                ),
                groupId = data.getString(KEY_GROUP) ?: return null,
                userId = data.getString(KEY_USER) ?: return null,
                serverOffsetMillis = data.getLong(KEY_OFFSET, 0L)
            )
        }.getOrNull()
    }
}

/**
 * Asks for the periodic tap while the school day runs (KB SG-A-12 rules 17 and 90), even with the app
 * closed: one reminder at the start of every period, each run scheduling the next.
 *
 * Planned from the day's config whenever the attendance screen loads it, since the interval exists
 * nowhere else on the device; a day the screen is never opened gets no reminder, which is also a day
 * nobody checked in. A new plan replaces the old one, and a schedule that asks for no periodic tap
 * cancels it.
 */
class AttendancePeriodicReminderScheduler(private val context: Context) {

    /** Schedules the reminder for the first period that starts after now, or clears it when none is left. */
    fun schedule(plan: PeriodicReminderPlan) {
        val now = plan.now()
        if (now.toLocalDate() != plan.date) {
            cancel()
            return
        }
        val next = plan.schedule.nextPeriodAfter(now.toLocalTime().toSecondOfDay() / 60)
        if (next == null) {
            cancel()
            return
        }
        val at = plan.date.atStartOfDay(plan.zoneId).plusMinutes(next.startMinute.toLong())
        val delayMillis = Duration.between(now, at).toMillis().coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<AttendancePeriodicReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(plan.toData())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    private companion object {
        const val UNIQUE_WORK_NAME = "attendance_periodic_tap_reminder"
    }
}

/**
 * Posts the reminder for the period it fires in, then plans the next one.
 *
 * Posted as an [PushNotificationType.ATTENDANCE_PUNCH_REMINDER] through the same presenter a Core push
 * takes, so it looks like the server's punch reminder and a tap on it opens the attendance screen the
 * same way. A run that fires on another day, or after the school day ended, posts nothing — WorkManager
 * may hold a delayed run back well past its time while the phone dozes. Nor does one that finds
 * another account signed in, or none: the chain is device-wide and a sign-out does not reach it, so
 * it ends itself here instead of reminding the next person of somebody else's group.
 */
class AttendancePeriodicReminderWorker(
    context: Context,
    params: WorkerParameters,
    private val presenter: PushNotificationPresenter,
    private val scheduler: AttendancePeriodicReminderScheduler,
    private val currentUserId: suspend () -> String?
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val plan = PeriodicReminderPlan.from(inputData) ?: return Result.success()
        val now = plan.now()
        if (now.toLocalDate() != plan.date) return Result.success()
        if (currentUserId() != plan.userId) return Result.success()

        val period = plan.schedule.periodAt(now.toLocalTime().toSecondOfDay() / 60) ?: return Result.success()
        presenter.show(reminderFor(plan, period))
        scheduler.schedule(plan)
        return Result.success()
    }

    private fun reminderFor(plan: PeriodicReminderPlan, period: PeriodicPeriod): PushMessage {
        val range = "${PeriodicTapSchedule.formatMinutes(period.startMinute)}–" +
            PeriodicTapSchedule.formatMinutes(period.endMinute)
        return PushMessage(
            // One row per period, so the next reminder replaces nothing and is not replaced.
            notificationId = "attendance-periodic:${plan.date}:${period.index}",
            type = PushNotificationType.ATTENDANCE_PUNCH_REMINDER,
            entityId = plan.groupId,
            title = "Waktunya tap berkala",
            body = "Lakukan tap berkala untuk periode $range (${period.index + 1} dari ${period.count})."
        )
    }
}
