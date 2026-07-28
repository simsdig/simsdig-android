package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Polls whether the committee has this attempt's microphone unmuted (AND-52). A plain suspend
 * function, called on the runner's own polling interval — no loading spinner, a failure just
 * leaves the last known state unchanged until the next poll.
 */
class GetMicrophoneStateUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String): Resource<Boolean> =
        repository.getMicrophoneState(attemptId)
}
