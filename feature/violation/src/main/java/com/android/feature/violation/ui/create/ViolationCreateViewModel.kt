package com.android.feature.violation.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.time.ServerClock
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.violation.data.repository.ViolationErrorKind
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.SchoolCalendar
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.usecase.CreateViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetViolationTypesUseCase
import com.android.feature.violation.domain.usecase.SearchViolationStudentsUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import kotlin.coroutines.resume

class ViolationCreateViewModel(
    private val searchStudentsUseCase: SearchViolationStudentsUseCase,
    private val getTypesUseCase: GetViolationTypesUseCase,
    private val createReportUseCase: CreateViolationReportUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient,
    private val serverClock: ServerClock,
    private val schoolTimeZone: SchoolTimeZone
) : ViewModel() {

    private val _uiState = MutableStateFlow(schoolToday().let { ViolationCreateUiState(today = it, date = it) })
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ViolationCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var searchJob: Job? = null
    private val uploadJobs = mutableMapOf<Int, Job>()
    private var nextPhotoId = 0

    /** Until the user picks a day the default follows the school clock past midnight, like the web form's untouched date. */
    private var isDateTouched = false

    init {
        loadTypes()
        searchStudents("")
    }

    private fun schoolToday(): LocalDate = SchoolCalendar.today(serverClock.now(), schoolTimeZone.zone())

    fun onStudentQueryChange(query: String) {
        _uiState.update { it.copy(studentQuery = query) }
        searchStudents(query)
    }

    private fun searchStudents(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searchStudentsUseCase(query.trim().ifEmpty { null }).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isSearchingStudents = true, studentSearchError = null)
                    }
                    is Resource.Success -> _uiState.update {
                        it.copy(isSearchingStudents = false, studentResults = resource.data.orEmpty())
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isSearchingStudents = false, studentSearchError = resource.message)
                    }
                    else -> {}
                }
            }
        }
    }

    fun onToggleStudent(student: StudentOption) {
        _uiState.update { state ->
            val already = state.selectedStudents.any { it.id == student.id }
            val next = when {
                already -> state.selectedStudents.filterNot { it.id == student.id }
                !state.canAddStudent -> state.selectedStudents
                else -> state.selectedStudents + student
            }
            state.copy(selectedStudents = next, errors = state.errors.copy(students = null))
        }
    }

    fun onSelectType(typeId: String) {
        _uiState.update { it.copy(selectedTypeId = typeId, errors = it.errors.copy(type = null)) }
    }

    fun onReloadTypes() = loadTypes()

    private fun loadTypes() {
        viewModelScope.launch {
            getTypesUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingTypes = true, typesError = null) }
                    is Resource.Success -> _uiState.update { state ->
                        val types = resource.data.orEmpty()
                        // A type deactivated since the form opened must not stay selected: Core would refuse it again.
                        val stillOffered = types.any { it.id == state.selectedTypeId }
                        state.copy(
                            isLoadingTypes = false,
                            types = types,
                            selectedTypeId = state.selectedTypeId.takeIf { stillOffered }
                        )
                    }
                    is Resource.Error -> _uiState.update {
                        it.copy(isLoadingTypes = false, typesError = resource.message)
                    }
                    else -> {}
                }
            }
        }
    }

    /** The form can stay open across school midnight, so "today" is read again when the picker opens and on save. */
    fun refreshToday() {
        val today = schoolToday()
        _uiState.update { state ->
            when {
                today == state.today -> state
                isDateTouched -> state.copy(today = today)
                else -> state.copy(today = today, date = today, errors = state.errors.copy(date = null))
            }
        }
    }

    fun onSelectDate(date: LocalDate) {
        refreshToday()
        _uiState.update { state ->
            if (SchoolCalendar.isInFuture(date, state.today)) {
                state.copy(errors = state.errors.copy(date = FUTURE_DATE_MESSAGE))
            } else {
                isDateTouched = true
                state.copy(date = date, errors = state.errors.copy(date = null))
            }
        }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update {
            it.copy(
                description = value.take(ViolationRules.MAX_DESCRIPTION_LENGTH),
                errors = it.errors.copy(description = null)
            )
        }
    }

    fun onPickPhoto(picked: PickedFile) {
        val refusal = when {
            _uiState.value.photos.size >= ViolationRules.MAX_PHOTOS -> PHOTO_LIMIT_MESSAGE
            else -> violationPhotoRefusal(picked)
        }
        if (refusal != null) {
            sendEffect(ViolationCreateEffect.ShowToast(refusal, isError = true))
            return
        }
        val file = picked as PickedFile.Read
        val photo = ViolationPhoto(
            id = nextPhotoId++,
            fileName = file.name ?: "foto",
            mimeType = file.mimeType.orEmpty(),
            bytes = file.bytes,
            status = PhotoStatus.UPLOADING
        )
        _uiState.update { it.copy(photos = it.photos + photo, errors = it.errors.copy(photos = null)) }
        upload(photo)
    }

    fun onRetryPhoto(id: Int) {
        val failed = _uiState.value.photos.firstOrNull { it.id == id && it.status == PhotoStatus.FAILED } ?: return
        updatePhoto(id) { it.copy(status = PhotoStatus.UPLOADING, error = null) }
        upload(failed)
    }

    fun onRemovePhoto(id: Int) {
        uploadJobs.remove(id)?.cancel()
        _uiState.update { state -> state.copy(photos = state.photos.filterNot { it.id == id }) }
    }

    private fun updatePhoto(id: Int, change: (ViolationPhoto) -> ViolationPhoto) {
        _uiState.update { state ->
            state.copy(photos = state.photos.map { if (it.id == id) change(it) else it })
        }
    }

    private fun upload(photo: ViolationPhoto) {
        uploadJobs.remove(photo.id)?.cancel()
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val request = CreatePresigned(
                fileName = photo.fileName,
                fileSize = photo.bytes.size.toLong(),
                type = ViolationRules.UPLOAD_TYPE,
                fileType = photo.mimeType
            )
            createPresignedUrlUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        val key = resource.data?.key
                        if (uploadUrl == null || key == null) {
                            failPhoto(photo.id, "Gagal mendapatkan URL unggah")
                        } else if (putToStorage(uploadUrl, photo)) {
                            updatePhoto(photo.id) { it.copy(status = PhotoStatus.UPLOADED, key = key, error = null) }
                        } else {
                            failPhoto(photo.id, "Gagal mengunggah foto")
                        }
                    }
                    is Resource.Error -> failPhoto(photo.id, resource.message ?: "Gagal menyiapkan unggahan")
                    else -> {}
                }
            }
        }
        uploadJobs[photo.id] = job
        job.invokeOnCompletion { if (uploadJobs[photo.id] === job) uploadJobs.remove(photo.id) }
        job.start()
    }

    private fun failPhoto(id: Int, message: String) {
        updatePhoto(id) { it.copy(status = PhotoStatus.FAILED, key = null, error = message) }
    }

    /** Cancelling the coroutine cancels the call, so removing a photo mid-upload stops the transfer. */
    private suspend fun putToStorage(url: String, photo: ViolationPhoto): Boolean =
        suspendCancellableCoroutine { continuation ->
            val call: Call = try {
                val body = photo.bytes.toRequestBody(photo.mimeType.toMediaTypeOrNull())
                val request = Request.Builder()
                    .url(url)
                    .put(body)
                    .addHeader("Content-Type", photo.mimeType)
                    .build()
                uploadOkHttpClient.newCall(request)
            } catch (e: IllegalArgumentException) {
                continuation.resume(false)
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resume(false)
                }

                override fun onResponse(call: Call, response: Response) {
                    val ok = response.use { it.isSuccessful }
                    if (continuation.isActive) continuation.resume(ok)
                }
            })
        }

    fun onSubmit() {
        if (_uiState.value.isSubmitting || _uiState.value.isUploading || _uiState.value.hasFailedUpload) return

        refreshToday()
        val state = _uiState.value
        val today = state.today
        val errors = ViolationCreateErrors(
            students = if (state.selectedStudents.isEmpty()) "Pilih minimal 1 siswa" else null,
            type = if (state.selectedTypeId == null) "Pilih jenis pelanggaran" else null,
            date = if (SchoolCalendar.isInFuture(state.date, today)) FUTURE_DATE_MESSAGE else null
        )
        if (errors != ViolationCreateErrors()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errors = ViolationCreateErrors()) }
        val report = CreateViolationReport(
            violationTypeId = state.selectedTypeId!!,
            studentIds = state.selectedStudents.map { it.id },
            date = state.date,
            description = state.description.trim().ifEmpty { null },
            photoKeys = state.uploadedPhotoKeys
        )
        // Never retried automatically: a second POST after a lost response would file the report twice.
        viewModelScope.launch {
            createReportUseCase(report).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        sendEffect(ViolationCreateEffect.ShowToast("Laporan pelanggaran berhasil dikirim"))
                        sendEffect(ViolationCreateEffect.Submitted)
                    }
                    is Resource.Error -> handleSubmitError(resource)
                    else -> {}
                }
            }
        }
    }

    private fun handleSubmitError(error: Resource.Error<*>) {
        val message = error.message ?: "Terjadi kesalahan"
        val kind = ViolationErrorKind.of(error.code)
        val byField = error.fieldErrors.toMessageMap()

        val students = byField["studentIds"]
            ?: message.takeIf { kind == ViolationErrorKind.STUDENT_NOT_FOUND && "studentIds" !in byField }
        val type = byField["violationTypeId"]
            ?: message.takeIf { kind == ViolationErrorKind.TYPE_INACTIVE }
        val date = byField["date"]
            ?: message.takeIf { kind == ViolationErrorKind.DATE_IN_FUTURE }
        val photosRejected = kind == ViolationErrorKind.PHOTO_INVALID || kind == ViolationErrorKind.UPLOAD_PAYLOAD_REJECTED
        val photos = byField["photos"] ?: message.takeIf { photosRejected }

        val routed = students != null || type != null || date != null || photos != null
        _uiState.update {
            it.copy(
                isSubmitting = false,
                errors = it.errors.copy(students = students, type = type, date = date, photos = photos)
            )
        }
        if (photosRejected) rejectUploadedPhotos(message)
        if (kind == ViolationErrorKind.TYPE_INACTIVE) loadTypes()
        if (!routed) sendEffect(ViolationCreateEffect.ShowToast(message, isError = true))
    }

    /** Core no longer accepts these staged keys, so each photo goes back to a state the retry button can re-upload. */
    private fun rejectUploadedPhotos(message: String) {
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map {
                    if (it.status == PhotoStatus.UPLOADED) it.copy(status = PhotoStatus.FAILED, key = null, error = message) else it
                }
            )
        }
    }

    private fun List<FieldError>.toMessageMap(): Map<String, String> = associate { it.field to it.message }

    private fun sendEffect(effect: ViolationCreateEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private companion object {
        const val FUTURE_DATE_MESSAGE = "Tanggal tidak boleh di masa depan"
        const val PHOTO_LIMIT_MESSAGE = "Maksimal ${ViolationRules.MAX_PHOTOS} foto bukti"
    }
}
