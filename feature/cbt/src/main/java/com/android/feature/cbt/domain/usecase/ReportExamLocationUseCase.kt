package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Re-reports the student's live position while sitting the exam (AND-53). A plain suspend
 * function like [ReportAppSwitchUseCase] — fires silently in the background on a timer, no
 * loading spinner, and a failure is just logged rather than shown to the student.
 */
class ReportExamLocationUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String, latitude: Double, longitude: Double): Resource<Unit> =
        repository.reportExamLocation(attemptId, latitude, longitude)
}
