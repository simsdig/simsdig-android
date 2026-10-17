package com.android.feature.lms.domain.usecase

import com.android.core.assessment.model.AppSwitchResult
import com.android.core.common.Resource
import com.android.feature.lms.domain.repository.LmsRepository

/** Reports one leave of the app while a strict quiz attempt is being taken (SG-245). */
class ReportQuizAppSwitchUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(attemptId: String): Resource<AppSwitchResult> =
        repository.reportQuizAppSwitch(attemptId)
}
