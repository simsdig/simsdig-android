package com.android.core.notification.push

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import com.android.core.common.assessment.AssessmentSession
import com.android.core.notification.pushMessage
import com.android.core.notification.silenceAndroidLog
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The two guards in front of a foreground push, and nothing beyond them.
 *
 * Everything after those two guards is android.jar stubs — `NotificationCompat.Builder(...).build()`,
 * `PendingIntent.getActivity`, the `NotificationChannel` constructor — and a JVM unit test cannot
 * reach any of it without `mockkConstructor`, which would be pinning MockK rather than the
 * presenter. The posting path, `CoreMessagingService` (11 lines over `FirebaseMessagingService`) and
 * `PushNotificationChannel` (9 lines over `NotificationManager`) are deliberately left to
 * instrumented tests, which are out of scope for this line of work.
 *
 * What is reachable is the part that decides whether a push is drawn at all — and a push that is
 * silently not drawn is the failure nobody sees, because it happens on the FCM callback thread in a
 * process the user never looks at.
 */
class PushNotificationPresenterTest {

    private val context = mockk<Context>()
    private val packageManager = mockk<PackageManager>()
    private val managerCompat = mockk<NotificationManagerCompat>()
    private val presenter = PushNotificationPresenter(context)

    @Before
    fun setUp() {
        silenceAndroidLog()
        mockkStatic(NotificationManagerCompat::class)
        every { NotificationManagerCompat.from(any()) } returns managerCompat
        every { context.packageManager } returns packageManager
        every { context.packageName } returns "com.android.coreapp"
        // PushNotificationChannel.ensure returns on a null manager, which keeps this test out of the
        // NotificationChannel constructor — an android.jar stub that throws.
        every { context.getSystemService(NotificationManager::class.java) } returns null
    }

    @After
    fun tearDown() {
        AssessmentSession.setActive(false)
        unmockkAll()
    }

    /**
     * During an exam or quiz lockdown nothing is drawn, not even the channel: a heads-up over the
     * runner is a distraction, and its tap would navigate out of the runner and lift the lockdown
     * (SG-479).
     */
    @Test
    fun `a push is not drawn while an assessment is in progress`() {
        every { managerCompat.areNotificationsEnabled() } returns true
        every { packageManager.getLaunchIntentForPackage(any()) } returns null
        AssessmentSession.setActive(true)

        presenter.show(pushMessage())

        verify(exactly = 0) { context.getSystemService(NotificationManager::class.java) }
        verify(exactly = 0) { packageManager.getLaunchIntentForPackage(any()) }
        verify(exactly = 0) { managerCompat.notify(any(), any<Notification>()) }
    }

    /**
     * Notifications switched off for the app — in system settings, or by a POST_NOTIFICATIONS
     * permission never granted. The push is dropped before anything is built, and in particular
     * before the launcher Intent is resolved: there is nothing to draw it into.
     */
    @Test
    fun `a push is dropped before anything is built when notifications are off`() {
        every { managerCompat.areNotificationsEnabled() } returns false

        presenter.show(pushMessage())

        verify(exactly = 0) { packageManager.getLaunchIntentForPackage(any()) }
        verify(exactly = 0) { managerCompat.notify(any(), any<Notification>()) }
    }

    /**
     * The second guard. The launcher activity is resolved through the package manager rather than by
     * naming `MainActivity`, because this module sits under `:core` and must not reach into `:app` —
     * so a package with no launcher Intent (a stripped build, a disabled component) has nowhere for
     * the tap to go, and the presenter returns rather than posting an untappable notification.
     */
    @Test
    fun `a package with no launcher Intent posts nothing`() {
        every { managerCompat.areNotificationsEnabled() } returns true
        every { packageManager.getLaunchIntentForPackage(any()) } returns null

        presenter.show(pushMessage())

        verify(exactly = 1) { packageManager.getLaunchIntentForPackage("com.android.coreapp") }
        verify(exactly = 0) { managerCompat.notify(any(), any<Notification>()) }
    }

    /**
     * The channel is ensured *before* the launcher Intent is resolved, so it is created even on the
     * run that then gives up. It exists at all because the FCM SDK draws background notifications
     * itself, without ever entering this process's code — which is also why its id is fixed by the
     * server payload rather than chosen here.
     */
    @Test
    fun `the channel is ensured before the tap target is resolved`() {
        every { managerCompat.areNotificationsEnabled() } returns true
        every { packageManager.getLaunchIntentForPackage(any()) } returns null

        presenter.show(pushMessage())

        verify(exactly = 1) { context.getSystemService(NotificationManager::class.java) }
    }

    /** The permission check is the gate, not the payload: a blank title changes nothing about it. */
    @Test
    fun `the guards do not read the message they are guarding`() {
        every { managerCompat.areNotificationsEnabled() } returns false

        presenter.show(pushMessage(title = "", body = "", notificationId = ""))

        verify(exactly = 0) { context.getSystemService(NotificationManager::class.java) }
        verify(exactly = 0) { managerCompat.notify(any(), any<Notification>()) }
    }

    /** Sanity on the double itself: the presenter asks the compat wrapper, not a raw manager. */
    @Test
    fun `the enabled check goes through NotificationManagerCompat`() {
        every { managerCompat.areNotificationsEnabled() } returns false

        presenter.show(pushMessage())

        verify(atLeast = 1) { NotificationManagerCompat.from(context) }
        verify(atLeast = 1) { managerCompat.areNotificationsEnabled() }
    }
}
