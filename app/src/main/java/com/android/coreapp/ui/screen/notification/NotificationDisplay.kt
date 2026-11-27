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

    PushNotificationType.POST_PUBLISHED -> NotificationDisplay(R.drawable.ic_megaphone_fill, Info)

    PushNotificationType.ACHIEVEMENT_SUBMITTED ->
        NotificationDisplay(R.drawable.ic_trophy_fill_24, Warning)

    PushNotificationType.ATTENDANCE_PUNCH_REMINDER ->
        NotificationDisplay(R.drawable.ic_fingerprint_fill_24, Warning)

    PushNotificationType.HOLIDAY_ANNOUNCED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Info)
    PushNotificationType.HOLIDAY_CHANGED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Warning)
    PushNotificationType.HOLIDAY_CANCELLED ->
        NotificationDisplay(R.drawable.ic_calendar_blank_fill_24, Warning)

    PushNotificationType.DISPOSITION_RECEIVED,
    PushNotificationType.DISPOSITION_COMMENTED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Info)
    PushNotificationType.DISPOSITION_REASSIGNED,
    PushNotificationType.DISPOSITION_DEADLINE_CHANGED,
    PushNotificationType.DISPOSITION_REPLY_REQUESTED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Warning)
    PushNotificationType.DISPOSITION_OVERDUE,
    PushNotificationType.DISPOSITION_REPLY_REMINDER ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Error)

    PushNotificationType.OUTGOING_LETTER_REVIEW_REQUESTED,
    PushNotificationType.OUTGOING_LETTER_APPROVAL_REQUESTED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Info)
    PushNotificationType.OUTGOING_LETTER_APPROVED,
    PushNotificationType.OUTGOING_LETTER_COMPLETED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Success)
    PushNotificationType.OUTGOING_LETTER_RETURNED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Warning)
    PushNotificationType.OUTGOING_LETTER_REJECTED,
    PushNotificationType.OUTGOING_LETTER_CANCELLED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Error)
    PushNotificationType.OUTGOING_LETTER_SHARED ->
        NotificationDisplay(R.drawable.ic_file_text_fill_24, Info)

    PushNotificationType.LETTER_APPROVAL_REQUESTED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Info)
    PushNotificationType.LETTER_REQUEST_APPROVED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Success)
    PushNotificationType.LETTER_SCHEDULED,
    PushNotificationType.LETTER_FILED_ON_BEHALF,
    PushNotificationType.LETTER_CLOSED,
    PushNotificationType.LETTER_ATTENDANCE_EXCUSED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Info)
    PushNotificationType.LETTER_EARLY_LEAVE_APPROVED ->
        NotificationDisplay(R.drawable.ic_envelope_simple_fill_24, Success)

    PushNotificationType.UNKNOWN ->
        NotificationDisplay(R.drawable.ic_notification, TextSecondaryLight)
}
