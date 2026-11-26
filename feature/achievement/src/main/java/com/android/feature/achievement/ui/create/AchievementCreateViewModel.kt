package com.android.feature.achievement.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.FieldError
import com.android.feature.achievement.domain.model.Achievement
import com.android.feature.achievement.domain.model.AchievementDateWindow
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementRank
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.CreateAchievement
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.domain.model.TeamMemberCandidate
import com.android.feature.achievement.domain.model.UpdateAchievement
import com.android.feature.achievement.domain.usecase.CreateAchievementUseCase
import com.android.feature.achievement.domain.usecase.GetAchievementDetailUseCase
import com.android.feature.achievement.domain.usecase.GetTeamMemberCandidatesUseCase
import com.android.feature.achievement.domain.usecase.UpdateAchievementUseCase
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AchievementCreateViewModel(
    private val createAchievementUseCase: CreateAchievementUseCase,
    private val updateAchievementUseCase: UpdateAchievementUseCase,
    private val getAchievementDetailUseCase: GetAchievementDetailUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTeamMemberCandidatesUseCase: GetTeamMemberCandidatesUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val sessionRepository: SessionRepository,
    private val uploadOkHttpClient: OkHttpClient,
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var currentUserId: String? = null

    private var baseline: AchievementFormState? = null

    private var allCandidates: List<TeamMemberCandidate> = emptyList()

    /**
     * Who an individual record belongs to when the editor is not a member of it. The form cannot
     * carry it for INDIVIDUAL (the picker is hidden and switching type clears the picks), yet the
     * save must keep it.
     */
    private var recordOwnerId: String? = null

    private var isStarted = false

    fun start(achievementId: String? = null) {
        if (isStarted) return
        isStarted = true

        if (achievementId != null) {
            _uiState.update { it.copy(mode = AchievementFormMode.Edit(achievementId)) }
        }

        viewModelScope.launch {
            loadCurrentUser()
            loadMemberCandidates()
            if (achievementId != null) loadRecord(achievementId)
        }
        observeVerifierAccess()
    }

    private fun observeVerifierAccess() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                val holdsVerify = ability.can(AccessCatalog.verifyAchievement)
                _uiState.update { state ->
                    val picked = state.formState.participantType
                    val stillAllowed = holdsVerify || picked != ParticipantType.SCHOOL
                    state.copy(
                        holdsVerifyAchievement = holdsVerify,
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

    fun updateType(value: AchievementType) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(type = value),
                formErrors = it.formErrors.copy(type = null)
            )
        }
    }

    fun updateLevel(value: AchievementLevel) {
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
                formErrors = it.formErrors.copy(rank = rankError(digits, blankIsError = false))
            )
        }
    }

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
                formErrors = it.formErrors.copy(date = dateError(value, blankIsError = false))
            )
        }
    }

    fun pickPhoto(picked: PickedFile) {
        val refusal = achievementPhotoRefusal(picked)
        if (refusal != null) {
            showValidationError(refusal)
            return
        }
        val file = picked as PickedFile.Read
        val fileName = file.name ?: "foto"
        _uiState.update {
            it.copy(
                isUploadingPhoto = true,
                formState = it.formState.copy(photoFileName = fileName)
            )
        }
        uploadFile(file.bytes, fileName, file.mimeType.orEmpty(), isPhoto = true)
    }

    fun removePhoto() {
        if (!_uiState.value.canClearPhoto) return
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

    fun pickAttachment(picked: PickedFile) {
        val refusal = achievementAttachmentRefusal(picked)
        if (refusal != null) {
            showValidationError(refusal)
            return
        }
        val file = picked as PickedFile.Read
        val fileName = file.name ?: "lampiran"
        _uiState.update {
            it.copy(
                isUploadingAttachment = true,
                formState = it.formState.copy(attachmentFileName = fileName)
            )
        }
        uploadFile(file.bytes, fileName, file.mimeType.orEmpty(), isPhoto = false)
    }

    fun removeAttachment() {
        if (!_uiState.value.canClearAttachment) return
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
                allCandidates = resource.data.orEmpty()
                _uiState.update { it.copy(isLoadingMemberCandidates = false) }
                publishCandidates()
            }
            is Resource.Error -> {
                _uiState.update { it.copy(isLoadingMemberCandidates = false) }
            }
            else -> {}
        }
    }

    private fun publishCandidates() {
        val hidden = if (_uiState.value.hasImplicitSelf) currentUserId else null
        val options = allCandidates
            .filter { it.id != hidden }
            .map { DropdownOption(it.id, it.name) }
        _uiState.update { it.copy(memberCandidates = options) }
    }

    private suspend fun loadRecord(achievementId: String) {
        _uiState.update { it.copy(isLoadingRecord = true, loadError = null) }

        getAchievementDetailUseCase(achievementId).collect { resource ->
            when (resource) {
                is Resource.Loading -> _uiState.update { it.copy(isLoadingRecord = true) }

                is Resource.Success -> {
                    val achievement = resource.data
                    if (achievement == null) {
                        _uiState.update {
                            it.copy(isLoadingRecord = false, loadError = "Prestasi tidak ditemukan")
                        }
                    } else {
                        val implicitSelf = achievement.hasImplicitSelf()
                        val form = achievement.toFormState(implicitSelf)
                        baseline = form
                        recordOwnerId = if (implicitSelf) null else achievement.owner()
                        _uiState.update {
                            it.copy(
                                isLoadingRecord = false,
                                loadError = null,
                                formState = form,
                                hasImplicitSelf = implicitSelf
                            )
                        }
                        publishCandidates()
                    }
                }

                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingRecord = false, loadError = resource.message ?: "Gagal memuat prestasi")
                }

                else -> {}
            }
        }
    }

    /**
     * A verifier can amend a record they are not part of. Treating them as its implicit member
     * there would write them in as a participant and drop the real one on the next type or member
     * change.
     */
    private fun Achievement.hasImplicitSelf(): Boolean {
        if (ParticipantType.fromApiKey(participantType) == ParticipantType.SCHOOL) return true
        val userId = currentUserId ?: return false
        return userId in members.mapNotNull { it.id }
    }

    // The submitter is the participant a verifier's INDIVIDUAL edit must keep; the first member is
    // only a fallback for a record whose submitter is not among its members.
    private fun Achievement.owner(): String? {
        val ids = members.mapNotNull { it.id }
        return submittedById?.takeIf { it in ids } ?: ids.firstOrNull()
    }

    private fun Achievement.toFormState(implicitSelf: Boolean): AchievementFormState {
        val participant = ParticipantType.fromApiKey(participantType)
        return AchievementFormState(
            participantType = participant.takeIf { it != ParticipantType.UNKNOWN },
            members = members.mapNotNull { it.id }.filter { !implicitSelf || it != currentUserId },
            type = type?.let(AchievementType::fromApiKey),
            level = level?.let(AchievementLevel::fromApiKey),
            name = name.orEmpty(),
            organizer = organizer.orEmpty(),
            rank = rank?.toString().orEmpty(),
            date = toCalendarDate(date),
            photoFileName = photoKey.toDisplayFileName(),
            photoKey = photoKey,
            photoUrl = photoUrl,
            storedPhotoKey = photoKey,
            attachmentFileName = attachmentKey.toDisplayFileName(),
            attachmentKey = attachmentKey,
            attachmentUrl = attachmentUrl,
            storedAttachmentKey = attachmentKey
        )
    }

    private fun toCalendarDate(raw: String?): String {
        val text = raw?.takeIf { it.isNotBlank() } ?: return ""
        return runCatching { Instant.parse(text).atZone(ZoneOffset.UTC).toLocalDate().toString() }
            .getOrElse { AchievementDateWindow.parse(text.take(10))?.toString().orEmpty() }
    }

    private fun String?.toDisplayFileName(): String =
        this?.substringAfterLast('/')?.takeIf { it.isNotBlank() }.orEmpty()

    private fun uploadFile(file: ByteArray, fileName: String, mimeType: String, isPhoto: Boolean) {
        viewModelScope.launch {
            val reqPresigned = CreatePresigned(
                fileName = fileName,
                fileSize = file.size.toLong(),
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

    private fun rankError(raw: String, blankIsError: Boolean): String? = when {
        raw.isBlank() -> if (blankIsError) "Peringkat wajib diisi (isi 0 bila tanpa peringkat)" else null
        AchievementRank.parse(raw) == null ->
            "Peringkat harus angka bulat ${AchievementRank.MIN}–${AchievementRank.MAX}"
        else -> null
    }

    private fun dateError(raw: String, blankIsError: Boolean): String? {
        val parsed = AchievementDateWindow.parse(raw)
            ?: return if (blankIsError) "Tanggal wajib diisi" else null
        return if (AchievementDateWindow.contains(parsed, today())) {
            null
        } else {
            AchievementDateWindow.outOfWindowMessage()
        }
    }

    private fun <T> isUntouched(select: (AchievementFormState) -> T): Boolean {
        val loaded = baseline ?: return false
        return select(loaded) == select(_uiState.value.formState)
    }

    private fun validateForm(): Boolean {
        val state = _uiState.value
        val form = state.formState

        val errors = AchievementFormErrors(
            participantType = when {
                form.participantType == null -> "Pilih jenis prestasi"
                // Belt and braces behind the filtered dropdown: the server refuses a SCHOOL
                // submission from a non-verifier outright (E-120007), so never send one.
                form.participantType == ParticipantType.SCHOOL &&
                    !state.canRecordSchoolAchievement ->
                    "Hanya verifikator yang dapat mencatat prestasi sekolah"
                else -> null
            },
            members = when {
                form.participantType != ParticipantType.TEAM -> null
                state.hasImplicitSelf && form.members.isEmpty() -> "Pilih minimal 1 anggota tim lainnya"
                !state.hasImplicitSelf && form.members.distinct().size < 2 -> "Pilih minimal 2 anggota tim"
                else -> null
            },
            type = if (form.type == null) "Pilih bidang prestasi" else null,
            level = if (form.level == null) "Pilih tingkat prestasi" else null,
            name = when {
                form.name.isBlank() -> "Nama prestasi wajib diisi"
                form.name.trim().length < 3 -> "Nama prestasi minimal 3 karakter"
                else -> null
            },
            organizer = if (form.organizer.isBlank()) "Penyelenggara wajib diisi" else null,
            rank = rankError(form.rank, blankIsError = true),
            date = if (isUntouched { it.date }) null else dateError(form.date, blankIsError = true),
            photo = if (state.isPhotoRequired && !form.hasPhoto) {
                "Foto prestasi wajib diunggah"
            } else null,
            attachment = null
        )

        _uiState.update { it.copy(formErrors = errors) }

        return listOf(
            errors.participantType, errors.members, errors.type, errors.level, errors.name,
            errors.organizer, errors.rank, errors.date, errors.photo, errors.attachment
        ).all { it == null }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isLoadingRecord) return

        if (!validateForm()) {
            sendEffect(AchievementCreateEffect.ShowToast("Mohon lengkapi formulir dengan benar", true))
            return
        }

        _uiState.update { it.copy(isSubmitting = true, error = null) }

        val editedId = state.mode.achievementId
        if (editedId != null) saveEdit(editedId) else saveNew()
    }

    private fun memberIdsFor(form: AchievementFormState): List<String> {
        if (form.participantType == ParticipantType.SCHOOL) return emptyList()
        if (!_uiState.value.hasImplicitSelf) {
            return if (form.participantType == ParticipantType.TEAM) {
                form.members.distinct()
            } else {
                listOfNotNull(recordOwnerId)
            }
        }
        return if (form.participantType == ParticipantType.TEAM) {
            (listOfNotNull(currentUserId) + form.members).distinct()
        } else {
            listOfNotNull(currentUserId)
        }
    }

    private fun saveNew() {
        viewModelScope.launch {
            val form = _uiState.value.formState
            val memberIds = memberIdsFor(form)

            val req = CreateAchievement(
                participantType = form.participantType?.apiKey ?: ParticipantType.INDIVIDUAL.apiKey,
                memberIds = memberIds,
                type = form.type?.apiKey ?: "",
                level = form.level?.apiKey ?: "",
                name = form.name,
                date = formatToIsoDate(form.date),
                organizer = form.organizer,
                rank = AchievementRank.parse(form.rank) ?: AchievementRank.NONE,
                photoKey = form.photoKey,
                attachmentKey = form.attachmentKey
            )

            createAchievementUseCase(req).collect { result ->
                handleSaveResult(result, successMessage = "Prestasi berhasil diajukan")
            }
        }
    }

    private fun saveEdit(achievementId: String) {
        viewModelScope.launch {
            val form = _uiState.value.formState

            val loaded = baseline

            fun <T : Any> changed(select: (AchievementFormState) -> T?): T? {
                val current = select(form)
                return if (loaded != null && select(loaded) == current) null else current
            }

            val members = memberIdsFor(form)

            val req = UpdateAchievement(
                id = achievementId,
                participantType = changed { it.participantType }?.apiKey,
                memberIds = members.takeIf { loaded == null || memberIdsFor(loaded) != it },
                type = changed { it.type }?.apiKey,
                level = changed { it.level }?.apiKey,
                name = changed { it.name },
                date = changed { it.date }?.let(::formatToIsoDate),
                organizer = changed { it.organizer },
                rank = changed { it.rank }?.let(AchievementRank::parse),
                photoKey = form.photoKey?.takeIf { it != form.storedPhotoKey },
                attachmentKey = attachmentEdit(form)
            )

            updateAchievementUseCase(req).collect { result ->
                handleSaveResult(result, successMessage = "Perubahan prestasi tersimpan")
            }
        }
    }

    private fun attachmentEdit(form: AchievementFormState): UpdateAchievement.AttachmentEdit {
        val current = form.attachmentKey
        return when {
            current == form.storedAttachmentKey -> UpdateAchievement.AttachmentEdit.Unchanged
            current != null -> UpdateAchievement.AttachmentEdit.Set(current)
            else -> UpdateAchievement.AttachmentEdit.Clear
        }
    }

    private fun handleSaveResult(result: Resource<Achievement>, successMessage: String) {
        when (result) {
            is Resource.Loading -> _uiState.update { it.copy(isSubmitting = true) }

            is Resource.Success -> {
                _uiState.update { it.copy(isSubmitting = false) }
                sendEffect(AchievementCreateEffect.ShowToast(successMessage))
                sendEffect(AchievementCreateEffect.NavigateBack)
            }

            is Resource.Error -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        error = result.message,
                        formErrors = it.formErrors.withServerErrors(result.fieldErrors)
                    )
                }
                sendEffect(AchievementCreateEffect.ShowToast(result.message ?: "Terjadi kesalahan", true))
            }

            else -> {}
        }
    }

    private fun AchievementFormErrors.withServerErrors(
        fieldErrors: List<FieldError>
    ): AchievementFormErrors {
        if (fieldErrors.isEmpty()) return this
        val byField = fieldErrors.associate { it.field to it.message }
        return copy(
            participantType = byField["participantType"] ?: participantType,
            members = byField["members"] ?: members,
            type = byField["type"] ?: type,
            level = byField["level"] ?: level,
            name = byField["name"] ?: name,
            organizer = byField["organizer"] ?: organizer,
            rank = byField["rank"] ?: rank,
            date = byField["date"] ?: date,
            photo = byField["photoKey"] ?: photo,
            attachment = byField["attachmentKey"] ?: attachment
        )
    }

    private fun formatToIsoDate(dateStr: String): String {
        if (dateStr.isBlank()) return ""
        return "${dateStr}T00:00:00.000Z"
    }

    private fun sendEffect(effect: AchievementCreateEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }
}
