package com.android.feature.lms.ui.assignmentdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.feature.lms.data.repository.LmsErrors
import com.android.feature.lms.domain.model.AssignmentDetail
import com.android.feature.lms.domain.model.LmsAttachment
import com.android.feature.lms.domain.model.Submission
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.model.UploadFile
import com.android.feature.lms.domain.usecase.AddSubmissionFileUseCase
import com.android.feature.lms.domain.usecase.AddSubmissionLinkUseCase
import com.android.feature.lms.domain.usecase.CreateSubmissionDraftUseCase
import com.android.feature.lms.domain.usecase.GetAssignmentDetailUseCase
import com.android.feature.lms.domain.usecase.RemoveSubmissionAttachmentUseCase
import com.android.feature.lms.domain.usecase.SaveSubmissionTextUseCase
import com.android.feature.lms.domain.usecase.SubmitSubmissionUseCase
import com.android.feature.lms.domain.usecase.UnsubmitSubmissionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AssignmentDetailViewModel(
    private val getAssignmentDetailUseCase: GetAssignmentDetailUseCase,
    private val createSubmissionDraft: CreateSubmissionDraftUseCase,
    private val saveSubmissionText: SaveSubmissionTextUseCase,
    private val addSubmissionFile: AddSubmissionFileUseCase,
    private val addSubmissionLink: AddSubmissionLinkUseCase,
    private val removeSubmissionAttachment: RemoveSubmissionAttachmentUseCase,
    private val submitSubmission: SubmitSubmissionUseCase,
    private val unsubmitSubmission: UnsubmitSubmissionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssignmentDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AssignmentDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var assignmentId: String = ""
    private var started = false

    private var syncedAnswer: String? = null

    // The debounce timer only, never the PATCH itself, so cancelling it can't sever a live request.
    private var autosaveTimer: Job? = null

    // Overlapping PATCHes could otherwise land out of order.
    private val saveLock = Mutex()

    fun load(assignmentId: String) {
        if (started) return
        started = true
        this.assignmentId = assignmentId
        fetch()
    }

    fun retry() = fetch()

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        fetch()
    }

    fun back() {
        _effect.trySend(AssignmentDetailEffect.NavigateBack)
    }

    fun onAnswerChange(text: String) {
        _uiState.update { it.copy(answerDraft = text) }
        if (!_uiState.value.isEditable) return
        autosaveTimer?.cancel()
        autosaveTimer = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            // Own job, so the next keystroke's cancel() only resets the countdown.
            viewModelScope.launch { persistAnswer() }
        }
    }

    fun flushAnswer() {
        if (!_uiState.value.isEditable) return
        autosaveTimer?.cancel()
        viewModelScope.launch { persistAnswer() }
    }

    fun pickFile(picked: PickedFile) {
        val type = SubmissionFileType.resolve(picked.mimeType, picked.name)
        val isAudio = type != null && SubmissionFileType.isAudio(type)
        val maxBytes = if (isAudio) SubmissionFileType.MAX_AUDIO_SIZE_BYTES else SubmissionFileType.MAX_SIZE_BYTES
        when {
            picked is PickedFile.Unreadable ->
                toast("File tidak bisa dibaca. Pastikan file tersedia di perangkat, lalu coba lagi.")

            type == null ->
                toast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}.")

            picked !is PickedFile.Read || picked.bytes.size > maxBytes -> toast(
                if (isAudio) "Ukuran audio melebihi ${SubmissionFileType.MAX_AUDIO_SIZE_LABEL}."
                else "Ukuran file melebihi ${SubmissionFileType.MAX_SIZE_LABEL}.",
            )

            else -> uploadAttachment(UploadFile(picked.bytes, picked.name ?: "jawaban", type))
        }
    }

    private fun uploadAttachment(file: UploadFile) {
        viewModelScope.launch {
            val submissionId = requireSubmissionId() ?: return@launch
            _uiState.update { it.copy(isUploadingAttachment = true) }
            val result = addSubmissionFile(submissionId, file)
            _uiState.update { it.copy(isUploadingAttachment = false) }
            val added = result.valueOrNull()
            if (added != null) appendAttachment(added) else fail(result.message ?: "Gagal menambah lampiran")
        }
    }

    fun addLink(rawUrl: String) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            toast("Tautan harus diawali http:// atau https://")
            return
        }
        viewModelScope.launch {
            val submissionId = requireSubmissionId() ?: return@launch
            _uiState.update { it.copy(isUploadingAttachment = true) }
            val result = addSubmissionLink(submissionId, url)
            _uiState.update { it.copy(isUploadingAttachment = false) }
            val added = result.valueOrNull()
            if (added != null) appendAttachment(added) else fail(result.message ?: "Gagal menambah tautan")
        }
    }

    fun removeAttachment(attachmentId: String) {
        if (attachmentId in _uiState.value.removingAttachmentIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(removingAttachmentIds = it.removingAttachmentIds + attachmentId) }
            val result = removeSubmissionAttachment(attachmentId)
            _uiState.update { state ->
                state.copy(
                    removingAttachmentIds = state.removingAttachmentIds - attachmentId,
                    assignment = if (result is Resource.Success) {
                        state.assignment?.withSubmission { submission ->
                            submission.copy(attachments = submission.attachments.filterNot { it.id == attachmentId })
                        }
                    } else {
                        state.assignment
                    },
                )
            }
            if (result !is Resource.Success) fail(result.message ?: "Gagal menghapus lampiran")
        }
    }

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            // Submit grades what the server already holds, so flush the pending autosave first.
            autosaveTimer?.cancel()
            if (!persistAnswer()) {
                _uiState.update { it.copy(isSubmitting = false) }
                return@launch
            }
            val submissionId = _uiState.value.assignment?.submission?.id ?: requireSubmissionId()
            if (submissionId == null) {
                _uiState.update { it.copy(isSubmitting = false) }
                return@launch
            }
            val result = submitSubmission(submissionId)
            val submitted = result.valueOrNull()
            _uiState.update { it.copy(isSubmitting = false) }
            if (submitted != null) {
                applySubmission(submitted)
                _effect.trySend(AssignmentDetailEffect.Celebrate)
            } else {
                fail(result.message ?: "Gagal mengumpulkan tugas")
            }
        }
    }

    fun unsubmit() {
        val submissionId = _uiState.value.assignment?.submission?.id ?: return
        if (!_uiState.value.canUnsubmit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val result = unsubmitSubmission(submissionId)
            val withdrawn = result.valueOrNull()
            _uiState.update { it.copy(isSubmitting = false) }
            if (withdrawn != null) {
                applySubmission(withdrawn)
                toast("Pengumpulan dibatalkan. Kamu bisa mengubah jawaban.")
            } else {
                toast(result.message ?: "Gagal membatalkan pengumpulan")
            }
        }
    }

    private fun fetch() {
        viewModelScope.launch {
            getAssignmentDetailUseCase(assignmentId).collect { resource ->
                when (resource) {
                    is Resource.Loading ->
                        _uiState.update { it.copy(isLoading = it.assignment == null, error = null) }

                    is Resource.Success -> {
                        // A refresh must not erase edits typed and not yet saved.
                        val fromServer = SubmissionAnswerText.toPlain(resource.data?.submission?.textContent)
                        val hasUnsavedEdits = syncedAnswer != null && _uiState.value.answerDraft != syncedAnswer
                        syncedAnswer = fromServer
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                assignment = resource.data,
                                answerDraft = if (hasUnsavedEdits) state.answerDraft else fromServer,
                                error = null,
                                isUnavailable = false,
                            )
                        }
                    }

                    // Also on a refresh: the assignment shown a moment ago is gone for this student now.
                    is Resource.Error -> _uiState.update {
                        if (LmsErrors.isUnavailable(resource.code)) {
                            autosaveTimer?.cancel()
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                assignment = null,
                                error = resource.message,
                                isUnavailable = true,
                            )
                        } else {
                            it.copy(isLoading = false, isRefreshing = false, error = resource.message)
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    // False = the save failed. Serialized, so submit waits out a running save.
    private suspend fun persistAnswer(): Boolean = saveLock.withLock {
        val draft = _uiState.value.answerDraft
        // Gone for this student: a save would only start a new draft the server refuses.
        if (_uiState.value.isUnavailable) return@withLock false
        if (draft == syncedAnswer) return@withLock true
        val submissionId = requireSubmissionId() ?: return@withLock false

        _uiState.update { it.copy(isSavingAnswer = true) }
        val result = saveSubmissionText(submissionId, SubmissionAnswerText.toHtml(draft))
        _uiState.update { it.copy(isSavingAnswer = false) }

        val saved = result.valueOrNull()
        if (saved == null) {
            fail(result.message ?: "Gagal menyimpan jawaban")
            return@withLock false
        }
        syncedAnswer = draft
        // Never take the server's text back: the student may have kept typing during the PATCH.
        applySubmission(saved, keepDraft = true)
        true
    }

    // The DRAFT is created on the first real edit, so merely opening a tugas never writes.
    private suspend fun requireSubmissionId(): String? {
        _uiState.value.assignment?.submission?.id?.let { return it }
        val result = createSubmissionDraft(assignmentId)
        val draft = result.valueOrNull()
        if (draft == null) {
            fail(result.message ?: "Gagal menyiapkan pengumpulan")
            return null
        }
        // On a group assignment a teammate may have started it since the load, so the reply can
        // already hold their answer: show it unless the student has typed over it.
        applySubmission(draft, keepDraft = _uiState.value.answerDraft != syncedAnswer)
        return draft.id
    }

    private fun appendAttachment(attachment: LmsAttachment) {
        _uiState.update { state ->
            state.copy(
                assignment = state.assignment?.withSubmission { it.copy(attachments = it.attachments + attachment) },
            )
        }
    }

    // [keepDraft] leaves the editor alone for writes that raced the student's typing.
    private fun applySubmission(submission: Submission, keepDraft: Boolean = false) {
        val fromServer = SubmissionAnswerText.toPlain(submission.textContent)
        if (!keepDraft) syncedAnswer = fromServer
        _uiState.update { state ->
            state.copy(
                assignment = state.assignment?.copy(submission = submission),
                answerDraft = if (keepDraft) state.answerDraft else fromServer,
            )
        }
    }

    // E-160004 locks the form and toasts once, so autosave does not repeat the same toast.
    private fun fail(message: String) {
        if (!LmsErrors.isDeadlineClosed(message)) return toast(message)
        if (_uiState.value.isClosedByServer) return
        autosaveTimer?.cancel()
        _uiState.update { it.copy(isClosedByServer = true) }
        toast(LmsErrors.DEADLINE_CLOSED)
    }

    private fun toast(message: String) {
        _effect.trySend(AssignmentDetailEffect.ShowToast(message))
    }

    private companion object {
        const val AUTOSAVE_DELAY_MS = 1_200L
    }
}

private fun AssignmentDetail.withSubmission(transform: (Submission) -> Submission): AssignmentDetail =
    submission?.let { copy(submission = transform(it)) } ?: this

private fun <T> Resource<T>.valueOrNull(): T? = (this as? Resource.Success)?.data
