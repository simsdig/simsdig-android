package com.android.core.assessment.model

/** [locked]: this report, or a concurrent one, reached the limit; the attempt is scored like a submit. */
data class AppSwitchResult(
    val appSwitchCount: Int,
    val remainingWarnings: Int,
    val locked: Boolean,
)
