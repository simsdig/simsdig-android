package com.android.feature.studentcard.domain.usecase

import com.android.feature.studentcard.domain.model.StudentCardEligibility
import com.android.feature.studentcard.domain.model.StudentCardOutcome
import com.android.feature.studentcard.domain.repository.StudentCardRepository

class GetStudentCardEligibilityUseCase(
    private val repository: StudentCardRepository,
) {
    suspend operator fun invoke(): StudentCardOutcome<StudentCardEligibility> = repository.getEligibility()
}
