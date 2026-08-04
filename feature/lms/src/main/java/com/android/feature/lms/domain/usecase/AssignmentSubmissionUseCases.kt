package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.repository.LmsRepository

/*
 * The student's turn-in, one use case per step. They are grouped in a single file because they are
 * one flow over one server-side DRAFT — a submission is edited in place (answer text, attachments)
 * and only then submitted, so the steps are read together far more often than apart.
 */

/** Opens the caller's DRAFT, creating it on first edit. Only call it when no submission exists yet. */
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

/** Withdraw a turn-in back to DRAFT — the student's own "belum jadi dikumpulkan". */
class UnsubmitSubmissionUseCase(private val repository: LmsRepository) {
    suspend operator fun invoke(submissionId: String) = repository.unsubmitSubmission(submissionId)
}
