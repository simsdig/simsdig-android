package com.android.feature.lms.domain.usecase

import com.android.core.common.Resource
import com.android.feature.lms.domain.repository.LmsRepository

class ReportQuizLocationUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(attemptId: String, latitude: Double, longitude: Double): Resource<Unit> =
        repository.reportQuizLocation(attemptId, latitude, longitude)
}
