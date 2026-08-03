package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAttemptStart
import com.android.feature.cbt.domain.repository.CbtRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Starts a fresh attempt, or silently resumes one already bound to this device (omit [passcode]).
 * Emits [Resource.Loading] then the result.
 */
class StartExamAttemptUseCase(
    private val repository: CbtRepository,
) {
    operator fun invoke(
        examId: String,
        passcode: String?,
        deviceId: String,
        latitude: Double? = null,
        longitude: Double? = null,
        integrityToken: String? = null,
        integritySignals: List<String>? = null,
    ): Flow<Resource<ExamAttemptStart>> = flow {
        emit(Resource.Loading())
        emit(
            repository.startExamAttempt(
                examId = examId,
                passcode = passcode,
                deviceId = deviceId,
                latitude = latitude,
                longitude = longitude,
                integrityToken = integrityToken,
                integritySignals = integritySignals,
            )
        )
    }
}
