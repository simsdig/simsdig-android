package com.android.feature.letter.ui.revise

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.error.ApiErrorCode
import com.android.core.common.files.PickedFile
import com.android.core.common.time.SchoolTimeZone
import com.android.feature.letter.data.repository.LetterErrorCodes
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterDetail
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.detail.momentOf
import com.android.feature.letter.ui.detail.schoolDay
import com.android.feature.letter.ui.recipientQueries
import com.android.feature.letter.ui.request.form.FormAttachment
import com.android.feature.letter.ui.request.form.FormApplicant
import com.android.feature.letter.ui.request.form.RequestFormEditor
import com.android.feature.letter.ui.request.form.RequestFormState
import com.android.feature.letter.ui.request.form.RequestFormValidator
import com.android.feature.letter.ui.request.form.answersFrom
import com.android.feature.letter.ui.request.form.inlineRevisionNotes
import com.android.feature.letter.ui.request.form.isoDate
import com.android.feature.letter.ui.request.form.subjectOrDefault
import com.android.feature.letter.ui.request.form.toAttachments
import com.android.feature.letter.ui.request.form.toFieldValues
import com.android.feature.letter.ui.request.form.toHours
import com.android.feature.letter.ui.toRecipientOptions
import com.android.feature.letter.ui.upload.AttachmentUploader
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZoneId

