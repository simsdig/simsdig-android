package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

class GetMicrophoneStateUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String): Resource<Boolean> =
        repository.getMicrophoneState(attemptId)
}
