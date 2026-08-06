package com.android.core.notification.domain.model

/**
 * The `type` field Core puts in every push payload (CR-673). It is also the deep-link
 * discriminator: it is what decides which table [PushMessage.entityId] names, so the tap handler
 * switches on this and never on the rendered text.
 *
 * [UNKNOWN] is not a server value. It is what an unrecognised string parses to, so a type the
 * backend adds after this build shipped still shows its notification and simply does not navigate,
 * instead of crashing on the tap — the same "update the app" posture :feature:qrscan takes for an
 * unknown scan result (AND-93).
 */
enum class PushNotificationType {
    LETTER_APPROVED,
    LETTER_REJECTED,
    LETTER_REVISION,

    ROOM_BOOKING_APPROVED,
    ROOM_BOOKING_REJECTED,

    EXAM_PUBLISHED,
    EXAM_DEADLINE_REMINDER,
    EXAM_RESULT_RELEASED,

    /** The only exam type whose `entityId` is an **attempt** id, not an exam id — the graded paper
     *  is reachable from the attempt and not from the exam. See the tap-resolution table. */
    EXAM_GRADED,

    QUIZ_PUBLISHED,
    QUIZ_DEADLINE_REMINDER,
    QUIZ_RESULT_RELEASED,
    QUIZ_GRADED,

    ASSIGNMENT_PUBLISHED,
    ASSIGNMENT_DEADLINE_REMINDER,
    ASSIGNMENT_RESULT_RELEASED,
    ASSIGNMENT_GRADED,

    UNKNOWN;

    companion object {
        fun from(raw: String?): PushNotificationType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}
