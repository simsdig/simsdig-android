package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

class ReportExamLocationUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, latitude: Double, longitude: Double): Resource<Unit> =
        repository.reportExamLocation(attemptId, latitude, longitude)
}
