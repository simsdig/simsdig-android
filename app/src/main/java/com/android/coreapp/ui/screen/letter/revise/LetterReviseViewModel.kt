package com.android.coreapp.ui.screen.letter.revise

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.DropdownOption
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.coreapp.ui.screen.letter.create.LetterFormErrors
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.LetterActions
import com.android.domain.usecase.letter.CreatePresignedUrlUseCase
import com.android.domain.usecase.letter.GetLetterDetailUseCase
import com.android.domain.usecase.letter.GetListrecipientsUseCase
import com.android.domain.usecase.letter.UpdateLetterUseCase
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
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class LetterReviseViewModel(
    private val getLetterDetailUseCase: GetLetterDetailUseCase,
    private val updateLetterUseCase: UpdateLetterUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterReviseUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterReviseEffect>()
    val effect = _effect.receiveAsFlow()

    private var currentLetterId: String? = null

    private val okHttpClient = OkHttpClient.Builder()
        .addNetworkInterceptor { chain ->
            val original = chain.request()
            val requestBuilder = original.newBuilder()
                .removeHeader("Authorization")
                .removeHeader("Cookie")
                .method(original.method, original.body)

            val request = requestBuilder.build()
            chain.proceed(request)
        }
        .build()

    init {
        getListRecipients()
    }

    fun onEvent(event: LetterReviseEvent) {
        when (event) {
            is LetterReviseEvent.LoadLetter -> {
                currentLetterId = event.letterId
                loadLetterDetail(event.letterId)
            }

            is LetterReviseEvent.UpdateTitle -> {
                val titleError = if (event.title.isNotEmpty() && event.title.length < 3) "Minimal 3 karakter" else null
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(title = event.title),
                        formErrors = it.formErrors.copy(title = titleError)
                    )
                }
            }

            is LetterReviseEvent.UpdateDescription -> {
                val wordCount = event.description.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
                val error = if (wordCount > 100) "Maksimal 100 kata" else null

                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(description = event.description),
                        formErrors = it.formErrors.copy(description = error)
                    )
                }
            }

            is LetterReviseEvent.UpdateCcList -> {
                _uiState.update {
                    it.copy(formState = it.formState.copy(ccList = event.ccList))
                }
            }

            is LetterReviseEvent.UpdateIsPrinted -> {
                _uiState.update {
                    it.copy(formState = it.formState.copy(isPrinted = event.isPrinted))
                }
            }

            is LetterReviseEvent.ShowStartDatePicker -> {
                _uiState.update { it.copy(isStartDatePickerVisible = true) }
            }

            is LetterReviseEvent.ShowEndDatePicker -> {
                _uiState.update { it.copy(isEndDatePickerVisible = true) }
            }

            is LetterReviseEvent.ShowStartTimePicker -> {
                _uiState.update { it.copy(isStartTimePickerVisible = true) }
            }

            is LetterReviseEvent.ShowEndTimePicker -> {
                _uiState.update { it.copy(isEndTimePickerVisible = true) }
            }

            is LetterReviseEvent.DismissDatePicker -> {
                _uiState.update {
                    it.copy(
                        isStartDatePickerVisible = false,
                        isEndDatePickerVisible = false
                    )
                }
            }

            is LetterReviseEvent.DismissTimePicker -> {
                _uiState.update {
                    it.copy(
                        isStartTimePickerVisible = false,
                        isEndTimePickerVisible = false
                    )
                }
            }

            is LetterReviseEvent.SelectStartDate -> {
                _uiState.update {
                    val newDate = event.date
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

            is LetterReviseEvent.SelectEndDate -> {
                _uiState.update {
                    val startDate = it.formState.startDate
                    val newDate = event.date
                    val dateError = validateDateLogic(startDate, newDate)

                    it.copy(
                        formState = it.formState.copy(endDate = newDate),
                        formErrors = it.formErrors.copy(endDate = dateError),
                        isEndDatePickerVisible = false
                    )
                }
            }

            is LetterReviseEvent.SelectStartTime -> {
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(startTime = event.time),
                        formErrors = it.formErrors.copy(startTime = null),
                        isStartTimePickerVisible = false
                    )
                }
            }

            is LetterReviseEvent.SelectEndTime -> {
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(endTime = event.time),
                        formErrors = it.formErrors.copy(endTime = null),
                        isEndTimePickerVisible = false
                    )
                }
            }

            // File Handling
            is LetterReviseEvent.PickAttachment -> {
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(
                            attachmentFile = event.file,
                            attachmentFileName = event.fileName
                        ),
                        isUploadingAttachment = true
                    )
                }
                uploadAttachment(event.file, event.fileName, event.mimeType)
            }

            is LetterReviseEvent.RemoveAttachment -> {
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(
                            attachmentFile = null,
                            attachmentFileName = "",
                            attachmentUrl = null,
                            attachmentDescription = ""
                        )
                    )
                }
            }

            is LetterReviseEvent.SubmitRevision -> submitRevision()
            is LetterReviseEvent.ValidationError -> {
                sendEffect(LetterReviseEffect.ShowToast(event.message, true))
            }
            is LetterReviseEvent.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }

            is LetterReviseEvent.NavigateBack -> {
                sendEffect(LetterReviseEffect.NavigateBack)
            }
        }
    }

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

                        val ccIds = letter.recipients?.mapNotNull { it.id } ?: emptyList()

                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                formState = it.formState.copy(
                                    letterType = letterType,
                                    title = letter.subject ?: "",
                                    description = letter.reason ?: "",
                                    startDate = startDate,
                                    startTime = startTime,
                                    endDate = endDate,
                                    endTime = endTime,
                                    attachmentUrl = letter.attachment,
                                    attachmentFileName = if (!letter.attachment.isNullOrEmpty()) letter.attachment!!.substringAfterLast('/') else "",
                                    isPrinted = letter.isPrinted ?: false,
                                    ccList = ccIds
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
            // Try parsing various ISO formats
            val dateTime = try {
                LocalDateTime.parse(isoString, DateTimeFormatter.ISO_DATE_TIME)
            } catch (e: DateTimeParseException) {
                // Fallback or handle Z
                 LocalDateTime.parse(isoString.replace("Z", ""), DateTimeFormatter.ISO_DATE_TIME)
            }
            
            val date = dateTime.toLocalDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            val time = dateTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
            Pair(date, time)
        } catch (e: Exception) {
            Pair("", "")
        }
    }

    private fun mapLetterType(type: String?): LetterType {
        return when (type) {
            "SURAT_TUGAS" -> LetterType.DUTY_ASSIGNMENT
            "SURAT_IZIN_KELUAR" -> LetterType.EXIT_PERMIT
            "SURAT_DISPENSASI" -> LetterType.DISPENSATION
            "SURAT_KET_AKTIF" -> LetterType.ACTIVE_STUDENT
            "SURAT_REKOMENDASI" -> LetterType.RECOMMENDATION
            else -> LetterType.CUSTOM
        }
    }
    
    private fun getLetterTypeLabel(type: LetterType): String {
        return when (type) {
            LetterType.DUTY_ASSIGNMENT -> "Surat Tugas"
            LetterType.EXIT_PERMIT -> "Izin Keluar"
            LetterType.DISPENSATION -> "Dispensasi"
            LetterType.ACTIVE_STUDENT -> "Aktif Siswa"
            LetterType.RECOMMENDATION -> "Rekomendasi"
            LetterType.CUSTOM -> "Lainnya"
        }
    }

    private fun uploadAttachment(file: ByteArray, fileName: String, mimeType: String) {
        viewModelScope.launch {
            val fileSize = file.size.toLong()
            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = fileSize,
                type = "LETTER",
                fileType = mimeType,
                acl = "public-read"
            )

            createPresignedUrlUseCase(reqPresigned).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isUploadingAttachment = true) }
                    }

                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        val fileUrl = resource.data?.fileUrl
                        if (uploadUrl != null) {
                            val uploadSuccess = uploadFileToUrl(uploadUrl, file, mimeType, "public-read")
                            if (uploadSuccess) {
                                _uiState.update {
                                    it.copy(
                                        isUploadingAttachment = false,
                                        formState = it.formState.copy(
                                            attachmentUrl = fileUrl?.let { url -> Constant.getAssetUrl(url) }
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
                    val recipientOptions = recipients.mapNotNull { recipient ->
                        if (recipient.id != null && recipient.name != null) {
                            DropdownOption(recipient.id!!, recipient.name!!)
                        } else {
                            null
                        }
                    }

                    _uiState.update {
                        it.copy(studentOptions = recipientOptions)
                    }
                }
                is Resource.Error -> {
                    Log.e("LetterReviseViewModel", "Error fetching recipients: ${result.message}")
                    sendEffect(LetterReviseEffect.ShowToast(result.message ?: "Gagal memuat daftar penerima", true))
                }
                else -> {}
            }
        }
    }

    private suspend fun uploadFileToUrl(
        url: String,
        file: ByteArray,
        mimeType: String,
        acl: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentType = mimeType.ifEmpty { "application/octet-stream" }
            val requestBody = file.toRequestBody(contentType.toMediaTypeOrNull())

            val requestBuilder = Request.Builder()
                .url(url)
                .put(requestBody)
                .addHeader("Content-Type", contentType)

            if (!acl.isNullOrEmpty()) {
                requestBuilder.addHeader("x-amz-acl", acl)
            }

            val request = requestBuilder.build()

            val response = okHttpClient.newCall(request).execute()
            response.isSuccessful
        } catch (e: Exception) {
            false
        }
    }

    private fun handleUploadError(message: String) {
        _uiState.update {
            it.copy(
                isUploadingAttachment = false,
                formState = it.formState.copy(
                    attachmentFile = null,
                    attachmentFileName = ""
                )
            )
        }
        sendEffect(LetterReviseEffect.ShowToast(message, true))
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
            if (start != null && end != null && end.isBefore(start)) {
                return "Tanggal selesai tidak boleh kurang dari tanggal mulai"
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

        val ccRequired = type == LetterType.DISPENSATION || type == LetterType.CUSTOM

        val dateError =
            if (dateRequired) validateDateLogic(formState.startDate, formState.endDate) else null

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
            endTime = if (timeRequired && formState.endTime.isBlank()) "Waktu selesai wajib diisi" else null
        )

        val isCcValid = if (ccRequired) formState.ccList.isNotEmpty() else true

        _uiState.update { it.copy(formErrors = errors) }

        if (!isCcValid) {
            sendEffect(
                LetterReviseEffect.ShowToast(
                    "Penerima tambahan wajib diisi minimal 1 orang",
                    true
                )
            )
            return false
        }

        return errors.letterType == null &&
                errors.title == null &&
                errors.description == null &&
                errors.startDate == null &&
                errors.endDate == null &&
                errors.startTime == null &&
                errors.endTime == null
    }

    private fun submitRevision() {
        if (currentLetterId == null) {
             sendEffect(LetterReviseEffect.ShowToast("ID Surat tidak valid", true))
             return
        }
        
        if (!validateForm()) {
            sendEffect(LetterReviseEffect.ShowToast("Mohon lengkapi formulir dengan benar", true))
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }

            try {
                val formState = _uiState.value.formState

                val beginDateIso = formatToIsoDate(formState.startDate, formState.startTime)
                val endDateIso = formatToIsoDate(formState.endDate, formState.endTime)

                val req = LetterActions(
                    beginDate = beginDateIso,
                    reason = formState.description,
                    recipientIds = formState.ccList,
                    attachment = formState.attachmentUrl ?: "",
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
                                    error = result.message ?: "Gagal mengirim perbaikan"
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
            _effect.send(effect)
        }
    }
}
