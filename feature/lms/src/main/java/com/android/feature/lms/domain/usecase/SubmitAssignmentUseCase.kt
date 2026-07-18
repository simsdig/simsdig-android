package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository

class SubmitAssignmentUseCase(private val repository: LmsRepository) {
    operator fun invoke(assignmentId: String, submissionId: String?, file: UploadFile) =
        repository.submitAssignment(assignmentId, submissionId, file)
}
