package com.android.feature.lms.ui.teacher.coursesettings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.lms.domain.model.CourseLifecycleAction
import com.android.feature.lms.domain.model.SubmissionFileType
import com.android.feature.lms.domain.usecase.GetTeacherCourseDetailUseCase
import com.android.feature.lms.domain.usecase.PerformCourseActionUseCase
import com.android.feature.lms.domain.usecase.UpdateCourseUseCase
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

// Mirrors the backend PATCH /courses/{id} schema (description maxLength 2000).
private const val MAX_DESCRIPTION_LENGTH = 2000

private val ALLOWED_COVER_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")

internal const val MAX_COVER_BYTES: Long = 10L * 1024 * 1024

private const val MAX_COVER_LABEL = "10MB"

class TeacherCourseSettingsViewModel(
    private val getCourseDetailUseCase: GetTeacherCourseDetailUseCase,
    private val updateCourseUseCase: UpdateCourseUseCase,
    private val performCourseActionUseCase: PerformCourseActionUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val uploadOkHttpClient: OkHttpClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeacherCourseSettingsUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<TeacherCourseSettingsEffect>()
    val effect = _effect.receiveAsFlow()

    private var courseId: String = ""

    fun load(courseId: String) {
        if (this.courseId == courseId && _uiState.value.course != null) return
        this.courseId = courseId
        fetch()
    }

    fun back() = _effect.trySend(TeacherCourseSettingsEffect.NavigateBack)

    fun updateDescription(text: String) {
        if (text.length <= MAX_DESCRIPTION_LENGTH) _uiState.update { it.copy(descriptionInput = text) }
    }

    fun pickCover(picked: PickedFile, localPreviewUri: Uri) {
        val normalized = SubmissionFileType.normalize(picked.mimeType ?: "image/jpeg")
        val refusal = when {
            picked is PickedFile.Unreadable -> "Gambar tidak bisa dibaca. Pastikan gambar tersedia di perangkat, lalu coba lagi."
            normalized !in ALLOWED_COVER_MIME_TYPES -> "Format gambar tidak didukung. Gunakan JPG, PNG, atau WEBP."
            picked !is PickedFile.Read || picked.bytes.size > MAX_COVER_BYTES -> "Ukuran gambar melebihi $MAX_COVER_LABEL."
            else -> null
        }
        if (refusal != null) {
            _effect.trySend(TeacherCourseSettingsEffect.ShowToast(refusal))
            return
        }
        val bytes = (picked as PickedFile.Read).bytes
        val fileName = picked.name ?: "cover.jpg"

        viewModelScope.launch {
            val request = CreatePresigned(
                fileName = fileName,
                fileSize = bytes.size.toLong(),
                type = "COURSE",
                fileType = normalized,
            )
            createPresignedUrlUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isUploadingCover = true) }
                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        val key = resource.data?.key
                        if (uploadUrl.isNullOrEmpty() || key.isNullOrEmpty()) {
                            _uiState.update { it.copy(isUploadingCover = false) }
                            _effect.trySend(TeacherCourseSettingsEffect.ShowToast("Gagal menyiapkan unggahan"))
                            return@collect
                        }
                        val uploaded = uploadToStorage(uploadUrl, bytes, normalized)
                        if (uploaded) {
                            // previewUrl needs session auth (CR-485) and Coil's default loader has none,
                            // so preview the locally picked image.
                            _uiState.update {
                                it.copy(
                                    isUploadingCover = false,
                                    pendingCoverKey = key,
                                    pendingCoverPreview = localPreviewUri.toString(),
                                )
                            }
                        } else {
                            _uiState.update { it.copy(isUploadingCover = false) }
                            _effect.trySend(TeacherCourseSettingsEffect.ShowToast("Gagal mengunggah foto sampul"))
                        }
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isUploadingCover = false) }
                        _effect.trySend(TeacherCourseSettingsEffect.ShowToast(resource.message ?: "Gagal menyiapkan unggahan"))
                    }

                    else -> Unit
                }
            }
        }
    }

    fun save() {
        val state = _uiState.value
        val course = state.course ?: return
        if (!state.hasUnsavedChanges || state.isSaving) return

        val description = state.descriptionInput.takeIf { it != course.description }
        val coverImage = state.pendingCoverKey

        viewModelScope.launch {
            updateCourseUseCase(courseId, description, coverImage).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isSaving = true) }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                course = resource.data,
                                descriptionInput = resource.data?.description.orEmpty(),
                                pendingCoverKey = null,
                                pendingCoverPreview = null,
                            )
                        }
                        _effect.trySend(TeacherCourseSettingsEffect.ShowToast("Pengaturan kelas disimpan"))
                        _effect.trySend(TeacherCourseSettingsEffect.CourseChanged)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isSaving = false) }
                        _effect.trySend(TeacherCourseSettingsEffect.ShowToast(resource.message ?: "Gagal menyimpan pengaturan"))
                    }

                    else -> Unit
                }
            }
        }
    }

    fun requestArchiveConfirm() = _uiState.update { it.copy(showArchiveConfirm = true) }

    fun dismissArchiveConfirm() = _uiState.update { it.copy(showArchiveConfirm = false) }

    fun confirmArchiveToggle() {
        val action = if (_uiState.value.isArchived) CourseLifecycleAction.RESTORE else CourseLifecycleAction.ARCHIVE
        _uiState.update { it.copy(showArchiveConfirm = false) }

        viewModelScope.launch {
            performCourseActionUseCase(courseId, action).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isPerformingAction = true) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isPerformingAction = false, course = resource.data) }
                        val message = if (action == CourseLifecycleAction.ARCHIVE) {
                            "Kelas berhasil diarsipkan"
                        } else {
                            "Kelas berhasil dipulihkan"
                        }
                        _effect.trySend(TeacherCourseSettingsEffect.ShowToast(message))
                        _effect.trySend(TeacherCourseSettingsEffect.CourseChanged)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isPerformingAction = false) }
                        _effect.trySend(TeacherCourseSettingsEffect.ShowToast(resource.message ?: "Gagal memperbarui status kelas"))
                    }

                    else -> Unit
                }
            }
        }
    }

    fun retry() = fetch()

    private fun fetch() {
        viewModelScope.launch {
            getCourseDetailUseCase(courseId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = it.course == null, error = null) }
                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            course = resource.data,
                            descriptionInput = resource.data?.description.orEmpty(),
                            error = null,
                        )
                    }

                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = resource.message) }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun uploadToStorage(url: String, bytes: ByteArray, mimeType: String): Boolean =
        withContext(Dispatchers.IO) {
            val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
            val request = Request.Builder()
                .url(url)
                .put(body)
                .addHeader("Content-Type", mimeType)
                .build()
            try {
                uploadOkHttpClient.newCall(request).execute().use { it.isSuccessful }
            } catch (e: Exception) {
                false
            }
        }
}
