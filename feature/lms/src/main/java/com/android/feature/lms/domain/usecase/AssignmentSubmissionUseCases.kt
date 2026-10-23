package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository

// Only call when no submission exists yet: the server answers 409 once it is turned in.
class CreateSubmissionDraftUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(assignmentId: String) = repository.createSubmissionDraft(assignmentId)
}

class SaveSubmissionTextUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String, textHtml: String) =
        repository.saveSubmissionText(submissionId, textHtml)
}

class AddSubmissionFileUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String, file: UploadFile) =
        repository.addSubmissionFile(submissionId, file)
}

class AddSubmissionLinkUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String, linkUrl: String) =
        repository.addSubmissionLink(submissionId, linkUrl)
}

class RemoveSubmissionAttachmentUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(attachmentId: String) = repository.removeSubmissionAttachment(attachmentId)
}

class SubmitSubmissionUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String) = repository.submitSubmission(submissionId)
}

class UnsubmitSubmissionUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String) = repository.unsubmitSubmission(submissionId)
}
