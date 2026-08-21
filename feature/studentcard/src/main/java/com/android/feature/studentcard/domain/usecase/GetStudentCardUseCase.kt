package com.android.feature.studentcard.domain.usecase

import com.android.feature.studentcard.domain.model.StudentCardDocument
import com.android.feature.studentcard.domain.model.StudentCardOutcome
import com.android.feature.studentcard.domain.repository.StudentCardRepository

class GetStudentCardUseCase(
    private val repository: StudentCardRepository,
) {
    suspend operator fun invoke(): StudentCardOutcome<StudentCardDocument> = repository.getCard()
}
