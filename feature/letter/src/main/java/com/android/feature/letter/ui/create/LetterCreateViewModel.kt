package com.android.feature.letter.ui.create

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.letter.domain.model.CreateLetter
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.usecase.CreateLetterUseCase
import com.android.feature.letter.domain.usecase.GetAvailableLetterTypesUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.GetUserLettersUseCase
import com.android.feature.letter.ui.components.DropdownOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class LetterCreateViewModel(
    private val createLetterUseCase: CreateLetterUseCase,
    private val getUserLettersUseCase: GetUserLettersUseCase,
    private val getAvailableLetterTypesUseCase: GetAvailableLetterTypesUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val uploadOkHttpClient: OkHttpClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        initializeOptions()
    }

    fun updateLetterType(type: LetterType) {
        val currentDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        val isExitPermit = type == LetterType.EXIT_PERMIT

        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    letterType = type,
                    startDate = if (isExitPermit) currentDate else it.formState.startDate,
                    endDate = if (isExitPermit) currentDate else it.formState.endDate
                ),
                formErrors = it.formErrors.copy(
                    letterType = null,
                    // Whether a second name is needed is a property of the type, so a refusal
                    // raised under the old one must not outlive the switch.
                    cc = if (type.requiresSecondName) it.formErrors.cc else null
                )
            )
        }
    }

    fun updateTitle(title: String) {
        val titleError =
            if (title.isNotEmpty() && title.length < 3) "Minimal 3 karakter" else null
        _uiState.update {
            it.copy(
                formState = it.formState.copy(title = title),
                formErrors = it.formErrors.copy(title = titleError)
            )
        }
    }

    fun updateDescription(description: String) {
        val wordCount =
            description.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
        val error = if (wordCount > 100) "Maksimal 100 kata" else null

        _uiState.update {
            it.copy(
                formState = it.formState.copy(description = description),
                formErrors = it.formErrors.copy(description = error)
            )
        }
    }

    fun updateCcList(ccList: List<String>) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(ccList = ccList),
                formErrors = it.formErrors.copy(cc = if (ccList.isEmpty()) it.formErrors.cc else null)
            )
        }
    }

    fun updateIsPrinted(isPrinted: Boolean) {
        _uiState.update {
            it.copy(formState = it.formState.copy(isPrinted = isPrinted))
        }
    }

    fun showStartDatePicker() {
        _uiState.update { it.copy(isStartDatePickerVisible = true) }
    }

    fun showEndDatePicker() {
        _uiState.update { it.copy(isEndDatePickerVisible = true) }
    }

    fun showStartTimePicker() {
        _uiState.update { it.copy(isStartTimePickerVisible = true) }
    }

    fun showEndTimePicker() {
        _uiState.update { it.copy(isEndTimePickerVisible = true) }
    }

    fun dismissDatePicker() {
        _uiState.update {
            it.copy(
                isStartDatePickerVisible = false,
                isEndDatePickerVisible = false
            )
        }
    }

    fun dismissTimePicker() {
        _uiState.update {
            it.copy(
                isStartTimePickerVisible = false,
                isEndTimePickerVisible = false
            )
        }
    }

    fun selectStartDate(date: String) {
        _uiState.update {
            val newDate = date
            val endDate = it.formState.endDate
            val dateError = validateDateLogic(newDate, endDate)

            it.copy(
                formState = it.formState.copy(startDate = newDate),
                formErrors = it.formErrors.copy(
                    startDate = null,
                    endDate = dateError
                ),
                isStartDatePickerVisible = false
            )
        }
    }

    fun selectEndDate(date: String) {
        _uiState.update {
            val startDate = it.formState.startDate
            val newDate = date
            val dateError = validateDateLogic(startDate, newDate)

            it.copy(
                formState = it.formState.copy(endDate = newDate),
                formErrors = it.formErrors.copy(endDate = dateError),
                isEndDatePickerVisible = false
            )
        }
    }

    fun selectStartTime(time: String) {
        _uiState.update {
            val newTime = time
            val endTime = it.formState.endTime
            val timeError = validateTimeLogic(newTime, endTime)

            it.copy(
                formState = it.formState.copy(startTime = newTime),
                formErrors = it.formErrors.copy(
                    startTime = null,
                    endTime = timeError
                ),
                isStartTimePickerVisible = false
            )
        }
    }

    fun selectEndTime(time: String) {
        _uiState.update {
            val startTime = it.formState.startTime
            val newTime = time
            val timeError = validateTimeLogic(startTime, newTime)

            it.copy(
                formState = it.formState.copy(endTime = newTime),
                formErrors = it.formErrors.copy(endTime = timeError),
                isEndTimePickerVisible = false
            )
        }
    }

    fun pickAttachment(file: ByteArray, fileName: String, mimeType: String) {
        if (_uiState.value.formState.attachments.size >= MAX_LETTER_ATTACHMENTS) {
            sendEffect(LetterCreateEffect.ShowToast("Maksimal $MAX_LETTER_ATTACHMENTS lampiran", true))
            return
        }
        _uiState.update { it.copy(isUploadingAttachment = true) }
        uploadAttachment(file, fileName, mimeType)
    }

    fun removeAttachment(index: Int) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    attachments = it.formState.attachments.filterIndexed { i, _ -> i != index }
                )
            )
        }
    }

    fun showValidationError(message: String) {
        sendEffect(LetterCreateEffect.ShowToast(message, true))
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun navigateBack() = sendEffect(LetterCreateEffect.NavigateBack)

    private fun uploadAttachment(file: ByteArray, fileName: String, mimeType: String) {
        viewModelScope.launch {
            val fileSize = file.size.toLong()
            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = fileSize,
                type = "LETTER",
                fileType = mimeType,
            )

            createPresignedUrlUseCase(reqPresigned).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isUploadingAttachment = true) }
                    }

                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        // Staged key (CR-498) sent back to the letter create/resubmit request so
                        // the server can promote it — reverses AND-55's previewUrl-only contract.
                        val key = resource.data?.key
                        if (uploadUrl != null && key != null) {
                            val uploadSuccess = uploadFileToUrl(uploadUrl, file, mimeType)
                            if (uploadSuccess) {
                                val attachment = LetterAttachmentForm(
                                    fileName = fileName,
                                    key = key,
                                    type = LetterAttachment.typeFromMimeType(mimeType)
                                )
                                _uiState.update {
                                    it.copy(
                                        isUploadingAttachment = false,
                                        formState = it.formState.copy(
                                            attachments = it.formState.attachments + attachment
                                        )
                                    )
                                }
                                sendEffect(LetterCreateEffect.ShowToast("Berhasil mengupload lampiran"))
                            } else {
                                handleUploadError("Gagal mengupload file ke server")
                            }
                        } else {
                            handleUploadError("Gagal mendapatkan URL upload")
                        }
                    }

                    is Resource.Error -> {
                        handleUploadError(resource.message ?: "Gagal menyiapkan upload")
                    }
                    else -> {}
                }
            }
        }
    }

    private suspend fun getListRecipients() {
        when (val result = getListrecipientsUseCase()) {
            is Resource.Success -> {
                val recipients = result.data ?: emptyList()
                val applicantId = _uiState.value.applicant?.id
                val recipientOptions = recipients.mapNotNull { recipient ->
                    if (recipient.id != null && recipient.name != null) {
                        DropdownOption(recipient.id!!, recipient.name!!)
                    } else {
                        null
                    }
                    // The applicant is already the locked first name — offering them here would
                    // only let the same person be named twice.
                }.filter { it.value != applicantId }

                _uiState.update {
                    it.copy(studentOptions = recipientOptions)
                }
            }
            is Resource.Error -> {
                Log.e("LetterCreateViewModel", "Error fetching recipients: ${result.message}")
                sendEffect(LetterCreateEffect.ShowToast(result.message ?: "Gagal memuat daftar penerima", true))
            }
            else -> {}
        }
    }

    /**
     * Reads whoever is signed in — they are the applicant, and the letter's first name.
     *
     * A read that fails leaves [LetterCreateUiState.applicant] null: the form then shows no locked
     * chip and sends only the other names, which the server still accepts (it writes the applicant
     * in itself). The per-type "someone besides the applicant" rule counts that same other-names
     * list, so it says the same thing either way.
     */
    private suspend fun loadApplicant() {
        getCurrentUserUseCase().collect { resource ->
            if (resource is Resource.Success) {
                val user = resource.data?.user ?: return@collect
                _uiState.update { it.copy(applicant = LetterApplicant(id = user.id, name = user.name)) }
            }
        }
    }

    private suspend fun uploadFileToUrl(
        url: String,
        file: ByteArray,
        mimeType: String,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentType = mimeType.ifEmpty { "application/octet-stream" }
            val requestBody = file.toRequestBody(contentType.toMediaTypeOrNull())

            val request = Request.Builder()
                .url(url)
                .put(requestBody)
                .addHeader("Content-Type", contentType)
                .build()

            val response = uploadOkHttpClient.newCall(request).execute()
            response.use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }

    private fun handleUploadError(message: String) {
        _uiState.update { it.copy(isUploadingAttachment = false) }
        sendEffect(LetterCreateEffect.ShowToast(message, true))
    }

    private fun initializeOptions() {
        viewModelScope.launch {
            val availableTypes = getAvailableLetterTypesUseCase()
            Log.d("LetterCreateVM", "initializeOptions: availableTypes.size=${availableTypes.size}")

            val typeOptions = availableTypes.map { type ->
                DropdownOption(type, type.label)
            }

            _uiState.update {
                it.copy(
                    letterTypeOptions = typeOptions
                )
            }

            // Who the applicant is has to be known before the picker is built — the options are
            // the candidate list with them taken out of it.
            loadApplicant()
            getListRecipients()
        }
    }

    private fun parseDate(dateStr: String): LocalDate? {
        return try {
            LocalDate.parse(dateStr, DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        } catch (e: Exception) {
            null
        }
    }

    private fun validateDateLogic(startDate: String, endDate: String): String? {
        if (startDate.isNotBlank() && endDate.isNotBlank()) {
            val start = parseDate(startDate)
            val end = parseDate(endDate)
            if (start != null && end != null) {
                if (end.isBefore(start)) {
                    return "Tanggal selesai tidak boleh kurang dari tanggal mulai"
                }
                if (ChronoUnit.DAYS.between(start, end) > 90) {
                    return "Rentang tanggal maksimal 90 hari"
                }
            }
        }
        return null
    }

    private fun validateForm(): Boolean {
        val formState = _uiState.value.formState
        val type = formState.letterType

        val dateRequired = type == LetterType.DISPENSATION ||
                type == LetterType.DUTY_ASSIGNMENT ||
                type == LetterType.EXIT_PERMIT ||
                type == LetterType.CUSTOM

        val timeRequired = type == LetterType.EXIT_PERMIT || type == LetterType.CUSTOM

        val dateError =
            if (dateRequired) validateDateLogic(formState.startDate, formState.endDate) else null

        val timeError =
            if (timeRequired) validateTimeLogic(formState.startTime, formState.endTime) else null

        val errors = LetterFormErrors(
            letterType = if (formState.letterType == null) "Pilih jenis surat" else null,
            title = when {
                formState.title.isBlank() -> "Judul surat wajib diisi"
                formState.title.length < 3 -> "Judul minimal 3 karakter"
                else -> null
            },
            description = when {
                formState.description.isBlank() -> "Keterangan wajib diisi"
                formState.description.trim().split("\\s+".toRegex())
                    .count { it.isNotEmpty() } > 100 -> "Maksimal 100 kata"

                else -> null
            },
            startDate = if (dateRequired && formState.startDate.isBlank()) "Tanggal mulai wajib diisi" else null,
            endDate = if (dateRequired && formState.endDate.isBlank()) "Tanggal selesai wajib diisi" else dateError,
            startTime = if (timeRequired && formState.startTime.isBlank()) "Waktu mulai wajib diisi" else null,
            endTime = if (timeRequired && formState.endTime.isBlank()) "Waktu selesai wajib diisi" else timeError,
            attachment = if (formState.attachments.isEmpty()) "Lampiran pendukung wajib diunggah" else null,
            // The applicant alone satisfies `recipientIds`, so the only thing left to check is
            // whether this type needs a second person (CR-742) — and `ccList` is exactly the
            // names besides them.
            cc = if (type?.requiresSecondName == true && formState.ccList.isEmpty()) {
                SECOND_NAME_REQUIRED
            } else {
                null
            }
        )

        _uiState.update { it.copy(formErrors = errors) }

        return errors.letterType == null &&
                errors.title == null &&
                errors.description == null &&
                errors.startDate == null &&
                errors.endDate == null &&
                errors.startTime == null &&
                errors.endTime == null &&
                errors.attachment == null &&
                errors.cc == null
    }

    private fun validateTimeLogic(startTime: String, endTime: String): String? {
        if (startTime.isNotBlank() && endTime.isNotBlank()) {
            try {
                val start = LocalTime.parse(startTime)
                val end = LocalTime.parse(endTime)
                if (end.isBefore(start)) {
                    return "Waktu kembali tidak boleh kurang dari waktu mulai"
                }
            } catch (e: Exception) {
                return null
            }
        }
        return null
    }

    fun submit() {
        if (_uiState.value.isSubmitting) return

        _uiState.update { it.copy(isSubmitting = true, error = null) }

        if (!validateForm()) {
            _uiState.update { it.copy(isSubmitting = false) }
            sendEffect(LetterCreateEffect.ShowToast("Mohon lengkapi formulir dengan benar", true))
            return
        }

        viewModelScope.launch {
            try {
                val formState = _uiState.value.formState

                val beginDateIso = formatToIsoDate(formState.startDate, formState.startTime)
                val endDateIso = formatToIsoDate(formState.endDate, formState.endTime)

                val req = CreateLetter(
                    beginDate = beginDateIso,
                    reason = formState.description,
                    recipientIds = recipientIdsFor(formState),
                    attachments = formState.attachments.map { LetterAttachment(type = it.type, key = it.key) },
                    endDate = endDateIso,
                    subject = formState.title,
                    isPrinted = formState.isPrinted,
                    letterType = formState.letterType?.name ?: ""
                )

                createLetterUseCase(req).collect { result ->
                    when (result) {
                        is Resource.Loading -> {
                            _uiState.update { it.copy(isSubmitting = true) }
                        }
                        is Resource.Success -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    submitSuccess = true
                                )
                            }
                            sendEffect(LetterCreateEffect.ShowToast("Surat berhasil diajukan"))
                            sendEffect(LetterCreateEffect.NavigateBack)
                        }
                        is Resource.Error -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    error = result.message ?: "Gagal mengirim pengajuan",
                                    formErrors = it.formErrors.withServerErrors(result.fieldErrors)
                                )
                            }
                            sendEffect(LetterCreateEffect.ShowToast(result.message ?: "Terjadi kesalahan", true))
                        }

                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        error = e.message ?: "Gagal mengirim pengajuan"
                    )
                }
                sendEffect(LetterCreateEffect.ShowToast(e.message ?: "Terjadi kesalahan", true))
            }
        }
    }

    /**
     * The names the letter carries, applicant first (CR-741).
     *
     * The server strips the applicant's id out of whatever arrives and writes them in front anyway,
     * so sending them is not what makes the row correct — sending them is what keeps the array the
     * form validates and the array it submits the same list.
     */
    private fun recipientIdsFor(formState: LetterFormState): List<String> =
        (listOfNotNull(_uiState.value.applicant?.id) + formState.ccList).distinct()

    private fun formatToIsoDate(dateStr: String, timeStr: String?): String {
        return try {
            if (dateStr.isBlank()) return ""

            val timePart = if (!timeStr.isNullOrBlank()) {
                "${timeStr}:00.000"
            } else {
                "00:00:00.000"
            }

            "${dateStr}T${timePart}Z"
        } catch (e: Exception) {
            ""
        }
    }

    private fun sendEffect(effect: LetterCreateEffect) {
        viewModelScope.launch {
            _effect.trySend(effect)
        }
    }
}
