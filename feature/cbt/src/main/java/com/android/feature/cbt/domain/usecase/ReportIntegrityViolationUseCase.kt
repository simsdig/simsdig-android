package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamIntegrityFinding
import com.android.feature.cbt.domain.model.ExamIntegrityViolationResult
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Records a device-integrity violation detected mid-attempt (AND-66). A plain suspend function like
 * [ReportAppSwitchUseCase], not a Flow — it fires silently in the background and nothing waits on a
 * spinner for it — and it inherits that use case's deliberate no-retry policy, since each call
 * appends an evidence row server-side.
 */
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
