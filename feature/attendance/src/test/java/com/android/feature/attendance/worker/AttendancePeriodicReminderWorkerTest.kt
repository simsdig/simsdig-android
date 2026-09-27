package com.android.feature.attendance.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.core.notification.push.PushNotificationPresenter
import com.android.feature.attendance.SERVER_TIME
import com.android.feature.attendance.USER_ID
import com.android.feature.attendance.domain.usecase.PeriodicTapSchedule
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The periodic-tap reminder runs with the app closed, on a device-wide chain a sign-out does not
 * reach — so it checks who is signed in before it says anything.
 */
class AttendancePeriodicReminderWorkerTest {

    private val presenter = mockk<PushNotificationPresenter>(relaxed = true)
    private val scheduler = mockk<AttendancePeriodicReminderScheduler>(relaxed = true)

    @After
    fun tearDown() = unmockkAll()

    /** 09:00 WITA on 31 July, school 07:00 to 16:00 every 30 minutes, planned for [USER_ID]. */
    private val plan = PeriodicReminderPlan(
        date = LocalDate.parse("2026-07-31"),
        zoneId = ZoneId.of("Asia/Makassar"),
        schedule = PeriodicTapSchedule(startMinute = 7 * 60, endMinute = 16 * 60, intervalMinutes = 30),
        groupId = "group-1",
        userId = USER_ID,
        serverOffsetMillis = Instant.parse(SERVER_TIME).toEpochMilli() - System.currentTimeMillis()
    )

    private fun worker(signedIn: String?) = AttendancePeriodicReminderWorker(
        context = mockk<Context>(relaxed = true),
        params = mockk<WorkerParameters>(relaxed = true) { every { inputData } returns plan.toData() },
        presenter = presenter,
        scheduler = scheduler,
        currentUserId = { signedIn }
    )

    @Test
    fun `the account the plan was made for is reminded, and the next period is planned`() = runTest {
        val message = slot<PushMessage>()

        val result = worker(signedIn = USER_ID).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify { presenter.show(capture(message)) }
        assertEquals(PushNotificationType.ATTENDANCE_PUNCH_REMINDER, message.captured.type)
        assertEquals("group-1", message.captured.entityId)
        verify { scheduler.schedule(any()) }
    }

    @Test
    fun `another account signed in is not reminded, and the chain ends`() = runTest {
        worker(signedIn = "user-2").doWork()

        verify(exactly = 0) { presenter.show(any()) }
        verify(exactly = 0) { scheduler.schedule(any()) }
    }

    @Test
    fun `nobody signed in is not reminded either`() = runTest {
        worker(signedIn = null).doWork()

        verify(exactly = 0) { presenter.show(any()) }
        verify(exactly = 0) { scheduler.schedule(any()) }
    }
}
