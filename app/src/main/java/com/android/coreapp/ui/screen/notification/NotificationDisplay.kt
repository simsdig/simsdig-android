package com.android.coreapp.ui.screen.notification

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.core.notification.domain.model.PushNotificationType
import com.android.coreapp.R

data class NotificationDisplay(
    @DrawableRes val icon: Int,
    val color: Color,
)

/**
 * Icon and colour for one bell row, mirroring the web client's `notificationDisplayConfig`.
 *
 * The icon names the **feature**, reusing the drawable that feature's tile carries in
 * `MenuGridSection`, so a notification reads as the same thing as the menu entry it leads to. The
 * colour names the **outcome**, not the feature: success for an approval, error for a rejection,
 * warning for anything the recipient still has to act on, info for something newly published, and
 * primary for a result that is now readable.
 *
 * Presentation is never stored — the server sends `type` alone, so restyling the bell is a change
 * here and nothing else.
 */
@Composable
fun notificationDisplay(type: PushNotificationType): NotificationDisplay = when (type) {
    PushNotificationType.LETTER_APPROVED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Success)
    PushNotificationType.LETTER_REJECTED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Error)
    PushNotificationType.LETTER_REVISION ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Warning)

    PushNotificationType.ROOM_BOOKING_APPROVED ->
        NotificationDisplay(R.drawable.ic_door_open_fill_24, Success)
    PushNotificationType.ROOM_BOOKING_REJECTED ->
        NotificationDisplay(R.drawable.ic_door_open_fill_24, Error)

    PushNotificationType.EXAM_PUBLISHED -> NotificationDisplay(R.drawable.ic_exam_24, Info)
    PushNotificationType.EXAM_DEADLINE_REMINDER -> NotificationDisplay(R.drawable.ic_exam_24, Warning)
    PushNotificationType.EXAM_RESULT_RELEASED -> NotificationDisplay(R.drawable.ic_exam_24, Primary)
    PushNotificationType.EXAM_GRADED -> NotificationDisplay(R.drawable.ic_exam_24, Primary)

    PushNotificationType.QUIZ_PUBLISHED -> NotificationDisplay(R.drawable.ic_books_24, Info)
    PushNotificationType.QUIZ_DEADLINE_REMINDER -> NotificationDisplay(R.drawable.ic_books_24, Warning)
    PushNotificationType.QUIZ_RESULT_RELEASED -> NotificationDisplay(R.drawable.ic_books_24, Primary)
    PushNotificationType.QUIZ_GRADED -> NotificationDisplay(R.drawable.ic_books_24, Primary)

    PushNotificationType.ASSIGNMENT_PUBLISHED -> NotificationDisplay(R.drawable.ic_task, Info)
    PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER ->
        NotificationDisplay(R.drawable.ic_task, Warning)
    PushNotificationType.ASSIGNMENT_RESULT_RELEASED -> NotificationDisplay(R.drawable.ic_task, Primary)
    PushNotificationType.ASSIGNMENT_GRADED -> NotificationDisplay(R.drawable.ic_task, Primary)

    // Warning, like every other row still waiting on the recipient to do something — here, to
    // verify the submission.
    PushNotificationType.ACHIEVEMENT_SUBMITTED ->
        NotificationDisplay(R.drawable.ic_trophy_fill_24, Warning)

    // The Presensi tile's own fingerprint, in warning: a punch the recipient still owes.
    PushNotificationType.ATTENDANCE_PUNCH_REMINDER ->
        NotificationDisplay(R.drawable.ic_fingerprint_fill_24, Warning)

    // The Kalender tile's own glyph. Info for a new holiday, as for anything newly published;
    // warning for a moved or removed one, whose duty change the recipient has to take in (as the web).
    PushNotificationType.HOLIDAY_ANNOUNCED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Info)
    PushNotificationType.HOLIDAY_CHANGED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Warning)
    PushNotificationType.HOLIDAY_CANCELLED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Warning)

    // A type this build has never heard of. It still gets a row — the text the server wrote is
    // readable and true — in the neutral bell icon, and tapping it goes nowhere by design.
    PushNotificationType.UNKNOWN ->
        NotificationDisplay(R.drawable.ic_notification, TextSecondaryLight)
}
