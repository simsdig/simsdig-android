package com.android.feature.achievement.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.feature.achievement.domain.model.AchievementRank
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.ui.components.DropdownOption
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

class AchievementCreateViewModel(
    private val createAchievementUseCase: CreateAchievementUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTeamMemberCandidatesUseCase: GetTeamMemberCandidatesUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val sessionRepository: SessionRepository,
    private val uploadOkHttpClient: OkHttpClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var currentUserId: String? = null

    init {
        viewModelScope.launch {
            loadCurrentUser()
            // Filtering the current user out of the picker needs currentUserId, so this runs after.
            loadMemberCandidates()
        }
        observeVerifierAccess()
    }

    /**
     * Whether "Sekolah" is on offer at all. Losing the grant while the form is open also clears an
     * already-picked SCHOOL, so the dropdown can never show a value it no longer lists.
     */
    private fun observeVerifierAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                val canRecordSchool = ability.can(AccessCatalog.verifyAchievement)
                _uiState.update { state ->
                    val picked = state.formState.participantType
                    val stillAllowed = canRecordSchool || picked != ParticipantType.SCHOOL
                    state.copy(
                        canRecordSchoolAchievement = canRecordSchool,
                        formState = if (stillAllowed) {
                            state.formState
                        } else {
                            state.formState.copy(participantType = null)
                        }
                    )
                }
            }
        }
    }

    fun updateParticipantType(value: ParticipantType) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    participantType = value,
                    // Members only apply to a GROUP submission; drop any picked ones when leaving it.
                    members = if (value == ParticipantType.TEAM) it.formState.members else emptyList()
                ),
                formErrors = it.formErrors.copy(participantType = null, members = null)
            )
        }
    }

    fun updateMembers(value: List<String>) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(members = value),
                formErrors = it.formErrors.copy(members = null)
            )
        }
    }

    fun updateType(value: com.android.feature.achievement.domain.model.AchievementType) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(type = value),
                formErrors = it.formErrors.copy(type = null)
            )
        }
    }

    fun updateLevel(value: com.android.feature.achievement.domain.model.AchievementLevel) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(level = value),
                formErrors = it.formErrors.copy(level = null)
            )
        }
    }

    fun updateName(value: String) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(name = value),
                formErrors = it.formErrors.copy(name = null)
            )
        }
    }

    fun updateOrganizer(value: String) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(organizer = value),
                formErrors = it.formErrors.copy(organizer = null)
            )
        }
    }

    fun updateRank(value: String) {
        // Digits only: a number keyboard still offers "-" and "." on some OEM builds and the server
        // takes neither. "0" is deliberately kept — it is the "no placement" rank, not an empty
        // field (AchievementRank).
        val digits = value.filter { c -> c.isDigit() }
        _uiState.update {
            it.copy(
                formState = it.formState.copy(rank = digits),
                // Out of range (e.g. a typed "100") is called out while typing, not only at submit.
                formErrors = it.formErrors.copy(rank = rankError(digits, blankIsError = false))
            )
        }
    }

    /** Shortcut for the 0 that means "no placement"; the field itself stays typeable either way. */
    fun updateNoRank(value: Boolean) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    rank = if (value) AchievementRank.NONE.toString() else ""
                ),
                formErrors = it.formErrors.copy(rank = null)
            )
        }
    }

    fun selectDate(value: String) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(date = value),
                formErrors = it.formErrors.copy(date = null)
            )
        }
    }

    fun pickPhoto(file: ByteArray, fileName: String, mimeType: String) {
        _uiState.update {
            it.copy(
                isUploadingPhoto = true,
                formState = it.formState.copy(photoFileName = fileName)
            )
        }
        uploadFile(file, fileName, mimeType, isPhoto = true)
    }

    fun removePhoto() {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    photoFileName = "",
                    photoKey = null,
                    photoUrl = null
                )
            )
        }
    }

    fun pickAttachment(file: ByteArray, fileName: String, mimeType: String) {
        _uiState.update {
            it.copy(
                isUploadingAttachment = true,
                formState = it.formState.copy(attachmentFileName = fileName)
            )
        }
        uploadFile(file, fileName, mimeType, isPhoto = false)
    }

    fun removeAttachment() {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(
                    attachmentFileName = "",
                    attachmentKey = null,
                    attachmentUrl = null
                )
            )
        }
    }

    fun showValidationError(message: String) {
        sendEffect(AchievementCreateEffect.ShowToast(message, true))
    }

    fun navigateBack() = sendEffect(AchievementCreateEffect.NavigateBack)

    private suspend fun loadCurrentUser() {
        getCurrentUserUseCase().collect { resource ->
            if (resource is Resource.Success) {
                currentUserId = resource.data?.user?.id
            }
        }
    }

    private suspend fun loadMemberCandidates() {
        _uiState.update { it.copy(isLoadingMemberCandidates = true) }
        when (val resource = getTeamMemberCandidatesUseCase()) {
            is Resource.Success -> {
                val options = resource.data
                    .orEmpty()
                    .filter { it.id != currentUserId }
                    .map { DropdownOption(it.id, it.name) }
                _uiState.update { it.copy(isLoadingMemberCandidates = false, memberCandidates = options) }
            }
            is Resource.Error -> {
                _uiState.update { it.copy(isLoadingMemberCandidates = false) }
            }
            else -> {}
        }
    }

    private fun uploadFile(file: ByteArray, fileName: String, mimeType: String, isPhoto: Boolean) {
        viewModelScope.launch {
            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = file.size.toLong(),
                // Backend /presigned only accepts type ∈ {LETTER, PROFILE, DOCUMENT, POST, COURSE,
                // SUBMISSION}. "ACHIEVEMENT" is not valid → 400 before any S3 upload; use DOCUMENT.
                type = "DOCUMENT",
                fileType = mimeType,
            )

            createPresignedUrlUseCase(reqPresigned).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update {
                            if (isPhoto) it.copy(isUploadingPhoto = true)
                            else it.copy(isUploadingAttachment = true)
                        }
                    }
                    is Resource.Success -> {
                        val uploadUrl = resource.data?.uploadUrl
                        // Staged/authenticated route (CR-485), not a durable CDN URL — passed straight
                        // through to the create request alongside key so the server can promote it.
                        val previewUrl = resource.data?.previewUrl
                        val key = resource.data?.key
                        if (uploadUrl != null) {
                            val ok = uploadFileToUrl(uploadUrl, file, mimeType)
                            if (ok) {
                                _uiState.update {
                                    if (isPhoto) {
                                        it.copy(
                                            isUploadingPhoto = false,
                                            formState = it.formState.copy(photoKey = key, photoUrl = previewUrl),
                                            formErrors = it.formErrors.copy(photo = null)
                                        )
                                    } else {
                                        it.copy(
                                            isUploadingAttachment = false,
                                            formState = it.formState.copy(attachmentKey = key, attachmentUrl = previewUrl),
                                            formErrors = it.formErrors.copy(attachment = null)
                                        )
                                    }
                                }
                                sendEffect(AchievementCreateEffect.ShowToast("Berhasil mengunggah berkas"))
                            } else {
                                handleUploadError("Gagal mengunggah berkas ke server", isPhoto)
                            }
                        } else {
                            handleUploadError("Gagal mendapatkan URL unggah", isPhoto)
                        }
                    }
                    is Resource.Error -> {
                        handleUploadError(resource.message ?: "Gagal menyiapkan unggahan", isPhoto)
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
            val builder = Request.Builder()
                .url(url)
                .put(requestBody)
                .addHeader("Content-Type", contentType)
            uploadOkHttpClient.newCall(builder.build()).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }

    private fun handleUploadError(message: String, isPhoto: Boolean) {
        _uiState.update {
            if (isPhoto) {
                it.copy(
                    isUploadingPhoto = false,
                    formState = it.formState.copy(photoFileName = "", photoKey = null, photoUrl = null)
                )
            } else {
                it.copy(
                    isUploadingAttachment = false,
                    formState = it.formState.copy(attachmentFileName = "", attachmentKey = null, attachmentUrl = null)
                )
            }
        }
        sendEffect(AchievementCreateEffect.ShowToast(message, true))
    }

    /**
     * Rank is required by the server, but 0 satisfies it — only a blank field is missing. Range and
     * whole-number checks run client-side so a typo lands as an inline message instead of a 400.
     */
    private fun rankError(raw: String, blankIsError: Boolean): String? = when {
        raw.isBlank() -> if (blankIsError) "Peringkat wajib diisi (isi 0 bila tanpa peringkat)" else null
        AchievementRank.parse(raw) == null ->
            "Peringkat harus angka bulat ${AchievementRank.MIN}–${AchievementRank.MAX}"
        else -> null
    }

    private fun validateForm(): Boolean {
        val form = _uiState.value.formState

        val errors = AchievementFormErrors(
            participantType = when {
                form.participantType == null -> "Pilih jenis prestasi"
                // Belt and braces behind the filtered dropdown: the server refuses a SCHOOL
                // submission from a non-verifier outright (E-120007), so never send one.
                form.participantType == ParticipantType.SCHOOL &&
                    !_uiState.value.canRecordSchoolAchievement ->
                    "Hanya verifikator yang dapat mencatat prestasi sekolah"
                else -> null
            },
            // Backend requires GROUP to have >= 2 members; self is always included, so >= 1 other.
            members = if (form.participantType == ParticipantType.TEAM && form.members.isEmpty()) {
                "Pilih minimal 1 anggota tim lainnya"
            } else null,
            type = if (form.type == null) "Pilih bidang prestasi" else null,
            level = if (form.level == null) "Pilih tingkat prestasi" else null,
            // Backend enforces minLength: 3 on name — validate client-side so the error is
            // inline/specific instead of a generic 400 from the API (QA: #127).
            name = when {
                form.name.isBlank() -> "Nama prestasi wajib diisi"
                form.name.trim().length < 3 -> "Nama prestasi minimal 3 karakter"
                else -> null
            },
            organizer = if (form.organizer.isBlank()) "Penyelenggara wajib diisi" else null,
            rank = rankError(form.rank, blankIsError = true),
            date = if (form.date.isBlank()) "Tanggal wajib diisi" else null,
            photo = if (form.photoUrl.isNullOrBlank()) "Foto prestasi wajib diunggah" else null,
            attachment = if (form.attachmentUrl.isNullOrBlank()) "Sertifikat/lampiran wajib diunggah" else null
        )

        _uiState.update { it.copy(formErrors = errors) }

        return listOf(
            errors.participantType, errors.members, errors.type, errors.level, errors.name,
            errors.organizer, errors.rank, errors.date, errors.photo, errors.attachment
        ).all { it == null }
    }

    fun submit() {
        if (_uiState.value.isSubmitting) return

        if (!validateForm()) {
            sendEffect(AchievementCreateEffect.ShowToast("Mohon lengkapi formulir dengan benar", true))
            return
        }

        _uiState.update { it.copy(isSubmitting = true, error = null) }

        viewModelScope.launch {
            val form = _uiState.value.formState
            // The server counts members per type: SCHOOL must send exactly none, INDIVIDUAL exactly
            // one, GROUP two or more — anything else is E-120008. Self is the participant on the
            // first two; GROUP adds the picked teammates on top.
            val memberIds = when (form.participantType) {
                ParticipantType.SCHOOL -> emptyList()
                ParticipantType.TEAM -> (listOfNotNull(currentUserId) + form.members).distinct()
                else -> listOfNotNull(currentUserId)
            }

            val req = CreateAchievement(
                participantType = form.participantType?.apiKey ?: ParticipantType.INDIVIDUAL.apiKey,
                memberIds = memberIds,
                type = form.type?.apiKey ?: "",
                level = form.level?.apiKey ?: "",
                name = form.name,
                date = formatToIsoDate(form.date),
                organizer = form.organizer,
                // 0 goes to the wire as 0 — validateForm() already rejected anything that does not
                // parse, so the elvis is unreachable rather than a "blank becomes 0" fallback.
                rank = AchievementRank.parse(form.rank) ?: AchievementRank.NONE,
                photoKey = form.photoKey,
                photoUrl = form.photoUrl,
                attachmentKey = form.attachmentKey,
                attachmentUrl = form.attachmentUrl
            )

            createAchievementUseCase(req).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isSubmitting = true) }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        sendEffect(AchievementCreateEffect.ShowToast("Prestasi berhasil diajukan"))
                        sendEffect(AchievementCreateEffect.NavigateBack)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSubmitting = false, error = result.message) }
                        sendEffect(AchievementCreateEffect.ShowToast(result.message ?: "Terjadi kesalahan", true))
                    }
                    else -> {}
                }
            }
        }
    }

    private fun formatToIsoDate(dateStr: String): String {
        if (dateStr.isBlank()) return ""
        return "${dateStr}T00:00:00.000Z"
    }

    private fun sendEffect(effect: AchievementCreateEffect) {
        viewModelScope.launch { _effect.trySend(effect) }
    }
}
