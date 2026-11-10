package com.android.feature.letter.ui.revise

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.letter.ui.create.letterAttachmentRefusal
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.recipientQueries
import com.android.feature.letter.ui.toRecipientOptions
import com.android.feature.letter.ui.create.LetterApplicant
import com.android.feature.letter.ui.create.LetterAttachmentForm
import com.android.feature.letter.ui.create.LetterFormErrors
import com.android.feature.letter.ui.create.LetterFormState
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENTS
import com.android.feature.letter.ui.create.withServerErrors
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

class LetterReviseViewModel(
    private val getLetterDetailUseCase: GetLetterDetailUseCase,
    private val updateLetterUseCase: UpdateLetterUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase,
    private val uploadOkHttpClient: OkHttpClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterReviseUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterReviseEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    private val recipientSearch = MutableStateFlow("")

    init {
        searchRecipientsOnServer()
    }

    fun loadLetter(letterId: String) {
        currentLetterId = letterId
        loadLetterDetail(letterId)
    }

    fun updateTitle(title: String) {
        val titleError = if (title.isNotEmpty() && title.length < 3) "Minimal 3 karakter" else null
        _uiState.update {
            it.copy(
                formState = it.formState.copy(title = title),
                formErrors = it.formErrors.copy(title = titleError)
            )
        }
    }

    fun updateDescription(description: String) {
        val wordCount = description.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
        val error = if (wordCount > 100) "Maksimal 100 kata" else null

        _uiState.update {
            it.copy(
                formState = it.formState.copy(description = description),
                formErrors = it.formErrors.copy(description = error)
            )
        }
    }

    fun searchRecipients(query: String) {
        recipientSearch.value = query
    }

    fun updateCcList(ccList: List<DropdownOption<String>>) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(ccList = ccList),
                formErrors = it.formErrors.copy(cc = null)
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
            it.copy(
                formState = it.formState.copy(startTime = time),
                formErrors = it.formErrors.copy(startTime = null),
                isStartTimePickerVisible = false
            )
        }
    }

    fun selectEndTime(time: String) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(endTime = time),
                formErrors = it.formErrors.copy(endTime = null),
                isEndTimePickerVisible = false
            )
        }
    }

    fun pickAttachment(picked: PickedFile) {
        val refusal = letterAttachmentRefusal(picked)
        if (refusal != null) {
            showValidationError(refusal)
            return
        }
        if (_uiState.value.formState.attachments.size >= MAX_LETTER_ATTACHMENTS) {
            sendEffect(LetterReviseEffect.ShowToast("Maksimal $MAX_LETTER_ATTACHMENTS lampiran", true))
            return
        }
        val file = picked as PickedFile.Read
        _uiState.update { it.copy(isUploadingAttachment = true) }
        uploadAttachment(file.bytes, file.name ?: "unknown_file", file.mimeType.orEmpty())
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
        sendEffect(LetterReviseEffect.ShowToast(message, true))
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun navigateBack() = sendEffect(LetterReviseEffect.NavigateBack)

    private fun loadLetterDetail(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = getLetterDetailUseCase(id)) {
                is Resource.Success -> {
                    val letter = result.data
                    if (letter != null) {
                        val (startDate, startTime) = splitDateTime(letter.beginDate)
                        val (endDate, endTime) = splitDateTime(letter.endDate)
                        val letterType = mapLetterType(letter.letterType)

                        // The applicant arrives inside `recipients` (CR-741); match by id, not position.
                        val applicant = letter.applicant?.id?.let { id ->
                            LetterApplicant(id = id, name = letter.applicant?.name.orEmpty())
                        }
                        // Labelled from the letter itself, so a name past the first search page still shows.
                        val ccOptions = letter.recipients
                            ?.mapNotNull { person -> person.id?.let { DropdownOption(it, person.name.orEmpty()) } }
                            ?.filter { it.value != applicant?.id }
                            ?: emptyList()
                        val attachments = letter.attachments?.map {
                            LetterAttachmentForm(
                                fileName = it.key.substringAfterLast('/'),
                                key = it.key,
                                type = it.type
                            )
                        } ?: emptyList()

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                applicant = applicant,
                                formState = it.formState.copy(
                                    letterType = letterType,
                                    title = letter.subject ?: "",
                                    description = letter.reason ?: "",
                                    startDate = startDate,
                                    startTime = startTime,
                                    endDate = endDate,
                                    endTime = endTime,
                                    attachments = attachments,
                                    isPrinted = letter.isPrinted ?: false,
                                    ccList = ccOptions
                                ),
                                letterTypeOptions = listOf(DropdownOption(letterType, getLetterTypeLabel(letterType)))
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoading = false, error = "Data surat tidak ditemukan") }
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                    sendEffect(LetterReviseEffect.ShowToast(result.message ?: "Gagal memuat surat", true))
                }
                is Resource.Loading -> {}
                else -> {}
            }
        }
    }

    private fun splitDateTime(isoString: String?): Pair<String, String> {
        if (isoString.isNullOrBlank()) return Pair("", "")
        return try {
            val dateTime = try {
                LocalDateTime.parse(isoString, DateTimeFormatter.ISO_DATE_TIME)
            } catch (e: DateTimeParseException) {
                LocalDateTime.parse(isoString.replace("Z", ""), DateTimeFormatter.ISO_DATE_TIME)
            }
            val date = dateTime.toLocalDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            val time = dateTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
            Pair(date, time)
        } catch (e: Exception) {
            Pair("", "")
        }
    }

    private fun recipientIdsFor(formState: LetterFormState): List<String> =
        (listOfNotNull(_uiState.value.applicant?.id) + formState.ccList.map { it.value }).distinct()

    private fun mapLetterType(type: String?): LetterType = LetterType.fromApiKey(type)

    private fun getLetterTypeLabel(type: LetterType): String = type.label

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
                        // The staged key (CR-498), not previewUrl, goes back so the server can promote it.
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
                                sendEffect(LetterReviseEffect.ShowToast("Berhasil mengupload lampiran"))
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

    // Waits for the letter: its type decides who may be named (Dispensasi lists students only, SG-221),
    // and its applicant is kept out of the options.
    private fun searchRecipientsOnServer() {
        viewModelScope.launch {
            recipientQueries(
                search = recipientSearch,
                letterType = _uiState.map { it.formState.letterType }.filterNotNull()
            ).collectLatest { query ->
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
                        sendEffect(LetterReviseEffect.ShowToast(result.message ?: "Gagal memuat daftar penerima", true))
                    }
                    else -> {}
                }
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
        sendEffect(LetterReviseEffect.ShowToast(message, true))
    }

    private fun parseDate(dateStr: String): LocalDate? {
        return try {
            LocalDate.parse(dateStr, DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        } catch (e: Exception) {
            null
        }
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
            endTime = if (timeRequired && formState.endTime.isBlank()) "Waktu selesai wajib diisi" else timeError
        )

        _uiState.update { it.copy(formErrors = errors) }

        return errors.letterType == null &&
                errors.title == null &&
                errors.description == null &&
                errors.startDate == null &&
                errors.endDate == null &&
                errors.startTime == null &&
                errors.endTime == null
    }

    fun submit() {
        if (_uiState.value.isSubmitting) return

        if (currentLetterId == null) {
            sendEffect(LetterReviseEffect.ShowToast("ID Surat tidak valid", true))
            return
        }

        if (!validateForm()) {
            sendEffect(LetterReviseEffect.ShowToast("Mohon lengkapi formulir dengan benar", true))
            return
        }

        // Set synchronously, outside the coroutine, so a double tap cannot slip in before launch.
        _uiState.update { it.copy(isSubmitting = true, error = null) }

        viewModelScope.launch {
            try {
                val formState = _uiState.value.formState

                val beginDateIso = formatToIsoDate(formState.startDate, formState.startTime)
                val endDateIso = formatToIsoDate(formState.endDate, formState.endTime)

                val req = LetterActions(
                    beginDate = beginDateIso,
                    reason = formState.description,
                    recipientIds = recipientIdsFor(formState),
                    attachments = formState.attachments.map { LetterAttachment(type = it.type, key = it.key) },
                    endDate = endDateIso,
                    subject = formState.title,
                    isPrinted = formState.isPrinted,
                    letterType = formState.letterType?.name ?: "",
                    actions = "RESUBMIT"
                )

                updateLetterUseCase(currentLetterId!!, req).collect { result ->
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
                            sendEffect(LetterReviseEffect.ShowToast("Perbaikan surat berhasil dikirim"))
                            delay(1000)
                            sendEffect(LetterReviseEffect.NavigateBack)
                        }
                        is Resource.Error -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    error = result.message ?: "Gagal mengirim perbaikan",
                                    formErrors = it.formErrors.withServerErrors(result.fieldErrors)
                                )
                            }
                            sendEffect(LetterReviseEffect.ShowToast(result.message ?: "Terjadi kesalahan", true))
                        }

                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        error = e.message ?: "Gagal mengirim perbaikan"
                    )
                }
                sendEffect(LetterReviseEffect.ShowToast(e.message ?: "Terjadi kesalahan", true))
            }
        }
    }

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

    private fun sendEffect(effect: LetterReviseEffect) {
        viewModelScope.launch {
            _effect.trySend(effect)
        }
    }
}
