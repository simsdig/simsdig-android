package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.repository.LmsRepository

class GetAssignmentDetailUseCase(private val repository: LmsRepository) {
    operator fun invoke(assignmentId: String) = repository.getAssignmentDetail(assignmentId)
}
