package com.android.feature.letter.ui.create

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetRequestTypesUseCase
import com.android.feature.letter.ui.recipientQueries
import com.android.feature.letter.ui.request.form.FormApplicant
import com.android.feature.letter.ui.request.form.RequestFormEditor
import com.android.feature.letter.ui.request.form.RequestFormState
import com.android.feature.letter.ui.request.form.isoDate
import com.android.feature.letter.ui.request.form.subjectOrDefault
import com.android.feature.letter.ui.request.form.toAttachments
import com.android.feature.letter.ui.request.form.toFieldValues
import com.android.feature.letter.ui.request.form.toHours
import com.android.feature.letter.ui.toRecipientOptions
import com.android.feature.letter.ui.upload.AttachmentUploader
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LetterCreateViewModel(
    private val createLetterUseCase: CreateLetterUseCase,
    private val getRequestTypesUseCase: GetRequestTypesUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    uploader: AttachmentUploader,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private val recipientSearch = MutableStateFlow("")

    val editor = RequestFormEditor(viewModelScope, _uiState, uploader) { message ->
        sendEffect(LetterCreateEffect.ShowToast(message, true))
    }

    init {
        loadTypes()
        viewModelScope.launch {
            // The applicant must be known first: the picker options exclude them.
            loadApplicant()
            searchRecipientsOnServer()
        }
    }

    fun loadTypes() {
        _uiState.update { it.copy(isLoadingTypes = true, typesError = null) }
        viewModelScope.launch {
            when (val result = getRequestTypesUseCase()) {
                is Resource.Success ->
                    _uiState.update { it.copy(isLoadingTypes = false, types = result.data.orEmpty()) }
                is Resource.Error ->
                    _uiState.update { it.copy(isLoadingTypes = false, typesError = result.message ?: "Gagal memuat jenis surat") }
                else -> {}
            }
        }
    }

    fun selectType(type: RequestType) {
        editor.discardUploads()
        _uiState.update {
            it.copy(
                step = CreateStep.FORM,
                form = RequestFormState(type = type),
                errors = emptyMap(),
                studentOptions = emptyList(),
            )
        }
        recipientSearch.value = ""
    }

    /** Back from the form returns to the picker; from the picker it leaves the screen. */
    fun onBack() {
        if (_uiState.value.step == CreateStep.FORM && !_uiState.value.isSubmitting) {
            editor.discardUploads()
            _uiState.update { it.copy(step = CreateStep.PICKER, form = RequestFormState(), errors = emptyMap()) }
        } else if (_uiState.value.step == CreateStep.PICKER) {
            sendEffect(LetterCreateEffect.NavigateBack)
        }
    }

    fun searchRecipients(query: String) {
        recipientSearch.value = query
    }

    fun onFilesPicked(slot: String?, files: List<PickedFile>) = editor.addFiles(slot, files)

    fun showError(message: String) = sendEffect(LetterCreateEffect.ShowToast(message, true))

    fun submit() {
        var started = false
        // Claimed in one atomic step, so a double tap cannot start two requests.
        _uiState.update {
            started = !it.isSubmitting && it.step == CreateStep.FORM
            if (started) it.copy(isSubmitting = true) else it
        }
        if (!started) return

        val form = _uiState.value.form
        val type = form.type
        if (type == null || form.isUploading) {
            _uiState.update { it.copy(isSubmitting = false) }
            if (form.isUploading) showError("Tunggu sampai unggahan selesai")
            return
        }
        if (!editor.validate()) {
            _uiState.update { it.copy(isSubmitting = false) }
            showError("Mohon lengkapi formulir dengan benar")
            return
        }

        val request = CreateLetter(
            letterTypeId = type.id,
            subject = form.subjectOrDefault(),
            reason = form.reason.trim(),
            fieldValues = form.toFieldValues(),
            attachments = form.toAttachments(),
            beginDate = if (form.datesRequired) isoDate(form.beginDate) else "",
            endDate = if (form.datesRequired) isoDate(form.endDate) else "",
            hours = form.toHours(),
            recipientIds = recipientIdsFor(form),
            isPrinted = form.isPrinted,
        )

        viewModelScope.launch {
            createLetterUseCase(request).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isSubmitting = false, submitSuccess = true) }
                        sendEffect(LetterCreateEffect.ShowToast("Surat berhasil diajukan"))
                        sendEffect(LetterCreateEffect.NavigateBack)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        editor.reportServerError(result, "Gagal mengirim pengajuan")
                    }
                    else -> {}
                }
            }
        }
    }

    // Applicant first (CR-741); only a type that names people carries the list, any other names its applicant alone.
    private fun recipientIdsFor(form: RequestFormState): List<String> =
        if (!form.namesPeople) {
            emptyList()
        } else {
            (listOfNotNull(_uiState.value.applicant?.id) + form.recipients.map { it.value }).distinct()
        }

    // Re-asked on every query and type: Dispensasi lists students only (SG-221).
    private suspend fun searchRecipientsOnServer() {
        recipientQueries(
            search = recipientSearch,
            letterType = _uiState.map { state -> state.form.type?.legacyType },
        ).collectLatest { query ->
            if (!_uiState.value.form.namesPeople || _uiState.value.form.type == null) return@collectLatest
            _uiState.update { it.copy(isSearchingRecipients = true) }
            val result = getListrecipientsUseCase(query.search, query.letterType)
            _uiState.update { it.copy(isSearchingRecipients = false) }
            when (result) {
                is Resource.Success -> {
                    val options = (result.data ?: emptyList()).toRecipientOptions(_uiState.value.applicant?.id)
                    _uiState.update { it.copy(studentOptions = options) }
                }
                is Resource.Error -> {
                    Log.e("LetterCreateViewModel", "Error fetching recipients: ${result.message}")
                    _uiState.update { it.copy(studentOptions = emptyList()) }
                    showError(result.message ?: "Gagal memuat daftar penerima")
                }
                else -> {}
            }
        }
    }

    // A failed read leaves applicant null; the server still adds the applicant itself.
    private suspend fun loadApplicant() {
        getCurrentUserUseCase().collect { resource ->
            if (resource is Resource.Success) {
                val user = resource.data?.user ?: return@collect
                _uiState.update { it.copy(applicant = FormApplicant(id = user.id, name = user.name)) }
            }
        }
    }

    private fun sendEffect(effect: LetterCreateEffect) {
        viewModelScope.launch { _effect.trySend(effect) }
    }
}
