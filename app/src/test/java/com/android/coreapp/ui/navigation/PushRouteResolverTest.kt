package com.android.coreapp.ui.navigation

import com.android.core.common.Resource
import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamAttemptSummary
import com.android.feature.cbt.domain.model.ExamDisplayStatus
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PushRouteResolverTest {

    private val getMyExams = mockk<GetMyExamsUseCase>()
    private val resolver = PushRouteResolver(getMyExams)

    private fun message(type: PushNotificationType, entityId: String) = PushMessage(
        notificationId = "notif-1",
        type = type,
        entityId = entityId,
        title = "",
        body = "",
    )

    private fun exam(
        id: String = "exam-1",
        displayStatus: ExamDisplayStatus = ExamDisplayStatus.ONGOING,
        attempt: ExamAttemptSummary? = null,
    ) = Exam(
        id = id,
        title = "PAS Matematika",
        subjectName = "Matematika",
        ownerName = "Bu Guru",
        displayStatus = displayStatus,
        isScheduled = true,
        openAt = null,
        dueAt = null,
        durationMinutes = 90,
        questionCount = 20,
        showResults = true,
        attempt = attempt,
    )

    private fun givenExams(vararg exams: Exam) {
        every { getMyExams(any()) } returns flowOf(Resource.Loading(), Resource.Success(exams.toList()))
    }

    @Test
    fun `every letter verdict opens that letter`() = runTest {
        listOf(
            PushNotificationType.LETTER_APPROVED,
            PushNotificationType.LETTER_REJECTED,
            PushNotificationType.LETTER_REVISION,
        ).forEach { type ->
            assertEquals("letter/detail/letter-7", resolver.resolve(message(type, "letter-7")))
        }
    }

    @Test
    fun `every disposition notice opens the disposition of the incoming letter it names`() = runTest {
        DISPOSITION_TYPES.forEach { type ->
            assertEquals(
                "letter/dispositions/incoming-9",
                resolver.resolve(message(type, "incoming-9")),
            )
        }
    }

    @Test
    fun `a booking verdict opens the booking list, the only booking surface there is`() = runTest {
        assertEquals(
            Screen.RoomBookingList.route,
            resolver.resolve(message(PushNotificationType.ROOM_BOOKING_APPROVED, "booking-3")),
        )
    }

    @Test
    fun `quiz and assignment need no lookup — their detail routes are keyed by their own id`() = runTest {
        assertEquals(
            "lms/quiz/quiz-4",
            resolver.resolve(message(PushNotificationType.QUIZ_GRADED, "quiz-4")),
        )
        assertEquals(
            "lms/assignment/assignment-5",
            resolver.resolve(message(PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER, "assignment-5")),
        )
    }

    @Test
    fun `an exam notification rebuilds the arguments the exam list would have passed`() = runTest {
        givenExams(
            exam(
                id = "exam-1",
                displayStatus = ExamDisplayStatus.ONGOING,
                attempt = ExamAttemptSummary(
                    id = "attempt-9",
                    status = ExamAttemptStatus.IN_PROGRESS,
                    submittedAt = null,
                    totalScore = null,
                ),
            ),
        )

        val route = resolver.resolve(message(PushNotificationType.EXAM_PUBLISHED, "exam-1"))

        // Without attemptStatus the detail screen would offer to start an exam already in progress.
        assertEquals(
            "cbt/exam/exam-1/detail?displayStatus=ONGOING&attemptStatus=IN_PROGRESS&attemptId=attempt-9",
            route,
        )
    }

    @Test
    fun `a graded exam names the attempt, and the result route is found through it`() = runTest {
        givenExams(
            exam(
                id = "exam-2",
                attempt = ExamAttemptSummary(
                    id = "attempt-42",
                    status = ExamAttemptStatus.GRADED,
                    submittedAt = null,
                    totalScore = 88,
                ),
            ),
        )

        assertEquals(
            "cbt/exam/exam-2/result/attempt-42?locked=false",
            resolver.resolve(message(PushNotificationType.EXAM_GRADED, "attempt-42")),
        )
    }

    @Test
    fun `an exam the roster no longer carries falls back to the list rather than a broken screen`() = runTest {
        givenExams()

        assertEquals(
            "cbt/exam/list",
            resolver.resolve(message(PushNotificationType.EXAM_RESULT_RELEASED, "exam-gone")),
        )
        assertEquals(
            "cbt/exam/list",
            resolver.resolve(message(PushNotificationType.EXAM_GRADED, "attempt-gone")),
        )
    }

    @Test
    fun `a queued achievement opens that achievement, not the reader's own list`() = runTest {
        // The recipient is a verifier, so "Prestasi Saya" — which is /me — would not hold the row.
        assertEquals(
            "achievement/detail/achievement-8",
            resolver.resolve(message(PushNotificationType.ACHIEVEMENT_SUBMITTED, "achievement-8")),
        )
    }

    @Test
    fun `a published post opens its announcement by id`() = runTest {
        assertEquals(
            "announcement/post/post-1",
            resolver.resolve(message(PushNotificationType.POST_PUBLISHED, "post-1")),
        )
    }

    /** The reminder names the person's group, which the punch screen does not need to open today's day. */
    @Test
    fun `a punch reminder opens the attendance screen`() = runTest {
        assertEquals("attendance", resolver.resolve(message(PushNotificationType.ATTENDANCE_PUNCH_REMINDER, "group-1")))
    }

    private val holidayTypes = listOf(
        PushNotificationType.HOLIDAY_ANNOUNCED,
        PushNotificationType.HOLIDAY_CHANGED,
        PushNotificationType.HOLIDAY_CANCELLED,
    )

    /** SG-205: a holiday's `entityId` is the school date it touches, and Kalender opens on it. */
    @Test
    fun `every holiday type opens the calendar on the date it names`() = runTest {
        holidayTypes.forEach { type ->
            assertEquals("calendar?date=2026-12-25", resolver.resolve(message(type, "2026-12-25")))
        }
    }

    /** No date to name is still a tap with somewhere to go: the calendar, on today. */
    @Test
    fun `a holiday with a missing or malformed date opens the calendar on today`() = runTest {
        holidayTypes.forEach { type ->
            listOf("", "   ", "2026-02-30", "25-12-2026", "holiday-1").forEach { entityId ->
                assertEquals("calendar", resolver.resolve(message(type, entityId)))
            }
        }
    }

    /**
     * SG-333: an inbox row keeps an empty `entityId`, and `letter/detail/` matches no destination, so
     * `navigate` would throw and close the app. With no id there is nothing to open.
     */
    @Test
    fun `a screen keyed by the id has nowhere to go when the id is blank`() = runTest {
        listOf(
            PushNotificationType.LETTER_APPROVED,
            PushNotificationType.LETTER_REJECTED,
            PushNotificationType.LETTER_REVISION,
            PushNotificationType.QUIZ_PUBLISHED,
            PushNotificationType.QUIZ_DEADLINE_REMINDER,
            PushNotificationType.QUIZ_RESULT_RELEASED,
            PushNotificationType.QUIZ_GRADED,
            PushNotificationType.ASSIGNMENT_PUBLISHED,
            PushNotificationType.ASSIGNMENT_DEADLINE_REMINDER,
            PushNotificationType.ASSIGNMENT_RESULT_RELEASED,
            PushNotificationType.ASSIGNMENT_GRADED,
            PushNotificationType.ACHIEVEMENT_SUBMITTED,
            PushNotificationType.POST_PUBLISHED,
        ).plus(DISPOSITION_TYPES).forEach { type ->
            listOf("", "   ").forEach { entityId ->
                assertNull("$type with \"$entityId\"", resolver.resolve(message(type, entityId)))
            }
        }
    }

    @Test
    fun `a blank id does not stop a screen that never needed one`() = runTest {
        assertEquals(Screen.RoomBookingList.route, resolver.resolve(message(PushNotificationType.ROOM_BOOKING_REJECTED, "")))
        assertEquals("attendance", resolver.resolve(message(PushNotificationType.ATTENDANCE_PUNCH_REMINDER, "")))
    }

    @Test
    fun `an exam with a blank id still lands on the exam list`() = runTest {
        givenExams(exam(id = "exam-1"))

        assertEquals("cbt/exam/list", resolver.resolve(message(PushNotificationType.EXAM_PUBLISHED, "")))
        assertEquals("cbt/exam/list", resolver.resolve(message(PushNotificationType.EXAM_GRADED, "")))
    }

    @Test
    fun `a type this build does not know has nowhere to go, and says so instead of guessing`() = runTest {
        assertNull(resolver.resolve(message(PushNotificationType.UNKNOWN, "post-1")))
    }

    @Test
    fun `every outgoing letter notice opens the draft it names`() = runTest {
        OUTGOING_TYPES.forEach { type ->
            assertEquals("letter/outgoing/ol-3", resolver.resolve(message(type, "ol-3")))
        }
    }

    @Test
    fun `every request approval notice opens that request through the letter detail`() = runTest {
        REQUEST_TYPES.forEach { type ->
            assertEquals(Screen.LetterDetail.createRoute("letter-5"), resolver.resolve(message(type, "letter-5")))
        }
    }

    @Test
    fun `an outgoing or request notice with a blank id has nowhere to go`() = runTest {
        (OUTGOING_TYPES + REQUEST_TYPES).forEach { type ->
            listOf("", "   ").forEach { entityId ->
                assertNull("$type with \"$entityId\"", resolver.resolve(message(type, entityId)))
            }
        }
    }

    private companion object {
        val OUTGOING_TYPES = listOf(
            PushNotificationType.OUTGOING_LETTER_REVIEW_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_RETURNED,
            PushNotificationType.OUTGOING_LETTER_APPROVAL_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_APPROVED,
            PushNotificationType.OUTGOING_LETTER_REJECTED,
            PushNotificationType.OUTGOING_LETTER_COMPLETED,
            PushNotificationType.OUTGOING_LETTER_SHARED,
            PushNotificationType.OUTGOING_LETTER_CANCELLED,
        )

        val REQUEST_TYPES = listOf(
            PushNotificationType.LETTER_APPROVAL_REQUESTED,
            PushNotificationType.LETTER_REQUEST_APPROVED,
            PushNotificationType.LETTER_SCHEDULED,
            PushNotificationType.LETTER_FILED_ON_BEHALF,
            PushNotificationType.LETTER_CLOSED,
            PushNotificationType.LETTER_ATTENDANCE_EXCUSED,
            PushNotificationType.LETTER_EARLY_LEAVE_APPROVED,
        )

        val DISPOSITION_TYPES = listOf(
            PushNotificationType.DISPOSITION_RECEIVED,
            PushNotificationType.DISPOSITION_REASSIGNED,
            PushNotificationType.DISPOSITION_DEADLINE_CHANGED,
            PushNotificationType.DISPOSITION_OVERDUE,
            PushNotificationType.DISPOSITION_REPLY_REQUESTED,
            PushNotificationType.DISPOSITION_REPLY_REMINDER,
            PushNotificationType.DISPOSITION_COMMENTED,
        )
    }
}
