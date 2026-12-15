package com.android.core.notification.domain.model

/**
 * The `type` of a push payload (CR-673) and the deep-link discriminator: it decides which table [PushMessage.entityId] names.
 * [UNKNOWN] is not a server value: an unrecognised string parses to it, so a new backend type shows its notification without navigating.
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

    EXAM_GRADED,

    QUIZ_PUBLISHED,
    QUIZ_DEADLINE_REMINDER,
    QUIZ_RESULT_RELEASED,
    QUIZ_GRADED,

    ASSIGNMENT_PUBLISHED,
    ASSIGNMENT_DEADLINE_REMINDER,
    ASSIGNMENT_RESULT_RELEASED,
    ASSIGNMENT_GRADED,

    /** Reaches this app only through the in-app inbox; named so the row opens the achievement instead of becoming [UNKNOWN] (AND-104). */
    ACHIEVEMENT_SUBMITTED,

    ATTENDANCE_PUNCH_REMINDER,

    /** The holiday types (SG-143): `entityId` is a school date `YYYY-MM-DD`, and the tap opens Kalender on that date (SG-205). */
    HOLIDAY_ANNOUNCED,
    HOLIDAY_CHANGED,
    HOLIDAY_CANCELLED,

    /** Kept so Notifikasi shows their text and icon; a tap only marks them read. */
    DISPOSITION_RECEIVED,
    DISPOSITION_REASSIGNED,
    DISPOSITION_DEADLINE_CHANGED,
    DISPOSITION_OVERDUE,
    DISPOSITION_REPLY_REQUESTED,
    DISPOSITION_REPLY_REMINDER,
    DISPOSITION_COMMENTED,

    /**
     * The outgoing letter types: `entityId` is the OutgoingLetter id. Only [OUTGOING_LETTER_SHARED] opens the
     * read-only detail; the others are kept so Notifikasi shows their text and icon, and a tap only marks them read.
     */
    OUTGOING_LETTER_REVIEW_REQUESTED,
    OUTGOING_LETTER_RETURNED,
    OUTGOING_LETTER_APPROVAL_REQUESTED,
    OUTGOING_LETTER_APPROVED,
    OUTGOING_LETTER_REJECTED,
    OUTGOING_LETTER_COMPLETED,
    OUTGOING_LETTER_SHARED,
    OUTGOING_LETTER_CANCELLED,

    /** The request-approval types (SG-491): `entityId` is the Letter id, whose detail the tap opens. */
    LETTER_APPROVAL_REQUESTED,
    LETTER_REQUEST_APPROVED,
    LETTER_SCHEDULED,
    LETTER_FILED_ON_BEHALF,
    LETTER_CLOSED,

    /** An attendance excused by an approved letter, and an approved early-leave request (SG-499): `entityId` is the Letter id. */
    LETTER_ATTENDANCE_EXCUSED,
    LETTER_EARLY_LEAVE_APPROVED,

    /** `entityId` is the post id; the tap opens it through `/posts/{postId}/feed` because a post is re-slugged when its title changes. */
    POST_PUBLISHED,

    UNKNOWN;

    /** True for the holiday types, whose tap still works without an `entityId` (Kalender opens on today, SG-205). */
    val isHoliday: Boolean
        get() = this == HOLIDAY_ANNOUNCED || this == HOLIDAY_CHANGED || this == HOLIDAY_CANCELLED

    companion object {
        fun from(raw: String?): PushNotificationType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}