class LetterReviseViewModel(
    private val getLetterDetailUseCase: GetLetterDetailUseCase,
    private val updateLetterUseCase: UpdateLetterUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase,
    uploader: AttachmentUploader,
    private val schoolTimeZone: SchoolTimeZone,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterReviseUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterReviseEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    // An older letter keeps the exact stamps it had when its dates are left alone, times of day included.
    private var originalBegin: String? = null
    private var originalEnd: String? = null
    // The zone the form's days were read in: one that arrives later must not restamp a date left alone.
    private var formZone: ZoneId = SchoolTimeZone.FALLBACK
    private var hadHours = false

    private val recipientSearch = MutableStateFlow("")

    val editor = RequestFormEditor(viewModelScope, _uiState, uploader) { message ->
        sendEffect(LetterReviseEffect.ShowToast(message, true))
    }

    init {
        searchRecipientsOnServer()
    }

    fun loadLetter(letterId: String) {
        currentLetterId = letterId
        loadLetterDetail(letterId)
    }

    fun searchRecipients(query: String) {
        recipientSearch.value = query
    }

    fun onFilesPicked(slot: String?, files: List<PickedFile>) = editor.addFiles(slot, files)

    fun showError(message: String) = sendEffect(LetterReviseEffect.ShowToast(message, true))

    fun navigateBack() = sendEffect(LetterReviseEffect.NavigateBack)

    private fun loadLetterDetail(id: String) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = getLetterDetailUseCase(id)) {
                is Resource.Success -> {
                    val letter = result.data
                    if (letter != null) {
                        applyLetter(letter)
                    } else {
                        _uiState.update { it.copy(isLoading = false, error = "Data surat tidak ditemukan") }
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                    showError(result.message ?: "Gagal memuat surat")
                }
                else -> {}
            }
        }
    }

    private fun applyLetter(letter: LetterDetail) {
        val type = letter.type
        val applicant = letter.applicant?.id?.let { FormApplicant(id = it, name = letter.applicant?.name.orEmpty()) }
        // Labelled from the letter itself, so a name past the first search page still shows.
        val recipients = letter.recipients
            ?.mapNotNull { person -> person.id?.let { DropdownOption(it, person.name.orEmpty()) } }
            ?.filter { it.value != applicant?.id }
            ?: emptyList()
        val attachments = letter.attachments.orEmpty().map {
            FormAttachment(
                fileName = it.key.substringAfterLast('/'),
                key = it.key,
                type = it.type,
                requirement = it.requirement?.takeIf { requirement -> requirement.isNotBlank() },
            )
        }
        formZone = schoolTimeZone.zone()
        val beginDate = datePart(letter.beginDate)
        val endDate = datePart(letter.endDate)
        originalBegin = letter.beginDate
        originalEnd = letter.endDate
        hadHours = letter.hours != null

        val revision = letter.history.orEmpty()
            .filter { it.status.equals(REVISION, ignoreCase = true) }
            .sortedBy { it.timestamp.orEmpty() }
            .lastOrNull()
        val items = revision?.items.orEmpty()

        val form = RequestFormState(
            type = type,
            legacyDated = type == null && beginDate.isNotEmpty(),
            subject = letter.subject.orEmpty(),
            reason = letter.reason.orEmpty(),
            answers = if (type != null) answersFrom(type, letter.fieldValues) else emptyMap(),
            beginDate = beginDate,
            endDate = endDate,
            useHours = type?.isDated == true && letter.hours != null,
            startTime = letter.hours?.startTime.orEmpty(),
            endTime = letter.hours?.endTime.orEmpty(),
            recipients = recipients,
            attachments = attachments,
            isPrinted = letter.isPrinted ?: false,
        )
        _uiState.update {
            it.copy(
                isLoading = false,
                error = null,
                applicant = applicant,
                form = form,
                errors = emptyMap(),
                tuNote = revision?.note?.takeIf { note -> note.isNotBlank() },
                tuItems = items,
                itemNotes = inlineRevisionNotes(type, items),
                studentOptions = emptyList(),
                recipientLetterType = type?.legacyType ?: LetterType.fromApiKey(letter.letterType),
            )
        }
    }

    fun submit() {
        val letterId = currentLetterId
        if (letterId == null) {
            showError("ID Surat tidak valid")
            return
        }
        var started = false
        // Claimed in one atomic step, so a double tap cannot start two requests.
        _uiState.update {
            started = !it.isSubmitting && !it.isLoading
            if (started) it.copy(isSubmitting = true, error = null) else it
        }
        if (!started) return

        val form = _uiState.value.form
        if (form.isUploading) {
            _uiState.update { it.copy(isSubmitting = false) }
            showError("Tunggu sampai unggahan selesai")
            return
        }
        if (!editor.validate()) {
            _uiState.update { it.copy(isSubmitting = false) }
            showError("Mohon lengkapi formulir dengan benar")
            return
        }

        val type = form.type
        val (beginDate, endDate) = if (form.datesRequired) stampsFor(form) else "" to ""
        val request = LetterActions(
            beginDate = beginDate,
            endDate = endDate,
            reason = form.reason.trim(),
            recipientIds = recipientIdsFor(form),
            attachments = form.toAttachments(),
            subject = if (type != null) form.subjectOrDefault() else form.subject.trim(),
            isPrinted = form.isPrinted,
            letterType = type?.legacyType?.name.orEmpty(),
            actions = RESUBMIT,
            // A typed letter sends its whole answers (they replace the stored ones); an older letter has none.
            fieldValues = if (type != null) form.toFieldValues() else null,
            hours = form.toHours(),
            // Hours the letter had and the form no longer asks for: "whole days again" is an explicit null.
            clearHours = hadHours && form.toHours() == null,
        )

        viewModelScope.launch {
            updateLetterUseCase(letterId, request).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isSubmitting = false, submitSuccess = true) }
                        sendEffect(LetterReviseEffect.ShowToast("Perbaikan surat berhasil dikirim"))
                        delay(1000)
                        sendEffect(LetterReviseEffect.NavigateBack)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        editor.reportServerError(result, "Gagal mengirim perbaikan")
                        // Someone else changed the request meanwhile: show what it is now.
                        if (ApiErrorCode.matches(result.code, LetterErrorCodes.CHANGED)) loadLetterDetail(letterId)
                    }
                    else -> {}
                }
            }
        }
    }

    // Applicant first (CR-741); a typed request that names no one sends none.
    private fun recipientIdsFor(form: RequestFormState): List<String> =
        if (!form.namesPeople) {
            emptyList()
        } else {
            (listOfNotNull(_uiState.value.applicant?.id) + form.recipients.map { it.value }).distinct()
        }

    // A stamp that is kept has a time of its own, so next to a new date the range can come out reversed or past the
    // server's limit although the days are fine. Both dates then go out as a new letter's do.
    private fun stampsFor(form: RequestFormState): Pair<String, String> {
        val begin = stampFor(form.beginDate, originalBegin)
        val end = stampFor(form.endDate, originalEnd)
        return if (isAccepted(begin, end)) begin to end else isoDate(form.beginDate) to isoDate(form.endDate)
    }

    private fun isAccepted(begin: String, end: String): Boolean {
        val from = momentOf(begin) ?: return true
        val until = momentOf(end) ?: return true
        return !until.isBefore(from) &&
            Duration.between(from, until) <= Duration.ofDays(RequestFormValidator.MAX_RANGE_DAYS)
    }

    private fun stampFor(date: String, original: String?): String =
        if (original != null && datePart(original) == date) original else isoDate(date)

    private fun datePart(iso: String?): String = schoolDay(iso, formZone)?.toString().orEmpty()

    // Waits for the letter: its type decides who may be named (Dispensasi lists students only, SG-221),
    // and its applicant is kept out of the options.
    private fun searchRecipientsOnServer() {
        viewModelScope.launch {
            recipientQueries(
                search = recipientSearch,
                letterType = _uiState.map { it.recipientLetterType }.filterNotNull()
            ).collectLatest { query ->
                if (!_uiState.value.form.namesPeople) return@collectLatest
                _uiState.update { it.copy(isSearchingRecipients = true) }
                val result = getListrecipientsUseCase(query.search, query.letterType)
                _uiState.update { it.copy(isSearchingRecipients = false) }
                when (result) {
                    is Resource.Success -> {
                        val options = (result.data ?: emptyList()).toRecipientOptions(_uiState.value.applicant?.id)
                        _uiState.update { it.copy(studentOptions = options) }
                    }
                    is Resource.Error -> {
                        Log.e("LetterReviseViewModel", "Error fetching recipients: ${result.message}")
                        _uiState.update { it.copy(studentOptions = emptyList()) }
                        showError(result.message ?: "Gagal memuat daftar penerima")
                    }
                    else -> {}
                }
            }
        }
    }

    private fun sendEffect(effect: LetterReviseEffect) {
        viewModelScope.launch { _effect.trySend(effect) }
    }

    private companion object {
        const val REVISION = "REVISION"
        const val RESUBMIT = "RESUBMIT"
    }
}
