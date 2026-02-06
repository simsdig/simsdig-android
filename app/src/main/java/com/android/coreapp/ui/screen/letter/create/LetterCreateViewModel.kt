package com.android.coreapp.ui.screen.letter.create

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.ui.components.DropdownOption
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.letter.CreateLetter
import com.android.domain.model.letter.CreatePresigned
import com.android.domain.model.letter.LetterType as DomainLetterType
import com.android.domain.usecase.letter.CreateLetterUseCase
import com.android.domain.usecase.letter.CreatePresignedUrlUseCase
import com.android.domain.usecase.letter.GetAvailableLetterTypesUseCase
import com.android.domain.usecase.letter.GetListrecipientsUseCase
import com.android.domain.usecase.letter.GetUserLettersUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class LetterCreateViewModel(
    private val createLetterUseCase: CreateLetterUseCase,
    private val getUserLettersUseCase: GetUserLettersUseCase,
    private val getAvailableLetterTypesUseCase: GetAvailableLetterTypesUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val getListrecipientsUseCase: GetListrecipientsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LetterCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<LetterCreateEffect>()
    val effect = _effect.receiveAsFlow()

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
        initializeOptions()
    }

    fun onEvent(event: LetterCreateEvent) {
        when (event) {
            is LetterCreateEvent.UpdateLetterType -> {
                val currentDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                val isExitPermit = event.type == LetterType.EXIT_PERMIT

                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(
                            letterType = event.type,
                            startDate = if (isExitPermit) currentDate else it.formState.startDate,
                            endDate = if (isExitPermit) currentDate else it.formState.endDate
                        ),
                        formErrors = it.formErrors.copy(letterType = null)
                    )
                }
            }

            is LetterCreateEvent.UpdateTitle -> {
                val titleError =
                    if (event.title.isNotEmpty() && event.title.length < 3) "Minimal 3 karakter" else null
                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(title = event.title),
                        formErrors = it.formErrors.copy(title = titleError)
                    )
                }
            }

            is LetterCreateEvent.UpdateDescription -> {
                val wordCount =
                    event.description.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
                val error = if (wordCount > 100) "Maksimal 100 kata" else null

                _uiState.update {
                    it.copy(
                        formState = it.formState.copy(description = event.description),
                        formErrors = it.formErrors.copy(description = error)
                    )
                }
            }

            is LetterCreateEvent.UpdateCcList -> {
                _uiState.update {
                    it.copy(formState = it.formState.copy(ccList = event.ccList))
                }
            }

            is LetterCreateEvent.UpdateAttachmentDescription -> {
                _uiState.update {
                    it.copy(formState = it.formState.copy(attachmentDescription = event.description))
                }
            }

            is LetterCreateEvent.UpdateIsPrinted -> {
                _uiState.update {
                    it.copy(formState = it.formState.copy(isPrinted = event.isPrinted))
                }
            }

            is LetterCreateEvent.ShowStartDatePicker -> {
                _uiState.update { it.copy(isStartDatePickerVisible = true) }
            }

            is LetterCreateEvent.ShowEndDatePicker -> {
                _uiState.update { it.copy(isEndDatePickerVisible = true) }
            }

            is LetterCreateEvent.ShowStartTimePicker -> {
                _uiState.update { it.copy(isStartTimePickerVisible = true) }
            }

            is LetterCreateEvent.ShowEndTimePicker -> {
                _uiState.update { it.copy(isEndTimePickerVisible = true) }
            }

            is LetterCreateEvent.DismissDatePicker -> {
                _uiState.update {
                    it.copy(
                        isStartDatePickerVisible = false,
                        isEndDatePickerVisible = false
                    )
                }
            }

            is LetterCreateEvent.DismissTimePicker -> {
                _uiState.update {
                    it.copy(
                        isStartTimePickerVisible = false,
                        isEndTimePickerVisible = false
                    )
                }
            }

            is LetterCreateEvent.SelectStartDate -> {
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

            is LetterCreateEvent.SelectEndDate -> {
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

            is LetterCreateEvent.SelectStartTime -> {
                _uiState.update {
                    val newTime = event.time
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

            is LetterCreateEvent.SelectEndTime -> {
                _uiState.update {
                    val startTime = it.formState.startTime
                    val newTime = event.time
                    val timeError = validateTimeLogic(startTime, newTime)

                    it.copy(
                        formState = it.formState.copy(endTime = newTime),
                        formErrors = it.formErrors.copy(endTime = timeError),
                        isEndTimePickerVisible = false
                    )
                }
            }

            // File Handling
            is LetterCreateEvent.PickAttachment -> {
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

            is LetterCreateEvent.RemoveAttachment -> {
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

            is LetterCreateEvent.SubmitLetter -> submitLetter()
            is LetterCreateEvent.ValidationError -> {
                sendEffect(LetterCreateEffect.ShowToast(event.message, true))
            }
            is LetterCreateEvent.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }

            is LetterCreateEvent.NavigateBack -> {
                sendEffect(LetterCreateEffect.NavigateBack)
            }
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
                    Log.e("LetterCreateViewModel", "Error fetching recipients: ${result.message}")
                    sendEffect(LetterCreateEffect.ShowToast(result.message ?: "Gagal memuat daftar penerima", true))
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
        sendEffect(LetterCreateEffect.ShowToast(message, true))
    }

    private fun initializeOptions() {
        viewModelScope.launch {
            val availableTypes = getAvailableLetterTypesUseCase()

            val typeOptions = availableTypes.mapNotNull { domainType ->
                mapDomainTypeToUiType(domainType)?.let { uiType ->
                    DropdownOption(uiType, domainType.label)
                }
            }

            getListRecipients()

            _uiState.update {
                it.copy(
                    letterTypeOptions = typeOptions
                )
            }
        }
    }


    private fun mapDomainTypeToUiType(domainType: DomainLetterType): LetterType? {
        return when (domainType) {
            DomainLetterType.SURAT_TUGAS -> LetterType.DUTY_ASSIGNMENT
            DomainLetterType.SURAT_IZIN_KELUAR -> LetterType.EXIT_PERMIT
            DomainLetterType.SURAT_DISPENSASI -> LetterType.DISPENSATION
            DomainLetterType.SURAT_KET_AKTIF -> LetterType.ACTIVE_STUDENT
            DomainLetterType.SURAT_REKOMENDASI -> LetterType.RECOMMENDATION
            DomainLetterType.SURAT_CUSTOM -> LetterType.CUSTOM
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
            attachment = if (formState.attachmentUrl.isNullOrBlank()) "Lampiran pendukung wajib diunggah" else null
        )

        val isCcValid = if (ccRequired) formState.ccList.isNotEmpty() else true
        val recipientsNotEmpty = formState.ccList.isNotEmpty()

        _uiState.update { it.copy(formErrors = errors) }

        if (!recipientsNotEmpty) {
            sendEffect(
                LetterCreateEffect.ShowToast(
                    "Penerima surat wajib diisi minimal 1 orang",
                    true
                )
            )
            return false
        }

        if (!isCcValid) {
            sendEffect(
                LetterCreateEffect.ShowToast(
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
                errors.endTime == null &&
                errors.attachment == null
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

    private fun submitLetter() {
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
                    recipientIds = formState.ccList,
                    attachment = formState.attachmentUrl ?: "",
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
                                    isSubmitting = true,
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
                                    error = result.message ?: "Gagal mengirim pengajuan"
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
            _effect.send(effect)
        }
    }
}