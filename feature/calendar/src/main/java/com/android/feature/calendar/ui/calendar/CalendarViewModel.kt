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
    savedStateHandle: SavedStateHandle,
    private val getMonthEntries: GetMonthEntriesUseCase,
    private val previewImpact: PreviewImpactUseCase,
    private val deleteEntry: DeleteEntryUseCase,
    private val sessionRepository: SessionRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    // The date to open on comes from a link (a holiday push names one); today otherwise.
    private val _uiState = MutableStateFlow(initialState(CalendarRoutes.parseDate(savedStateHandle[CalendarRoutes.DATE_ARG])))
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<CalendarEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        observeAbility()
        load(refresh = false)
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun previousMonth() = showMonth(_uiState.value.month.minusMonths(1))

    fun nextMonth() = showMonth(_uiState.value.month.plusMonths(1))

    /** "Hari ini": back to the current month with today selected. */
    fun goToToday() {
        val today = LocalDate.now(clock)
        showDate(today, today = today)
    }

    fun refresh() = load(refresh = true)

    /** Back from the form with a saved entry: show its first date, read fresh. */
    fun onEntrySaved(date: LocalDate) {
        showDate(date, refresh = true)
        _effect.trySend(CalendarEffect.ShowMessage(CalendarMessage.Resource(R.string.calendar_saved)))
    }

    fun openEntry(entryId: String) {
        val entry = _uiState.value.entries.firstOrNull { it.id == entryId } ?: return
        _uiState.update { it.copy(openEntry = entry) }
    }

    fun closeEntry() {
        _uiState.update { it.copy(openEntry = null) }
    }

    fun addEntry() {
        val state = _uiState.value
        if (!state.canManage) return
        _effect.trySend(CalendarEffect.OpenForm(entryId = null, date = state.selectedDate))
    }

    fun editEntry() {
        val state = _uiState.value
        val entry = state.openEntry ?: return
        if (!state.canManage) return
        _uiState.update { it.copy(openEntry = null) }
        _effect.trySend(CalendarEffect.OpenForm(entryId = entry.id, date = entry.startDate))
    }

    /**
     * The trash: a Kegiatan moves nobody, so it is asked about straight away; a Libur is previewed
     * first so the question can say who is recomputed, and so a delete the server would refuse is
     * explained instead of asked.
     */
    fun requestDelete() {
        val state = _uiState.value
        val entry = state.openEntry ?: return
        if (!state.canDelete(entry) || state.isDeleting) return
        if (entry.kind == EntryKind.EVENT) {
            _uiState.update { it.copy(deletion = PendingDeletion(entry, impact = null)) }
            return
        }
        viewModelScope.launch {
            previewImpact(ImpactAction.Delete(entry.id)).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isDeleting = true) }
                    is Resource.Success -> {
                        val impact = result.data ?: return@collect
                        _uiState.update { it.copy(isDeleting = false) }
                        if (impact.liftsStartedHoliday) {
                            showMessage(CalendarMessage.Resource(R.string.calendar_holiday_started))
                        } else {
                            _uiState.update { it.copy(deletion = PendingDeletion(entry, impact)) }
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
        _uiState.update { it.copy(deletion = null) }
    }

    /** The manager said yes, so the delete carries their confirmation. */
    fun confirmDelete() {
        val deletion = _uiState.value.deletion ?: return
        if (_uiState.value.isDeleting) return
        viewModelScope.launch {
            deleteEntry(deletion.entry.id, confirm = true).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(isDeleting = true) }
                    is Resource.Success -> when (val outcome = result.data) {
                        is WriteOutcome.NeedsConfirmation -> _uiState.update {
                            it.copy(isDeleting = false, deletion = deletion.copy(impact = outcome.impact))
                        }
                        else -> {
                            _uiState.update { it.copy(isDeleting = false, deletion = null, openEntry = null) }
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

    private fun showMonth(month: YearMonth) {
        val today = LocalDate.now(clock)
        val selected = if (YearMonth.from(today) == month) today else month.atDay(1)
        showDate(selected, today = today)
    }

    private fun showDate(date: LocalDate, today: LocalDate = LocalDate.now(clock), refresh: Boolean = false) {
        val month = YearMonth.from(date)
        val monthChanged = month != _uiState.value.month
        _uiState.update {
            it.copy(
                today = today,
                month = month,
                selectedDate = date,
                entries = if (monthChanged) emptyList() else it.entries,
                error = null,
            )
        }
        if (monthChanged || refresh) load(refresh = refresh)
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
                        it.copy(isLoading = !refresh && it.entries.isEmpty(), isRefreshing = refresh, error = null)
                    }
                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            entries = result.data.orEmpty(),
                            error = null,
                            // The sheet follows the entry it shows, so a refresh never leaves it stale.
                            openEntry = it.openEntry?.let { open -> result.data.orEmpty().firstOrNull { e -> e.id == open.id } },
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

    /** Follows the permission list, so a grant revoked on the web takes the controls with it. */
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

    /** The repository always explains a failure; the fallback only guards an empty explanation. */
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
