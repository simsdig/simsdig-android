package com.android.feature.lms.domain.usecase

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import com.android.feature.lms.domain.repository.LmsRepository

class ReportQuizAppSwitchUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(attemptId: String, reportId: String): Resource<AppSwitchResult> =
        repository.reportQuizAppSwitch(attemptId, reportId)
}
