package com.android.feature.calendar.ui.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.usecase.GetEntryUseCase
import com.android.feature.calendar.domain.usecase.GetTargetGroupsUseCase
import com.android.feature.calendar.domain.usecase.PreviewImpactUseCase
import com.android.feature.calendar.domain.usecase.SaveEntryUseCase
import com.android.feature.calendar.navigation.CalendarRoutes
import com.android.feature.calendar.ui.calendar.CalendarMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

class EntryFormViewModel(
    savedStateHandle: SavedStateHandle,
    private val getEntry: GetEntryUseCase,
    private val getTargetGroups: GetTargetGroupsUseCase,
    private val previewImpact: PreviewImpactUseCase,
    private val saveEntry: SaveEntryUseCase,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        EntryFormUiState(
            entryId = savedStateHandle.get<String?>(CalendarRoutes.ENTRY_ID_ARG)?.takeIf { it.isNotBlank() },
            startDate = CalendarRoutes.parseDate(savedStateHandle[CalendarRoutes.DATE_ARG]) ?: LocalDate.now(clock),
        ),
    )
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<EntryFormEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    init {
        loadEntry()
        loadGroups()
    }

    fun setKind(kind: EntryKind) = editDetails { it.copy(kind = kind, showTargetError = false) }

    fun setTitle(title: String) = edit { it.copy(title = title.take(TITLE_MAX_LENGTH), showTitleError = false) }

    /** A start after the end pulls the end along, so the range is never backwards. */
    fun setStartDate(date: LocalDate) = editDetails { it.copy(startDate = date, endDate = maxOf(date, it.endDate)) }

    fun setEndDate(date: LocalDate) = editDetails { it.copy(endDate = maxOf(date, it.startDate)) }

    /** Semua and the groups exclude each other: ticking Semua clears the groups. */
    fun setAllGroups(checked: Boolean) = editDetails {
        it.copy(allGroups = checked, groupIds = if (checked) emptySet() else it.groupIds, showTargetError = false)
    }

    /** Ticking a group leaves Semua. */
    fun setGroup(groupId: String, checked: Boolean) = editDetails {
        it.copy(
            allGroups = false,
            groupIds = if (checked) it.groupIds + groupId else it.groupIds - groupId,
            showTargetError = false,
        )
    }

    fun retryLoad() {
        loadEntry()
        if (_uiState.value.groupsError != null) loadGroups()
    }

    fun retryGroups() = loadGroups()

    /**
     * "Simpan". A change that can move somebody's holiday is previewed first: the confirmation is
     * shown only when the preview asks for it, and a save the server would refuse is explained
     * instead of sent. Anything else is saved straight away, as is the title of a started Libur,
     * the only thing it can change. The draft is taken once, here, and is what gets previewed,
     * confirmed and written.
     */
    fun save() {
        val state = _uiState.value
        if (!state.isEditable) return
        val titleMissing = state.title.isBlank()
        // A started Libur keeps the target it has: nothing about it can be asked of the manager.
        val targetMissing = state.kind == EntryKind.HOLIDAY && !state.isLockedToTitle && !state.draft.hasTarget
        if (titleMissing || targetMissing) {
            _uiState.update { it.copy(showTitleError = titleMissing, showTargetError = targetMissing) }
            return
        }
        val draft = state.draft
        val original = state.original
        val changes = original?.let { draft.changesFrom(it) }
        if (changes != null && changes.isEmpty) {
            _effect.trySend(EntryFormEffect.Close)
            return
        }
        val action = when {
            original == null -> ImpactAction.Create(draft).takeIf { draft.kind == EntryKind.HOLIDAY }
            changes != null && changes.movesDates && (draft.kind == EntryKind.HOLIDAY || original.kind == EntryKind.HOLIDAY) ->
                ImpactAction.Update(original.id, changes)
            else -> null
        }
        _uiState.update { it.copy(isSaving = true) }
        if (action == null) write(draft, confirm = false) else preview(action, draft)
    }

    /** "Simpan" in the confirmation: the manager accepted the impact of the draft they were shown. */
    fun confirmSave() {
        val state = _uiState.value
        val pending = state.confirmation ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(confirmation = null, isSaving = true) }
        write(pending.draft, confirm = true)
    }

    /** "Batal" in the confirmation: back to the form, everything as it was filled. */
    fun cancelConfirmation() {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(confirmation = null) }
    }

    private fun preview(action: ImpactAction, draft: EntryDraft) {
        viewModelScope.launch {
            previewImpact(action).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val impact = result.data ?: return@collect
                        when {
                            impact.liftsStartedHoliday -> {
                                _uiState.update { it.copy(isSaving = false) }
                                showMessage(CalendarMessage.Resource(R.string.calendar_holiday_started))
                            }
                            impact.requiresConfirmation -> _uiState.update {
                                it.copy(isSaving = false, confirmation = PendingSave(impact, draft))
                            }
                            else -> write(draft, confirm = false)
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSaving = false) }
                        showError(result.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun write(draft: EntryDraft, confirm: Boolean) {
        val original = _uiState.value.original
        viewModelScope.launch {
            saveEntry(original, draft, confirm).collect { result ->
                when (result) {
                    is Resource.Success -> when (val outcome = result.data) {
                        // Attendance moved between the preview and the save: ask again, with the
                        // numbers the server just measured, about the same draft.
                        is WriteOutcome.NeedsConfirmation -> _uiState.update {
                            it.copy(isSaving = false, confirmation = PendingSave(outcome.impact, draft))
                        }
                        // isSaving stays up: the form is closing, and must not take another tap.
                        is WriteOutcome.Done -> _effect.trySend(
                            outcome.entry?.let { EntryFormEffect.Saved(it.startDate, it.endDate) }
                                ?: EntryFormEffect.Saved(draft.startDate, draft.endDate),
                        )
                        null -> _uiState.update { it.copy(isSaving = false) }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSaving = false) }
                        showError(result.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun edit(transform: (EntryFormUiState) -> EntryFormUiState) {
        if (!_uiState.value.isEditable) return
        _uiState.update(transform)
    }

    /** A change to the kind, the dates or the groups, which a started Libur no longer takes. */
    private fun editDetails(transform: (EntryFormUiState) -> EntryFormUiState) {
        if (!_uiState.value.isDetailEditable) return
        _uiState.update(transform)
    }

    private fun loadEntry() {
        val entryId = _uiState.value.entryId ?: return
        viewModelScope.launch {
            getEntry(entryId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingEntry = true, loadError = null) }
                    is Resource.Success -> result.data?.let { entry -> _uiState.update { it.filledFrom(entry) } }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingEntry = false, loadError = result.message.orEmpty()) }
                    else -> Unit
                }
            }
        }
    }

    private fun loadGroups() {
        viewModelScope.launch {
            getTargetGroups().collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingGroups = true, groupsError = null) }
                    is Resource.Success -> _uiState.update {
                        it.copy(isLoadingGroups = false, groups = withOriginalGroups(result.data.orEmpty(), it.original))
                    }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingGroups = false, groupsError = result.message.orEmpty()) }
                    else -> Unit
                }
            }
        }
    }

    private fun EntryFormUiState.filledFrom(entry: CalendarEntry): EntryFormUiState {
        val target = entry.target
        return copy(
            original = entry,
            isLoadingEntry = false,
            loadError = null,
            kind = entry.kind,
            title = entry.title,
            startDate = entry.startDate,
            endDate = entry.endDate,
            // A Kegiatan has no target; should it become a Libur, it starts from Semua as a new one does.
            allGroups = target?.allGroups ?: true,
            groupIds = target?.groups?.map { it.id }?.toSet().orEmpty(),
            groups = withOriginalGroups(groups, entry),
        )
    }

    /**
     * A group the entry targets stays allowed after it stops following the school calendar, but it
     * no longer comes back from target-groups. It is kept in the list so it can still be unticked.
     */
    private fun withOriginalGroups(groups: List<TargetGroup>, original: CalendarEntry?) =
        groups + original?.target?.groups.orEmpty().filter { kept -> groups.none { it.id == kept.id } }

    private fun showMessage(message: CalendarMessage) {
        _effect.trySend(EntryFormEffect.ShowMessage(message))
    }

    private fun showError(text: String?) {
        showMessage(
            text?.takeIf { it.isNotBlank() }?.let { CalendarMessage.Text(it) }
                ?: CalendarMessage.Resource(R.string.calendar_form_load_failed),
        )
    }

    private companion object {
        /** Core's `calendarTitle` limit; typing past it is stopped here. */
        const val TITLE_MAX_LENGTH = 255
    }
}
