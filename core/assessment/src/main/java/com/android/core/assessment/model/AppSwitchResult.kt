package com.android.core.assessment.model

/**
 * Outcome of reporting one app switch, the same shape for an exam
 * (`POST /exam-attempts/{id}/app-switch`) and a quiz (`POST /quiz-attempts/{id}/app-switch`).
 *
 * [locked] is true when the attempt is LOCKED after the report: this one reached the limit, or a
 * concurrent one already had. The attempt is then scored exactly like a submit.
 */
data class AppSwitchResult(
    val appSwitchCount: Int,
    /** Switches left before the attempt locks; 0 once the limit is reached. */
    val remainingWarnings: Int,
    val locked: Boolean,
)
