package com.android.core.common.assessment

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether an exam or quiz lockdown is in force, so code outside the runner can stay out of its way
 * (SG-479). A push tap that navigates over the runner takes it out of composition, which lifts the
 * lockdown without the activity ever stopping, so no leave is reported.
 */
object AssessmentSession {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    val isActive: Boolean get() = _active.value

    fun setActive(active: Boolean) {
        _active.value = active
    }
}
