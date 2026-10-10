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

    /**
     * The three holiday types (KB SG-A-17 rules 26 to 28, 32 and 33; SG-143): a holiday that changes
     * the recipient's attendance duty was added, moved, or removed. Unlike every type above,
     * `entityId` is not a row id but a school date, `YYYY-MM-DD` — the first day the change touches
     * — and the tap opens Kalender on that date (SG-205).
     */
    HOLIDAY_ANNOUNCED,
    HOLIDAY_CHANGED,
    HOLIDAY_CANCELLED,

    UNKNOWN;

    /**
     * True for the holiday types, the only ones whose tap still has somewhere to go without an
     * `entityId`: with no date to name, Kalender opens on today (SG-205). Every other type needs its
     * id, so a payload without one stays dropped.
     */
    val isHoliday: Boolean
        get() = this == HOLIDAY_ANNOUNCED || this == HOLIDAY_CHANGED || this == HOLIDAY_CANCELLED

    companion object {
        fun from(raw: String?): PushNotificationType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}
