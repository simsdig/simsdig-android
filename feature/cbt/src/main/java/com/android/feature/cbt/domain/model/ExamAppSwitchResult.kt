package com.android.feature.cbt.domain.model

/**
 * Result of `POST /exam-attempts/{attemptId}/app-switch` (AND-51). A no-op response — unchanged
 * [appSwitchCount] and [locked] false — is how the server signals the exam has `enforceIntegrity`
 * disabled; the caller compares [appSwitchCount] against its last known value to tell the two apart.
 */
data class ExamAppSwitchResult(
    val appSwitchCount: Int,
    /** Switches left before the attempt locks. 0 once the limit is reached. */
    val remainingWarnings: Int,
    /** True when this report reached the exam's `appSwitchLimit` and the attempt is now LOCKED. */
    val locked: Boolean,
)
