package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAppSwitchResult
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Reports that the student left the exam app (AND-51). A plain suspend function like
 * [SaveExamAnswersUseCase], not the emit-Loading-then-Result [kotlinx.coroutines.flow.Flow] the
 * other use cases use — this fires silently in the background and the ViewModel only reacts to
 * its outcome (warn or lock), never shows a loading spinner for it.
 */
class ReportAppSwitchUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(attemptId: String): Resource<ExamAppSwitchResult> =
        repository.reportAppSwitch(attemptId)
}
