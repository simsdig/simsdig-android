package com.android.core.assessment.data

import com.android.core.assessment.data.dto.AppSwitchResultDto
import com.android.core.assessment.model.AppSwitchResult

/** Drops a response missing its count — nothing downstream (warn-or-lock) can act on it anyway. */
fun AppSwitchResultDto.toDomainOrNull(): AppSwitchResult? {
    val count = appSwitchCount ?: return null
    return AppSwitchResult(
        appSwitchCount = count,
        remainingWarnings = remainingWarnings ?: 0,
        locked = locked ?: false,
    )
}
