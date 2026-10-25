package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegrityViolationResult
import com.android.feature.cbt.domain.repository.CbtRepository

class ReportIntegrityViolationUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        finding: ExamIntegrityFinding,
    ): Resource<ExamIntegrityViolationResult> = repository.reportIntegrityViolation(
        attemptId = attemptId,
        reason = finding.signal.name,
        detail = finding.detail,
    )
}
