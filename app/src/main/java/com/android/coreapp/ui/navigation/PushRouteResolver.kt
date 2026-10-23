package com.android.coreapp.ui.navigation

import android.util.Log
import com.android.core.common.Resource
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.feature.achievement.navigation.AchievementRoutes
import com.android.feature.attendance.navigation.AttendanceRoutes
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.navigation.CbtRoutes
import com.android.feature.lms.navigation.LmsRoutes

/** Returns null when there is nowhere to go (e.g. an UNKNOWN type from a newer backend); the caller just opens the app. */
class PushRouteResolver(
    private val getMyExams: GetMyExamsUseCase,
) {

    suspend fun resolve(message: PushMessage): String? {
        val entityId = message.entityId
        return when (message.type) {
            PushNotificationType.LETTER_APPROVED,
            PushNotificationType.LETTER_REJECTED,
            PushNotificationType.LETTER_REVISION,
            -> Screen.LetterDetail.createRoute(entityId)

            PushNotificationType.ROOM_BOOKING_APPROVED,
            PushNotificationType.ROOM_BOOKING_REJECTED,
            -> Screen.RoomBookingList.route

            PushNotificationType.QUIZ_PUBLISHED,
            PushNotificationType.QUIZ_DEADLINE_REMINDER,
            PushNotificationType.QUIZ_RESULT_RELEASED,
            PushNotificationType.QUIZ_GRADED,
            -> LmsRoutes.quizDetail(entityId)

            PushNotificationType.ASSIGNMENT_PUBLISHED,
            PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER,
            PushNotificationType.ASSIGNMENT_RESULT_RELEASED,
            PushNotificationType.ASSIGNMENT_GRADED,
            -> LmsRoutes.assignmentDetail(entityId)

            PushNotificationType.EXAM_PUBLISHED,
            PushNotificationType.EXAM_DEADLINE_REMINDER,
            PushNotificationType.EXAM_RESULT_RELEASED,
            -> examDetailRoute(entityId)

            PushNotificationType.EXAM_GRADED -> examResultRoute(entityId)

            PushNotificationType.ACHIEVEMENT_SUBMITTED -> AchievementRoutes.detail(entityId)

            PushNotificationType.ATTENDANCE_PUNCH_REMINDER -> AttendanceRoutes.MAIN

            PushNotificationType.HOLIDAY_ANNOUNCED,
            PushNotificationType.HOLIDAY_CHANGED,
            PushNotificationType.HOLIDAY_CANCELLED,
            -> CalendarRoutes.calendar(CalendarRoutes.parseDate(entityId))

            PushNotificationType.UNKNOWN -> null
        }
    }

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
