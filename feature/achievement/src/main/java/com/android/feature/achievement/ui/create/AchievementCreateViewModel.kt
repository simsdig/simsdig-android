package com.android.feature.achievement.ui.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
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

/**
 * Backs both jobs of the achievement form — see [AchievementFormMode]. The rules CR-727 tightened
 * are stated once here and read by whichever mode is running: the photo is required to create and
 * unremovable once filed, the certificate is optional and clearable by a verifier only, and the
 * date window is three years back through today in both.
 */
class AchievementCreateViewModel(
    private val createAchievementUseCase: CreateAchievementUseCase,
    private val updateAchievementUseCase: UpdateAchievementUseCase,
    private val getAchievementDetailUseCase: GetAchievementDetailUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTeamMemberCandidatesUseCase: GetTeamMemberCandidatesUseCase,
    private val createPresignedUrlUseCase: CreatePresignedUrlUseCase,
    private val sessionRepository: SessionRepository,
    private val uploadOkHttpClient: OkHttpClient,
    /**
     * Which day bounds the date window. Injected rather than read from the clock inline so the
     * boundary days are testable; the default is the only value production ever passes.
     */
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementCreateUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<AchievementCreateEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var currentUserId: String? = null

    /**
     * The form exactly as the record was loaded into it, or null while creating.
     *
     * An edit sends only the fields that differ from this. That is not merely tidy: `date` is
     * validated against the three-year window whenever it is present, so restating an old row's
     * out-of-window date would fail the very save CR-727 promises stays possible. Omitting an
     * untouched field is the only way to write the rest of that row at all.
     */
    private var baseline: AchievementFormState? = null

    private var isStarted = false

    /**
     * Entry point for both modes, called once by the screen: [achievementId] null files a new
     * achievement, anything else amends that one.
     *
     * Guarded rather than run from `init` because the id arrives from the nav argument, and because
     * a recomposition must not refetch the record and throw away edits already typed into the form.
     */
    fun start(achievementId: String? = null) {
        if (isStarted) return
        isStarted = true

        if (achievementId != null) {
            _uiState.update { it.copy(mode = AchievementFormMode.Edit(achievementId)) }
        }

        viewModelScope.launch {
            loadCurrentUser()
            // Filtering the current user out of the picker needs currentUserId, so this runs after.
            loadMemberCandidates()
            // Prefill last: it also needs currentUserId, to leave "self" out of the team picker.
            if (achievementId != null) loadRecord(achievementId)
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

    /**
     * The picker only offers dates inside the window, so this check is the belt to that braces —
     * it catches a value that reached the field some other way and keeps the message identical to
     * the one submit would produce.
     */
    fun selectDate(value: String) {
        _uiState.update {
            it.copy(
                formState = it.formState.copy(date = value),
                formErrors = it.formErrors.copy(date = dateError(value, blankIsError = false))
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

    /**
     * Detaches a photo the submitter staged but has not filed yet.
     *
     * A no-op once the achievement exists: CR-727 made the documentation photo permanent, and the
     * edit form renders no control for this at all. The guard is here as well so the rule holds
     * even if some future caller wires one up.
     */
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

    fun pickAttachment(file: ByteArray, fileName: String, mimeType: String) {
        _uiState.update {
            it.copy(
                isUploadingAttachment = true,
                formState = it.formState.copy(attachmentFileName = fileName)
            )
        }
        uploadFile(file, fileName, mimeType, isPhoto = false)
    }

    /**
     * Clears the certificate. On an edit of a record that already carries one this is a verifier's
     * call — Core answers anyone else with `E-120006` — so the control is not rendered for a
     * participant and the state cannot be reached from here either.
     */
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

    /**
     * Fills the form from the stored record.
     *
     * The keys are kept beside the values ([AchievementFormState.storedPhotoKey] /
     * [AchievementFormState.storedAttachmentKey]) so the save can tell an untouched file from a
     * replaced one and leave the untouched one out of the request entirely — Core refuses a file
     * key the caller never staged (`E-120010`, CR-859), and the safest way to restate "unchanged"
     * is to say nothing at all.
     */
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
                        val form = achievement.toFormState()
                        baseline = form
                        _uiState.update {
                            it.copy(isLoadingRecord = false, loadError = null, formState = form)
                        }
                    }
                }

                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingRecord = false, loadError = resource.message ?: "Gagal memuat prestasi")
                }

                else -> {}
            }
        }
    }

    private fun Achievement.toFormState(): AchievementFormState {
        val participant = ParticipantType.fromApiKey(participantType)
        return AchievementFormState(
            participantType = participant.takeIf { it != ParticipantType.UNKNOWN },
            // The form's member list is "everyone but me"; self is added back on save exactly as
            // it is for a create, so the two paths cannot disagree about who is in the list.
            members = members.mapNotNull { it.id }.filter { it != currentUserId },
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

    /**
     * The stored `date` as the picker's `yyyy-MM-dd`.
     *
     * Read in UTC, matching how the detail screen renders it: the server stores an achievement at
     * UTC midnight, so resolving it in the device's zone would show the previous day to anyone west
     * of Greenwich — and then save that wrong day back.
     */
    private fun toCalendarDate(raw: String?): String {
        val text = raw?.takeIf { it.isNotBlank() } ?: return ""
        return runCatching { Instant.parse(text).atZone(ZoneOffset.UTC).toLocalDate().toString() }
            .getOrElse { AchievementDateWindow.parse(text.take(10))?.toString().orEmpty() }
    }

    /** An S3 key rendered as something to read: the object name, without the path it sits under. */
    private fun String?.toDisplayFileName(): String =
        this?.substringAfterLast('/')?.takeIf { it.isNotBlank() }.orEmpty()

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

    /**
     * The three-year window, as a message. A blank field is "missing" rather than "out of range",
     * and the range itself is [AchievementDateWindow] so the bound the picker offers and the bound
     * checked here are the same number (CR-727).
     */
    private fun dateError(raw: String, blankIsError: Boolean): String? {
        val parsed = AchievementDateWindow.parse(raw)
            ?: return if (blankIsError) "Tanggal wajib diisi" else null
        return if (AchievementDateWindow.contains(parsed, today())) {
            null
        } else {
            AchievementDateWindow.outOfWindowMessage()
        }
    }

    /**
     * Whether the value [select] points at still matches the record as it was loaded. Always false
     * while creating, where there is no record to have carried anything over from.
     */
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
            // A date carried over untouched from the record is not part of this write, so the
            // window does not bind it — that is the whole exception CR-727 carved out for rows
            // saved under the old 70-year bound.
            date = if (isUntouched { it.date }) null else dateError(form.date, blankIsError = true),
            // Required to file a new achievement — an approved one is published on the school
            // website and an entry with no photo is not publishable (CR-727). Not required to edit:
            // a row saved before the rule may legitimately carry none, and demanding one here would
            // strand it.
            photo = if (state.isPhotoRequired && !form.hasPhoto) {
                "Foto prestasi wajib diunggah"
            } else null,
            // The certificate is optional by design — not every award ships one. It was required
            // here until CR-727 said otherwise, which blocked every submission that had none.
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

    /**
     * The server counts members per type: SCHOOL must send exactly none, INDIVIDUAL exactly one,
     * GROUP two or more — anything else is `E-120008`. Self is the participant on the first two;
     * GROUP adds the picked teammates on top.
     */
    private fun memberIdsFor(form: AchievementFormState): List<String> = when (form.participantType) {
        ParticipantType.SCHOOL -> emptyList()
        ParticipantType.TEAM -> (listOfNotNull(currentUserId) + form.members).distinct()
        else -> listOfNotNull(currentUserId)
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
                // 0 goes to the wire as 0 — validateForm() already rejected anything that does not
                // parse, so the elvis is unreachable rather than a "blank becomes 0" fallback.
                rank = AchievementRank.parse(form.rank) ?: AchievementRank.NONE,
                photoKey = form.photoKey,
                photoUrl = form.photoUrl,
                attachmentKey = form.attachmentKey,
                attachmentUrl = form.attachmentUrl
            )

            createAchievementUseCase(req).collect { result ->
                handleSaveResult(result, successMessage = "Prestasi berhasil diajukan")
            }
        }
    }

    /**
     * Sends only what this edit actually changes; every absent key tells the server to leave that
     * column alone.
     *
     * Both file keys are deliberately omitted when untouched rather than restated. Core accepts a
     * restatement as a no-op, but it also refuses any key the caller did not stage itself
     * (`E-120010`, CR-859) — saying nothing cannot be wrong, and it is also what lets a row with no
     * stored photo be saved at all, since the photo has no "clear" to express (CR-727).
     */
    private fun saveEdit(achievementId: String) {
        viewModelScope.launch {
            val form = _uiState.value.formState

            val loaded = baseline

            /** The value, or null when this edit did not change it — an absent key on the wire. */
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

    /** What this save does to the certificate — see [UpdateAchievement.AttachmentEdit]. */
    private fun attachmentEdit(form: AchievementFormState): UpdateAchievement.AttachmentEdit {
        val current = form.attachmentKey
        return when {
            current == form.storedAttachmentKey -> UpdateAchievement.AttachmentEdit.Unchanged
            current != null -> UpdateAchievement.AttachmentEdit.Set(current)
            // Had one, has none now. Only reachable for a verifier: `canClearAttachment` gates both
            // the control and `removeAttachment` itself for everyone else (`E-120006`).
            else -> UpdateAchievement.AttachmentEdit.Clear
        }
    }

    /**
     * The tail both saves share. A refusal that names an input is written onto that input instead
     * of being flattened into the toast, so "Tanggal maksimal 3 tahun lalu" lands under the date
     * field rather than floating above the form (CR-727).
     */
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

    /**
     * Writes the server's own messages onto the fields they name.
     *
     * The names are Core's request keys, not this form's property names, so the two are mapped
     * explicitly — an unmapped one, or a `_root` error that belongs to no input, is left to the
     * toast rather than dropped onto the nearest field.
     */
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
        viewModelScope.launch { _effect.trySend(effect) }
    }
}
