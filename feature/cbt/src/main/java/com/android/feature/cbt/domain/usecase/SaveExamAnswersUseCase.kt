package com.android.feature.cbt.domain.usecase

import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.ExamAnswerResponse
import com.android.feature.cbt.domain.repository.CbtRepository

/**
 * Autosaves changed answers only — the endpoint upserts per question id and leaves everything else
 * untouched, so a partial batch is always safe to resend (AND-50). A plain suspend function rather
 * than the emit-Loading-then-Result [kotlinx.coroutines.flow.Flow] used by the other use cases: the
 * ViewModel needs precise control over exactly when its dirty/in-flight bookkeeping flips, which a
 * collected Flow would obscure.
 */
class SaveExamAnswersUseCase(
    private val repository: CbtRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        answers: Map<String, ExamAnswerResponse>,
    ): Resource<Unit> = repository.saveExamAnswers(attemptId, answers)
}
