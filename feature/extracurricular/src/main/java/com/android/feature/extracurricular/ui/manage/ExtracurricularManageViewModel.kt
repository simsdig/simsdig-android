package com.android.feature.extracurricular.ui.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.usecase.AddExternalMemberUseCase
import com.android.feature.extracurricular.domain.usecase.GetManagedClubUseCase
import com.android.feature.extracurricular.domain.usecase.RemoveMemberUseCase
import com.android.feature.extracurricular.domain.usecase.ReviewMemberUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateClubUseCase
import com.android.feature.extracurricular.domain.usecase.UpdateMemberRoleUseCase
import com.android.feature.extracurricular.domain.usecase.UploadExtracurricularImageUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The pembina's console for one club: the review queue, the roster, and the club record itself.
 *
 * Members are written the moment they are acted on. The record is edited as a draft and committed
 * by one save, because the server replaces every array it receives wholesale — piecemeal writes
 * would rewrite rows nobody touched.
 *
 * Every write is followed by a refetch rather than a local patch of [ExtracurricularManageUiState.club].
 * The server decides more here than the request says — a review is refused once someone else has
 * already settled the row, and saving renumbers the lists — so re-reading is what keeps the screen
 * honest.
 */
class ExtracurricularManageViewModel(
    private val getManagedClub: GetManagedClubUseCase,
    private val reviewMember: ReviewMemberUseCase,
    private val updateMemberRole: UpdateMemberRoleUseCase,
    private val removeMember: RemoveMemberUseCase,
    private val addExternalMember: AddExternalMemberUseCase,
    private val updateClub: UpdateClubUseCase,
    private val uploadImage: UploadExtracurricularImageUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtracurricularManageUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExtracurricularManageEffect>()
    val effect = _effect.receiveAsFlow()

    private var clubId: String? = null

    /**
     * Held so a new read cancels the one before it. Every write ends in a refetch, and two writes
     * in quick succession would otherwise race: whichever response lands last wins, which can be
     * the older one — putting an applicant you just approved back in the queue.
     */
    private var refreshJob: Job? = null

    fun load(id: String) {
        if (id.isBlank() || clubId == id) return
        clubId = id
        refresh(resetDraft = true)
    }

    fun retry() {
        refresh(resetDraft = true)
    }

    fun onTabChange(tab: ManageTab) {
        _uiState.update { it.copy(tab = tab) }
    }

    fun dismissDialog() {
        if (_uiState.value.isDialogSubmitting) return
        _uiState.update { it.copy(dialog = null) }
    }

    // ---------- Members ----------

    fun onApprove(member: ExtracurricularMember) {
        val id = clubId ?: return
        val memberId = member.id ?: return
        if (_uiState.value.busyMemberId != null) return

        _uiState.update { it.copy(busyMemberId = memberId) }
        viewModelScope.launch {
            val result = reviewMember(clubId = id, memberId = memberId, approve = true)
            // Released only after the refetch, not after the write: in between, the row is still
            // drawn as pending, and a second tap would review a row the server has already settled.
            finish(result, success = "${member.name} disetujui")
            _uiState.update { it.copy(busyMemberId = null) }
        }
    }

    fun onRejectClick(member: ExtracurricularMember) {
        _uiState.update { it.copy(dialog = ManageDialog.Reject(member)) }
    }

    fun onRejectNoteChange(note: String) {
        updateDialog<ManageDialog.Reject> { it.copy(note = note, error = null) }
    }

    fun confirmReject() {
        val id = clubId ?: return
        val dialog = _uiState.value.dialog as? ManageDialog.Reject ?: return
        val memberId = dialog.member.id ?: return
        val note = dialog.note.trim()
        // The server refuses a rejection with no reason, and it is the only thing the applicant
        // will be shown — so the field is required here too rather than failing at the round trip.
        val noteError = when {
            note.isEmpty() -> "Alasan penolakan wajib diisi"
            note.length > FieldLimits.REVIEW_NOTE -> "Alasan maksimal ${FieldLimits.REVIEW_NOTE} karakter"
            else -> null
        }
        if (noteError != null) {
            updateDialog<ManageDialog.Reject> { it.copy(error = noteError) }
            return
        }

        submitDialog(
            action = { reviewMember(clubId = id, memberId = memberId, approve = false, note = note) },
            success = "Pengajuan ${dialog.member.name} ditolak",
        )
    }

    fun onEditRoleClick(member: ExtracurricularMember) {
        _uiState.update {
            it.copy(
                dialog = ManageDialog.EditRole(
                    member = member,
                    draft = MemberDraft(
                        name = member.name,
                        role = member.role,
                        roleLabel = member.roleLabel.orEmpty(),
                    ),
                )
            )
        }
    }

    fun onAddMemberClick() {
        _uiState.update { it.copy(dialog = ManageDialog.AddMember()) }
    }

    fun onMemberDraftChange(draft: MemberDraft) {
        val cleared = draft.copy(error = null)
        when (_uiState.value.dialog) {
            is ManageDialog.EditRole -> updateDialog<ManageDialog.EditRole> { it.copy(draft = cleared) }
            is ManageDialog.AddMember -> updateDialog<ManageDialog.AddMember> { it.copy(draft = cleared) }
            else -> Unit
        }
    }

    fun confirmMemberDraft() {
        val id = clubId ?: return
        when (val dialog = _uiState.value.dialog) {
            is ManageDialog.EditRole -> {
                val label = dialog.draft.roleLabel.trim().takeIf { it.isNotBlank() }
                // Blanking the field cannot reach the server: its schema accepts a non-empty string
                // or nothing at all, so an omitted key leaves the old label standing. Saying so
                // beats reporting a success that did not happen.
                val error = when {
                    label == null && !dialog.member.roleLabel.isNullOrBlank() ->
                        "Sebutan tidak bisa dikosongkan dari aplikasi, hanya diganti"
                    else -> roleLabelError(label)
                }
                if (error != null) {
                    updateDialog<ManageDialog.EditRole> { it.copy(draft = it.draft.copy(error = error)) }
                    return
                }
                submitDialog(
                    action = {
                        updateMemberRole(
                            clubId = id,
                            member = dialog.member,
                            role = dialog.draft.role,
                            roleLabel = label,
                        )
                    },
                    success = "Peran ${dialog.member.name} diperbarui",
                )
            }

            is ManageDialog.AddMember -> {
                val name = dialog.draft.name.trim()
                val label = dialog.draft.roleLabel.trim().takeIf { it.isNotBlank() }
                val error = when {
                    name.isEmpty() -> "Nama wajib diisi"
                    name.length > FieldLimits.MEMBER_NAME ->
                        "Nama maksimal ${FieldLimits.MEMBER_NAME} karakter"
                    else -> roleLabelError(label)
                }
                if (error != null) {
                    updateDialog<ManageDialog.AddMember> { it.copy(draft = it.draft.copy(error = error)) }
                    return
                }
                submitDialog(
                    action = {
                        addExternalMember(clubId = id, name = name, role = dialog.draft.role, roleLabel = label)
                    },
                    success = "$name ditambahkan",
                )
            }

            else -> Unit
        }
    }

    private fun roleLabelError(label: String?): String? =
        if (label != null && label.length > FieldLimits.ROLE_LABEL) {
            "Sebutan maksimal ${FieldLimits.ROLE_LABEL} karakter"
        } else {
            null
        }

    fun onRemoveMemberClick(member: ExtracurricularMember) {
        _uiState.update { it.copy(dialog = ManageDialog.RemoveMember(member)) }
    }

    fun confirmRemoveMember() {
        val id = clubId ?: return
        val dialog = _uiState.value.dialog as? ManageDialog.RemoveMember ?: return
        val memberId = dialog.member.id ?: return

        submitDialog(
            action = { removeMember(clubId = id, memberId = memberId) },
            success = "${dialog.member.name} dikeluarkan",
        )
    }

    // ---------- The club record ----------

    /** Every field on the Profil tab funnels through here — the tab edits the draft directly. */
    fun onDraftChange(draft: ExtracurricularDraft) {
        _uiState.update { if (it.draft == null) it else it.copy(draft = draft) }
    }

    fun onAddScheduleClick() {
        _uiState.update { it.copy(dialog = ManageDialog.EditSchedule(index = null, draft = ScheduleDraft())) }
    }

    fun onEditScheduleClick(index: Int) {
        val schedule = _uiState.value.schedules.getOrNull(index) ?: return
        _uiState.update {
            it.copy(dialog = ManageDialog.EditSchedule(index = index, draft = ScheduleDraft.from(schedule)))
        }
    }

    fun onScheduleDraftChange(draft: ScheduleDraft) {
        updateDialog<ManageDialog.EditSchedule> { it.copy(draft = draft.copy(error = null)) }
    }

    fun confirmScheduleDraft() {
        val dialog = _uiState.value.dialog as? ManageDialog.EditSchedule ?: return
        val validated = dialog.draft.validate()
        if (validated.error != null) {
            updateDialog<ManageDialog.EditSchedule> { it.copy(draft = validated) }
            return
        }
        editDraft { it.copy(schedules = it.schedules.replacingOrAdding(dialog.index, validated.toSchedule())) }
    }

    fun onDeleteSchedule(index: Int) {
        editDraft(closeDialog = false) { it.copy(schedules = it.schedules.removingAt(index)) }
    }

    fun onAddProgramClick() {
        _uiState.update { it.copy(dialog = ManageDialog.EditProgram(index = null, draft = ProgramDraft())) }
    }

    fun onEditProgramClick(index: Int) {
        val program = _uiState.value.programs.getOrNull(index) ?: return
        _uiState.update {
            it.copy(dialog = ManageDialog.EditProgram(index = index, draft = ProgramDraft.from(program)))
        }
    }

    fun onProgramDraftChange(draft: ProgramDraft) {
        updateDialog<ManageDialog.EditProgram> { it.copy(draft = draft.copy(error = null)) }
    }

    fun confirmProgramDraft() {
        val dialog = _uiState.value.dialog as? ManageDialog.EditProgram ?: return
        val validated = dialog.draft.validate()
        if (validated.error != null) {
            updateDialog<ManageDialog.EditProgram> { it.copy(draft = validated) }
            return
        }
        editDraft { it.copy(programs = it.programs.replacingOrAdding(dialog.index, validated.toProgram())) }
    }

    fun onDeleteProgram(index: Int) {
        editDraft(closeDialog = false) { it.copy(programs = it.programs.removingAt(index)) }
    }

    fun onAddFaqClick() {
        _uiState.update { it.copy(dialog = ManageDialog.EditFaq(index = null, draft = FaqDraft())) }
    }

    fun onEditFaqClick(index: Int) {
        val faq = _uiState.value.faqs.getOrNull(index) ?: return
        _uiState.update { it.copy(dialog = ManageDialog.EditFaq(index = index, draft = FaqDraft.from(faq))) }
    }

    fun onFaqDraftChange(draft: FaqDraft) {
        updateDialog<ManageDialog.EditFaq> { it.copy(draft = draft.copy(error = null)) }
    }

    fun confirmFaqDraft() {
        val dialog = _uiState.value.dialog as? ManageDialog.EditFaq ?: return
        val validated = dialog.draft.validate()
        if (validated.error != null) {
            updateDialog<ManageDialog.EditFaq> { it.copy(draft = validated) }
            return
        }
        editDraft { it.copy(faqs = it.faqs.replacingOrAdding(dialog.index, validated.toFaq())) }
    }

    fun onDeleteFaq(index: Int) {
        editDraft(closeDialog = false) { it.copy(faqs = it.faqs.removingAt(index)) }
    }

    // ---------- Images ----------

    /**
     * Uploads the picked image and records the key it landed under. Nothing is saved yet: the
     * object sits in the staging prefix until the club is saved, and expires by itself if it
     * never is. [previewUri] is the local file, shown until the record comes back with a CDN URL.
     */
    fun onImagePicked(
        target: ImageTarget,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        previewUri: String,
    ) {
        if (_uiState.value.uploading != null) return
        _uiState.update { it.copy(uploading = target) }
        viewModelScope.launch {
            when (val result = uploadImage(fileName = fileName, mimeType = mimeType, bytes = bytes)) {
                is Resource.Success -> {
                    val key = result.data.orEmpty()
                    when (target) {
                        ImageTarget.BANNER ->
                            editDraft(closeDialog = false) { it.copy(imageKey = key, imageUrl = previewUri) }

                        ImageTarget.PROGRAM -> updateDialog<ManageDialog.EditProgram> { dialog ->
                            dialog.copy(draft = dialog.draft.copy(imageKey = key, imageUrl = previewUri))
                        }
                    }
                }

                else -> _effect.trySend(
                    ExtracurricularManageEffect.ShowToast(
                        result.message ?: "Gagal mengunggah gambar",
                        isError = true,
                    )
                )
            }
            _uiState.update { it.copy(uploading = null) }
        }
    }

    fun onBannerRemoved() {
        editDraft(closeDialog = false) { it.copy(imageKey = null, imageUrl = null) }
    }

    fun onProgramImageRemoved() {
        updateDialog<ManageDialog.EditProgram> { it.copy(draft = it.draft.copy(imageKey = null, imageUrl = null)) }
    }

    // ---------- Saving ----------

    fun discardChanges() {
        val club = _uiState.value.club ?: return
        _uiState.update { it.copy(draft = ExtracurricularDraft.from(club)) }
    }

    fun save() {
        val id = clubId ?: return
        val state = _uiState.value
        val club = state.club ?: return
        val draft = state.draft ?: return
        if (state.isSaving || !state.hasUnsavedChanges) return

        val error = validate(draft)
        if (error != null) {
            _effect.trySend(ExtracurricularManageEffect.ShowToast(error, isError = true))
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = updateClub(clubId = id, original = club, draft = draft)
            // The draft has just become the record, so the refetch adopts it — the server renumbers
            // the rows it rewrote, and this screen should be showing those. The flag outlives the
            // write so nothing can be typed into lists that are about to be replaced.
            finish(result, success = "Perubahan disimpan", resetDraft = true)
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    /** The two fields the server refuses outright, checked before the round trip rather than after. */
    private fun validate(draft: ExtracurricularDraft): String? = when {
        draft.title.trim().length < FieldLimits.TITLE_MIN -> "Judul minimal ${FieldLimits.TITLE_MIN} karakter"
        draft.title.trim().length > FieldLimits.TITLE -> "Judul maksimal ${FieldLimits.TITLE} karakter"
        draft.shortDescription.isBlank() -> "Deskripsi singkat wajib diisi"
        draft.shortDescription.trim().length > FieldLimits.SHORT_DESCRIPTION ->
            "Deskripsi singkat maksimal ${FieldLimits.SHORT_DESCRIPTION} karakter"
        (draft.contactPhone?.length ?: 0) > FieldLimits.CONTACT_PHONE ->
            "Nomor telepon maksimal ${FieldLimits.CONTACT_PHONE} karakter"
        draft.contactEmail?.let { !it.contains("@") } == true -> "Email tidak valid"
        else -> null
    }

    // ---------- Plumbing ----------

    /**
     * Applies an edit to the draft, closing the dialog that made it. Silently does nothing before
     * the record has loaded — there is no draft to edit until then.
     */
    private fun editDraft(
        closeDialog: Boolean = true,
        transform: (ExtracurricularDraft) -> ExtracurricularDraft,
    ) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = transform(draft), dialog = if (closeDialog) null else state.dialog)
        }
    }

    /**
     * Re-reads the record, replacing any read still in flight.
     *
     * [resetDraft] says what to do with a half-finished edit. Every member write ends in a refetch
     * too, and approving an applicant must not throw away the schedule the pembina was midway
     * through typing — so by default an edited draft survives the reload, and only an explicit
     * (re)load or the save that just committed it adopts the server's copy.
     */
    private fun refresh(resetDraft: Boolean = false) {
        val id = clubId ?: return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            getManagedClub(id).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = it.club == null, error = null)
                    }

                    is Resource.Success -> _uiState.update { state ->
                        val club = result.data ?: return@update state.copy(isLoading = false, error = null)
                        // The draft is not adopted while a list editor is open: the dialog
                        // addresses a row by position, and swapping the list under it would send
                        // the edit to whatever now sits at that index.
                        val editing = state.dialog is ManageDialog.EditSchedule ||
                            state.dialog is ManageDialog.EditProgram ||
                            state.dialog is ManageDialog.EditFaq
                        val adopt = state.draft == null || (!editing && (resetDraft || !state.hasUnsavedChanges))
                        state.copy(
                            isLoading = false,
                            club = club,
                            error = null,
                            draft = if (adopt) ExtracurricularDraft.from(club) else state.draft,
                            // A dialog whose member is gone — already settled, or removed by
                            // someone else — can only fail from here, so it goes with them.
                            dialog = state.dialog?.takeIf { it.survives(club) },
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                        // With nothing on screen the error card says it. With the record already
                        // showing, a failed refetch is invisible — the write it followed reported
                        // success and the stale row just sits there — so it has to speak up.
                        if (_uiState.value.club != null) {
                            _effect.trySend(
                                ExtracurricularManageEffect.ShowToast(
                                    result.message ?: "Gagal memuat ulang data",
                                    isError = true,
                                )
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    /**
     * Runs a dialog's write with the dialog held open and disabled until it answers, then closes
     * it on success. A failure leaves the form standing so what the user typed is not thrown away.
     */
    private fun submitDialog(
        action: suspend () -> Resource<Unit>,
        success: String,
    ) {
        if (_uiState.value.isDialogSubmitting) return
        _uiState.update { it.copy(isDialogSubmitting = true) }
        viewModelScope.launch {
            val result = action()
            _uiState.update {
                it.copy(dialog = if (result is Resource.Success) null else it.dialog)
            }
            // The refetch may close the form itself, if the member it was about is gone.
            finish(result, success)
            _uiState.update { it.copy(isDialogSubmitting = false) }
        }
    }

    /**
     * Reports the outcome and re-reads the record, returning only once that read has landed — so a
     * caller can keep its row disabled until the screen actually shows the result.
     *
     * The re-read happens whether or not the write succeeded: a failure usually means the row moved
     * on without us, and reading is what tells the screen so.
     */
    private suspend fun finish(result: Resource<Unit>, success: String, resetDraft: Boolean = false) {
        val landed = result is Resource.Success
        _effect.trySend(
            ExtracurricularManageEffect.ShowToast(
                message = if (landed) success else result.message ?: "Terjadi kesalahan",
                isError = !landed,
            )
        )
        refresh(resetDraft)
        refreshJob?.join()
    }

    private inline fun <reified T : ManageDialog> updateDialog(transform: (T) -> ManageDialog) {
        _uiState.update { state ->
            val dialog = state.dialog
            if (dialog is T) state.copy(dialog = transform(dialog)) else state
        }
    }
}

/**
 * Writes [value] at [index], or appends it when [index] is null (a new entry).
 *
 * An index that no longer exists is dropped rather than appended: the caller asked to *rewrite* a
 * row, and turning that into a new one would quietly duplicate an entry whose original had already
 * gone.
 */
private fun <T> List<T>.replacingOrAdding(index: Int?, value: T): List<T> = when {
    index == null -> this + value
    index in indices -> toMutableList().also { it[index] = value }
    else -> this
}

private fun <T> List<T>.removingAt(index: Int): List<T> =
    if (index !in indices) this else toMutableList().also { it.removeAt(index) }
