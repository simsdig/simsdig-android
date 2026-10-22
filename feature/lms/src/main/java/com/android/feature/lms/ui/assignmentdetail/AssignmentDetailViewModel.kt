package com.android.feature.lms.ui.assignmentdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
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

    /** The answer as the server last confirmed it, in editor form. Null until the first read lands. */
    private var syncedAnswer: String? = null

    /** The debounce timer only — never the PATCH itself, so cancelling it can't sever a live request. */
    private var autosaveTimer: Job? = null

    /** Serializes saves: two overlapping PATCHes could otherwise land out of order. */
    private val saveLock = Mutex()

    fun load(assignmentId: String) {
        if (started) return
        started = true
        this.assignmentId = assignmentId
        fetch()
    }

    fun retry() = fetch()

    /** Pull-to-refresh: re-fetch this assignment (and the student's submission). */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        fetch()
    }

    fun back() {
        _effect.trySend(AssignmentDetailEffect.NavigateBack)
    }

    // ---- Answer text ----

    /**
     * Typing is autosaved on a debounce rather than behind a save button: the answer lives on a
     * server-side draft, and a student who backs out mid-sentence should still find their work.
     */
    fun onAnswerChange(text: String) {
        _uiState.update { it.copy(answerDraft = text) }
        if (!_uiState.value.isEditable) return
        autosaveTimer?.cancel()
        autosaveTimer = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            // Once the timer elapses the save is committed to its own job, so the next keystroke's
            // cancel() only resets the countdown.
            viewModelScope.launch { persistAnswer() }
        }
    }

    /**
     * Save straight away instead of waiting out the debounce. Called when the screen stops, so work
     * typed just before the student switches apps is not left sitting in a pending timer.
     */
    fun flushAnswer() {
        if (!_uiState.value.isEditable) return
        autosaveTimer?.cancel()
        viewModelScope.launch { persistAnswer() }
    }

    // ---- Attachments ----

    fun pickFile(bytes: ByteArray, fileName: String, mimeType: String) {
        val normalized = SubmissionFileType.normalize(mimeType)
        when {
            !SubmissionFileType.isAllowed(normalized) ->
                toast("Format file tidak didukung. Unggah ${SubmissionFileType.LABEL}.")

            bytes.size > SubmissionFileType.MAX_SIZE_BYTES ->
                toast("Ukuran file melebihi ${SubmissionFileType.MAX_SIZE_LABEL}.")

            else -> uploadAttachment(UploadFile(bytes, fileName, normalized))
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

    // ---- Turn in / withdraw ----

    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            // Flush the debounce first: submitting grades whatever the server already holds, so an
            // answer still sitting in the pending autosave would be lost.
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

    /** Take the turn-in back so it can be edited again. Only offered while the deadline is still open. */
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

    // ---- internals ----

    private fun fetch() {
        viewModelScope.launch {
            getAssignmentDetailUseCase(assignmentId).collect { resource ->
                when (resource) {
                    is Resource.Loading ->
                        _uiState.update { it.copy(isLoading = it.assignment == null, error = null) }

                    is Resource.Success -> {
                        // The server's answer normally wins, but not over edits the student has typed
                        // and not yet saved — a pull-to-refresh mid-sentence must not erase them.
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
                            )
                        }
                    }

                    is Resource.Error ->
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }

                    else -> Unit
                }
            }
        }
    }

    /**
     * PATCHes the draft answer when it differs from the server's copy. False = the save failed.
     * Serialized, so a caller that needs the answer on the server (submit) waits out any save already
     * running and then finds nothing left to do.
     */
    private suspend fun persistAnswer(): Boolean = saveLock.withLock {
        val draft = _uiState.value.answerDraft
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
        // Keep the server's attachments/status but never its text: the student may have kept typing
        // while the PATCH was in flight.
        applySubmission(saved, keepDraft = true)
        true
    }

    /**
     * The submission id, creating the server-side DRAFT on first use. Creation is deferred to the
     * first real edit rather than done on open, so merely reading a tugas never writes.
     */
    private suspend fun requireSubmissionId(): String? {
        _uiState.value.assignment?.submission?.id?.let { return it }
        val result = createSubmissionDraft(assignmentId)
        val draft = result.valueOrNull()
        if (draft == null) {
            fail(result.message ?: "Gagal menyiapkan pengumpulan")
            return null
        }
        applySubmission(draft, keepDraft = true)
        return draft.id
    }

    private fun appendAttachment(attachment: LmsAttachment) {
        _uiState.update { state ->
            state.copy(
                assignment = state.assignment?.withSubmission { it.copy(attachments = it.attachments + attachment) },
            )
        }
    }

    /**
     * Replace the local submission with the server's fresh copy after a write. [keepDraft] leaves the
     * editor alone for writes that raced the student's typing (autosave, draft creation).
     */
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

    /**
     * A write the server refused. A closed deadline (E-160004) is not a one-off failure: an older
     * school backend still closes a RETURNED submission at the deadline, so the form locks and says
     * so once, rather than letting every autosave raise the same toast again.
     */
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
        /** Matches iOS's 1.2s idle window — long enough not to PATCH on every keystroke. */
        const val AUTOSAVE_DELAY_MS = 1_200L
    }
}

/** Edit the student's own submission in place; a no-op when they have not started one yet. */
private fun AssignmentDetail.withSubmission(transform: (Submission) -> Submission): AssignmentDetail =
    submission?.let { copy(submission = transform(it)) } ?: this

/**
 * The payload of a successful call, or null. `Resource.data` is declared nullable on the base class
 * even though only `Success` ever carries one, so every read would otherwise need the same two checks.
 */
private fun <T> Resource<T>.valueOrNull(): T? = (this as? Resource.Success)?.data
