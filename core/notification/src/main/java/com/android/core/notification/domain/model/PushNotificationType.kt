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

    /**
     * An achievement has landed in the verification queue (CR-731). Sent to every holder of
     * `verify:achievement` and to nobody else — a verifier-recorded one is born `APPROVED` and never
     * queues, so it announces nothing. `entityId` is the achievement id.
     *
     * Core does not push this to mobile yet; it reaches this app only through the in-app inbox. It
     * is named here anyway so the row carries the Prestasi icon and opens the achievement, rather
     * than falling to [UNKNOWN] and becoming an untappable line of text (AND-104).
     */
    ACHIEVEMENT_SUBMITTED,

    /**
     * The punch reminder (KB SG-A-12 rule 92, SG-107): one push a few minutes before the check-in or
     * check-out range closes, only to somebody who still owes that punch. `entityId` is the person's
     * attendance group id, which nothing needs — the tap always opens the attendance screen.
     */
    ATTENDANCE_PUNCH_REMINDER,

    UNKNOWN;

    companion object {
        fun from(raw: String?): PushNotificationType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}
