package com.android.feature.calendar.ui.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.model.entriesOn
import com.android.feature.calendar.domain.usecase.DeleteEntryUseCase
import com.android.feature.calendar.domain.usecase.GetMonthEntriesUseCase
import com.android.feature.calendar.domain.usecase.PreviewImpactUseCase
import com.android.feature.calendar.navigation.CalendarRoutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

class CalendarViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val getMonthEntries: GetMonthEntriesUseCase,
    private val previewImpact: PreviewImpactUseCase,
    private val deleteEntry: DeleteEntryUseCase,
    private val sessionRepository: SessionRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState(CalendarRoutes.parseDate(savedStateHandle[CalendarRoutes.DATE_ARG])))
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<CalendarEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null
    private var previewJob: Job? = null

    init {
        observeAbility()
        observeSavedEntries()
        load(refresh = false)
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { state ->
            state.copy(selectedDate = date, dialogDate = date.takeIf { entriesOn(state.entries, date).isNotEmpty() })
        }
    }

    /** Closing the modal drops a delete preview still out. */
    fun closeDialog() {
        previewJob?.cancel()
        _uiState.update { it.copy(dialogDate = null, isDeleting = false) }
    }

    fun previousMonth() = showMonth(_uiState.value.month.minusMonths(1))

    fun nextMonth() = showMonth(_uiState.value.month.plusMonths(1))

    fun goToToday() {
        val today = LocalDate.now(clock)
        show(YearMonth.from(today), selectedDate = today, today = today)
    }

    fun refresh() = load(refresh = true)

    fun addEntry() {
        val state = _uiState.value
        if (!state.canManage) return
        val today = LocalDate.now(clock)
        val date = state.selectionOnGrid
            ?: today.takeIf { YearMonth.from(it) == state.month }
            ?: state.month.atDay(1)
        _effect.trySend(CalendarEffect.OpenForm(entryId = null, date = date))
    }

    fun editEntry(entryId: String) {
        val state = _uiState.value
        val entry = state.dialogEntries.firstOrNull { it.id == entryId } ?: return
        if (!state.canEdit(entry)) return
        _uiState.update { it.copy(dialogDate = null) }
        _effect.trySend(CalendarEffect.OpenForm(entryId = entry.id, date = entry.startDate))
    }

    fun requestDelete(entryId: String) {
        val state = _uiState.value
        val entry = state.dialogEntries.firstOrNull { it.id == entryId } ?: return
        if (!state.canDelete(entry) || state.isDeleting) return
        if (entry.kind == EntryKind.EVENT) {
            _uiState.update { it.copy(deletion = PendingDeletion(entry, impact = null)) }
            return
        }
        _uiState.update { it.copy(isDeleting = true) }
        previewJob = viewModelScope.launch {
            previewImpact(ImpactAction.Delete(entry.id)).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val impact = result.data ?: return@collect
                        _uiState.update { it.copy(isDeleting = false) }
                        when {
                            _uiState.value.dialogDate == null -> Unit
                            impact.liftsStartedHoliday -> showMessage(CalendarMessage.Resource(R.string.calendar_holiday_started))
                            else -> _uiState.update { it.copy(deletion = PendingDeletion(entry, impact)) }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isDeleting = false) }
                        showError(result.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    fun cancelDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(deletion = null) }
    }

    /**
     * The confirmation is sent only when the question showed an impact that needed it; a change since
     * the preview comes back as a new question.
     */
    fun confirmDelete() {
        val deletion = _uiState.value.deletion ?: return
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            deleteEntry(deletion.entry.id, confirm = deletion.impact?.requiresConfirmation == true).collect { result ->
                when (result) {
                    is Resource.Success -> when (val outcome = result.data) {
                        is WriteOutcome.NeedsConfirmation -> _uiState.update {
                            it.copy(isDeleting = false, deletion = deletion.copy(impact = outcome.impact))
                        }
                        else -> {
                            _uiState.update { state ->
                                val entries = state.entries.filterNot { it.id == deletion.entry.id }
                                state.copy(
                                    isDeleting = false,
                                    deletion = null,
                                    entries = entries,
                                    dialogDate = state.dialogDate?.takeIf { entriesOn(entries, it).isNotEmpty() },
                                )
                            }
                            showMessage(CalendarMessage.Resource(R.string.calendar_deleted))
                            load(refresh = true)
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isDeleting = false, deletion = null) }
                        showError(result.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun observeSavedEntries() {
        viewModelScope.launch {
            savedStateHandle.getStateFlow<String?>(CalendarRoutes.SAVED_DATE_KEY, null).collect { raw ->
                val start = CalendarRoutes.parseDate(raw) ?: return@collect
                val end = CalendarRoutes.parseDate(savedStateHandle[CalendarRoutes.SAVED_END_DATE_KEY])
                    ?.takeIf { !it.isBefore(start) } ?: start
                savedStateHandle[CalendarRoutes.SAVED_DATE_KEY] = null
                savedStateHandle[CalendarRoutes.SAVED_END_DATE_KEY] = null
                val selected = _uiState.value.selectedDate
                val keep = !selected.isBefore(start) && !selected.isAfter(end)
                show(YearMonth.from(start), selectedDate = if (keep) selected else start, refresh = true)
                showMessage(CalendarMessage.Resource(R.string.calendar_saved))
            }
        }
    }

    private fun showMonth(month: YearMonth) = show(month, selectedDate = _uiState.value.selectedDate)

    private fun show(
        month: YearMonth,
        selectedDate: LocalDate,
        today: LocalDate = LocalDate.now(clock),
        refresh: Boolean = false,
    ) {
        val state = _uiState.value
        val monthChanged = month != state.month
        val reload = monthChanged || refresh || state.error != null
        _uiState.update {
            it.copy(
                today = today,
                month = month,
                selectedDate = selectedDate,
                dialogDate = null,
                entries = if (monthChanged) emptyList() else it.entries,
            )
        }
        if (reload) load(refresh = refresh)
    }

    private fun load(refresh: Boolean) {
        val month = _uiState.value.month
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getMonthEntries(month, forceRefresh = refresh).collect { result ->
                // A month left mid-flight answers for nothing on screen.
                if (_uiState.value.month != month) return@collect
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = it.entries.isEmpty(), isRefreshing = refresh && it.entries.isNotEmpty(), error = null)
                    }
                    is Resource.Success -> _uiState.update {
                        val entries = result.data.orEmpty()
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            entries = entries,
                            error = null,
                            dialogDate = it.dialogDate?.takeIf { date -> entriesOn(entries, date).isNotEmpty() },
                        )
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = result.message) }
                        if (_uiState.value.entries.isNotEmpty()) showError(result.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun observeAbility() {
        viewModelScope.launch {
            sessionRepository.getAbilityFlow().collect { ability ->
                _uiState.update { it.copy(canManage = ability.can(AccessCatalog.manageSchoolCalendar)) }
            }
        }
    }

    private fun showMessage(message: CalendarMessage) {
        _effect.trySend(CalendarEffect.ShowMessage(message))
    }

    private fun showError(text: String?) {
        showMessage(
            text?.takeIf { it.isNotBlank() }?.let { CalendarMessage.Text(it) }
                ?: CalendarMessage.Resource(R.string.calendar_load_failed),
        )
    }

    private fun initialState(initialDate: LocalDate?): CalendarUiState {
        val today = LocalDate.now(clock)
        val date = initialDate ?: today
        return CalendarUiState(today = today, month = YearMonth.from(date), selectedDate = date)
    }
}
