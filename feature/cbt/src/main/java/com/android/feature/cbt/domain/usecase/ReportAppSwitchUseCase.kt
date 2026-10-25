package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.repository.CbtRepository

class ReportAppSwitchUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, reportId: String): Resource<ExamAppSwitchResult> =
        repository.reportAppSwitch(attemptId, reportId)
}
