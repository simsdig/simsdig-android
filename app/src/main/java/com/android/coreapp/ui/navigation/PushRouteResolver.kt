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

/**
 * Turns a tapped notification into a route on the outer NavHost. Lives in :app because it is the
 * only layer that knows every feature's navigation surface — the payload itself carries one id and
 * a type, exactly as CR-673 specifies, and never a rendered link.
 *
 * Returns null when there is nowhere to go, which the caller treats as "just open the app": that is
 * what an [PushNotificationType.UNKNOWN] type from a newer backend lands on.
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
            -> Screen.LetterDetail.createRoute(entityId)

            // The booking list is the only booking surface the app has; there is no detail route,
            // on Android or on web.
            PushNotificationType.ROOM_BOOKING_APPROVED,
            PushNotificationType.ROOM_BOOKING_REJECTED,
            -> Screen.RoomBookingList.route

            // Quiz and assignment detail are keyed by their own id alone here, so neither needs the
            // courseId lookup the web client has to make.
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

            // `entityId` is the achievement id, so the detail screen takes it directly. The list
            // would be the wrong landing: it is `/me`, scoped to the reader's own participations,
            // and the recipient here is a verifier who is precisely not a participant.
            PushNotificationType.ACHIEVEMENT_SUBMITTED -> AchievementRoutes.detail(entityId)

            // The reminder names the person's group, but the punch screen resolves the group from
            // the session itself — there is only ever one screen to open, today's.
            PushNotificationType.ATTENDANCE_PUNCH_REMINDER -> AttendanceRoutes.MAIN

            // A holiday's `entityId` is the school date it touches, and Kalender opens on that
            // date's month with it selected. A missing or malformed date still opens Kalender, on
            // today, rather than leaving the tap with nowhere to go (SG-205).
            PushNotificationType.HOLIDAY_ANNOUNCED,
            PushNotificationType.HOLIDAY_CHANGED,
            PushNotificationType.HOLIDAY_CANCELLED,
            -> CalendarRoutes.calendar(CalendarRoutes.parseDate(entityId))

            // A type added to the backend enum after this build shipped. The notification was still
            // shown; there is simply no screen here that can hold it.
            PushNotificationType.UNKNOWN -> null
        }
    }

    /**
     * The exam detail screen is normally entered from the exam list, which hands it the student's
     * own attempt state; a notification knows only the exam id, and the screen recomputes nothing
     * but `displayStatus` on its own. So the roster is fetched here and the same arguments the list
     * would have passed are rebuilt from it — otherwise a student with an attempt in progress lands
     * on a screen offering to start the exam from scratch.
     */
    private suspend fun examDetailRoute(examId: String): String {
        val exam = myExams().firstOrNull { it.id == examId } ?: return CbtRoutes.EXAM_LIST
        return CbtRoutes.examDetail(
            examId = exam.id,
            displayStatus = exam.displayStatus,
            attemptStatus = exam.attempt?.status,
            attemptId = exam.attempt?.id,
        )
    }

    /**
     * `EXAM_GRADED` is the one type whose `entityId` is an attempt id, and the result screen also
     * needs the exam it belongs to. The roster carries both, so one call answers it — no separate
     * `GET /exam-attempts/{attemptId}` (which would download the whole question set for one id).
     */
    private suspend fun examResultRoute(attemptId: String): String {
        val exam = myExams().firstOrNull { it.attempt?.id == attemptId } ?: return CbtRoutes.EXAM_LIST
        return CbtRoutes.examResult(examId = exam.id, attemptId = attemptId)
    }

    /** Empty on any failure — every exam route falls back to the list, which reloads for itself. */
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
