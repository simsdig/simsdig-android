package com.android.feature.letter.ui.revise

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.letter.domain.model.LetterActions
import com.android.feature.letter.domain.model.LetterAttachment
import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.usecase.GetLetterDetailUseCase
import com.android.feature.letter.domain.usecase.GetListrecipientsUseCase
import com.android.feature.letter.domain.usecase.UpdateLetterUseCase
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.create.LetterApplicant
import com.android.feature.letter.ui.create.LetterAttachmentForm
import com.android.feature.letter.ui.create.LetterFormErrors
import com.android.feature.letter.ui.create.LetterFormState
import com.android.feature.letter.ui.create.MAX_LETTER_ATTACHMENTS
import com.android.feature.letter.ui.create.SECOND_NAME_REQUIRED
import com.android.feature.letter.ui.create.withServerErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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

    /**
     * The candidate list exactly as the server sent it, kept because the applicant is only known
     * once the letter itself has loaded — and these two reads race. Whichever lands second
     * re-derives [LetterReviseUiState.studentOptions] from this, so the picker never offers the
     * applicant no matter which order they arrived in.
     */
    private var allRecipientOptions: List<DropdownOption<String>> = emptyList()

    init {
        getListRecipients()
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

    fun updateCcList(ccList: List<String>) {
        _uiState.update {
            it.copy(formState = it.formState.copy(ccList = ccList))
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

    fun pickAttachment(file: ByteArray, fileName: String, mimeType: String) {
        if (_uiState.value.formState.attachments.size >= MAX_LETTER_ATTACHMENTS) {
            sendEffect(LetterReviseEffect.ShowToast("Maksimal $MAX_LETTER_ATTACHMENTS lampiran", true))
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

                        // The applicant is one of the names the letter carries now, and older
                        // letters were backfilled the same way (CR-741) — so they arrive inside
                        // `recipients` and are lifted back out into the locked chip. Matched by id,
                        // never by position, because an un-backfilled row need not lead with them.
                        val applicant = letter.applicant?.id?.let { id ->
                            LetterApplicant(id = id, name = letter.applicant?.name.orEmpty())
                        }
                        val ccIds = letter.recipients
                            ?.mapNotNull { it.id }
                            ?.filter { it != applicant?.id }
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
                                    ccList = ccIds
                                ),
                                letterTypeOptions = listOf(DropdownOption(letterType, getLetterTypeLabel(letterType)))
                            )
                        }
                        // The candidate list may already be in hand — re-derive so the applicant
                        // is dropped from it whichever read finished first.
                        applyRecipientOptions()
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

    /**
     * The names the letter carries, applicant first (CR-741) — the same list create submits, and
     * the same list the "1 orang selain pemohon" rule was checked against.
     */
    private fun recipientIdsFor(formState: LetterFormState): List<String> =
        (listOfNotNull(_uiState.value.applicant?.id) + formState.ccList).distinct()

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

    private fun getListRecipients() {
        viewModelScope.launch {
            when (val result = getListrecipientsUseCase()) {
                is Resource.Success -> {
                    val recipients = result.data ?: emptyList()
                    allRecipientOptions = recipients.mapNotNull { recipient ->
                        if (recipient.id != null && recipient.name != null) {
                            DropdownOption(recipient.id!!, recipient.name!!)
                        } else {
                            null
                        }
                    }
                    applyRecipientOptions()
                }
                is Resource.Error -> {
                    Log.e("LetterReviseViewModel", "Error fetching recipients: ${result.message}")
                    sendEffect(LetterReviseEffect.ShowToast(result.message ?: "Gagal memuat daftar penerima", true))
                }
                else -> {}
            }
        }
    }

    /**
     * The picker's options: every candidate but the applicant, who is already the locked first
     * name and must not be offered a second time.
     */
    private fun applyRecipientOptions() {
        _uiState.update { state ->
            val applicantId = state.applicant?.id
            state.copy(studentOptions = allRecipientOptions.filter { it.value != applicantId })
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
            endTime = if (timeRequired && formState.endTime.isBlank()) "Waktu selesai wajib diisi" else timeError,
            // Revise stays the permissive half — it still asks for no attachment — but the names
            // rule is Core's, not this screen's, so it is the same one create applies (CR-742).
            // `ccList` is the names besides the applicant, who counts as one on their own.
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
                errors.cc == null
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

        // Set sinkron (bukan di dalam coroutine) supaya tombol langsung nonaktif di tap
        // pertama — coroutine baru mulai jalan setelah launch, ada jeda yang bisa
        // "diselip" tap ganda kalau isSubmitting baru di-set di dalamnya.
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
