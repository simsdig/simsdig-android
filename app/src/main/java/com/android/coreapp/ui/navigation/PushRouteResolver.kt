package com.android.coreapp.ui.navigation

import android.util.Log
import com.android.core.common.Resource
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.feature.achievement.navigation.AchievementRoutes
import com.android.feature.announcement.navigation.AnnouncementRoutes
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.letter.navigation.LetterRoutes
import com.android.feature.lms.navigation.LmsRoutes

/**
 * Returns null when there is nowhere to go (e.g. an UNKNOWN type from a newer backend, or a blank id for a
 * screen keyed by one); the caller just opens the app, and an inbox tap only marks the row read.
 */
class PushRouteResolver(
    private val getMyExams: GetMyExamsUseCase,
) {

    suspend fun resolve(message: PushMessage): String? {
        val entityId = message.entityId
        return when (message.type) {
            PushNotificationType.LETTER_APPROVED,
            PushNotificationType.LETTER_REJECTED,
            PushNotificationType.LETTER_REVISION,
            PushNotificationType.LETTER_APPROVAL_REQUESTED,
            PushNotificationType.LETTER_REQUEST_APPROVED,
            PushNotificationType.LETTER_SCHEDULED,
            PushNotificationType.LETTER_FILED_ON_BEHALF,
            PushNotificationType.LETTER_CLOSED,
            PushNotificationType.LETTER_ATTENDANCE_EXCUSED,
            PushNotificationType.LETTER_EARLY_LEAVE_APPROVED,
            -> entityId.keyedRoute(Screen.LetterDetail::createRoute)

            PushNotificationType.ROOM_BOOKING_APPROVED,
            PushNotificationType.ROOM_BOOKING_REJECTED,
            -> Screen.RoomBookingList.route

            PushNotificationType.QUIZ_PUBLISHED,
            PushNotificationType.QUIZ_DEADLINE_REMINDER,
            PushNotificationType.QUIZ_RESULT_RELEASED,
            PushNotificationType.QUIZ_GRADED,
            -> entityId.keyedRoute(LmsRoutes::quizDetail)

            PushNotificationType.ASSIGNMENT_PUBLISHED,
            PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER,
            PushNotificationType.ASSIGNMENT_RESULT_RELEASED,
            PushNotificationType.ASSIGNMENT_GRADED,
            -> entityId.keyedRoute(LmsRoutes::assignmentDetail)

            PushNotificationType.EXAM_PUBLISHED,
            PushNotificationType.EXAM_DEADLINE_REMINDER,
            PushNotificationType.EXAM_RESULT_RELEASED,
            -> examDetailRoute(entityId)

            PushNotificationType.EXAM_GRADED -> examResultRoute(entityId)

            PushNotificationType.POST_PUBLISHED -> entityId.keyedRoute(AnnouncementRoutes::detailById)

            PushNotificationType.ACHIEVEMENT_SUBMITTED -> entityId.keyedRoute(AchievementRoutes::detail)

            PushNotificationType.ATTENDANCE_PUNCH_REMINDER -> AttendanceRoutes.MAIN

            PushNotificationType.HOLIDAY_ANNOUNCED,
            PushNotificationType.HOLIDAY_CHANGED,
            PushNotificationType.HOLIDAY_CANCELLED,
            -> CalendarRoutes.calendar(CalendarRoutes.parseDate(entityId))

            PushNotificationType.DISPOSITION_RECEIVED,
            PushNotificationType.DISPOSITION_REASSIGNED,
            PushNotificationType.DISPOSITION_DEADLINE_CHANGED,
            PushNotificationType.DISPOSITION_OVERDUE,
            PushNotificationType.DISPOSITION_REPLY_REQUESTED,
            PushNotificationType.DISPOSITION_REPLY_REMINDER,
            PushNotificationType.DISPOSITION_COMMENTED,
            -> entityId.keyedRoute(LetterRoutes::dispositionDetail)

            PushNotificationType.OUTGOING_LETTER_REVIEW_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_RETURNED,
            PushNotificationType.OUTGOING_LETTER_APPROVAL_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_APPROVED,
            PushNotificationType.OUTGOING_LETTER_REJECTED,
            PushNotificationType.OUTGOING_LETTER_COMPLETED,
            PushNotificationType.OUTGOING_LETTER_SHARED,
            PushNotificationType.OUTGOING_LETTER_CANCELLED,
            -> entityId.keyedRoute(LetterRoutes::outgoingDetail)

            PushNotificationType.UNKNOWN -> null
        }
    }

    /**
     * A route whose path ends in the id matches no destination when the id is blank, and `navigate` throws
     * (SG-333). The push path already drops a blank id, but an inbox row keeps an empty one.
     */
    private inline fun String.keyedRoute(build: (String) -> String): String? =
        takeIf { it.isNotBlank() }?.let(build)

    /** A notification knows only the exam id, so the roster is fetched to rebuild the list's arguments; otherwise an attempt in progress would offer a fresh start. */
    private suspend fun examDetailRoute(examId: String): String {
        val exam = myExams().firstOrNull { it.id == examId } ?: return CbtRoutes.EXAM_LIST
        return CbtRoutes.examDetail(
            examId = exam.id,
            displayStatus = exam.displayStatus,
            attemptStatus = exam.attempt?.status,
            attemptId = exam.attempt?.id,
        )
    }

    private suspend fun examResultRoute(attemptId: String): String {
        val exam = myExams().firstOrNull { it.attempt?.id == attemptId } ?: return CbtRoutes.EXAM_LIST
        return CbtRoutes.examResult(examId = exam.id, attemptId = attemptId)
    }

    private suspend fun myExams(): List<Exam> {
        var exams: List<Exam> = emptyList()
        runCatching {
            getMyExams(forceRefresh = true).collect { resource ->
                if (resource is Resource.Success) exams = resource.data.orEmpty()
            }
        }.onFailure { Log.w(TAG, "Could not load exams to resolve a notification tap", it) }
        return exams
    }

    private companion object {
        const val TAG = "PushRouteResolver"
    }
}
