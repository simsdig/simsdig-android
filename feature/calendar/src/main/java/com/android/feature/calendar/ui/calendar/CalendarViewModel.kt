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

    // The date to open on comes from a link (a holiday push will name one); today otherwise.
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

    /** A tap on a date selects it, and opens its modal when it has entries. */
    fun selectDate(date: LocalDate) {
        _uiState.update { state ->
            state.copy(selectedDate = date, dialogDate = date.takeIf { entriesOn(state.entries, date).isNotEmpty() })
        }
    }

    /** Closing the modal drops a delete preview still out, so it can never ask about a closed modal. */
    fun closeDialog() {
        previewJob?.cancel()
        _uiState.update { it.copy(dialogDate = null, isDeleting = false) }
    }

    fun previousMonth() = showMonth(_uiState.value.month.minusMonths(1))

    fun nextMonth() = showMonth(_uiState.value.month.plusMonths(1))

    /** "Hari ini": back to the current month with today selected. */
    fun goToToday() {
        val today = LocalDate.now(clock)
        show(YearMonth.from(today), selectedDate = today, today = today)
    }

    fun refresh() = load(refresh = true)

    /**
     * The FAB opens the form on a date on the grid: the selection when it is in the shown month,
     * else today when the shown month is today's, else the month's 1st.
     */
    fun addEntry() {
        val state = _uiState.value
        if (!state.canManage) return
        val today = LocalDate.now(clock)
        val date = state.selectionOnGrid
            ?: today.takeIf { YearMonth.from(it) == state.month }
            ?: state.month.atDay(1)
        _effect.trySend(CalendarEffect.OpenForm(entryId = null, date = date))
    }

    /** The pencil on an entry in the modal. */
    fun editEntry(entryId: String) {
        val state = _uiState.value
        val entry = state.dialogEntries.firstOrNull { it.id == entryId } ?: return
        if (!state.canChange(entry)) return
        _uiState.update { it.copy(dialogDate = null) }
        _effect.trySend(CalendarEffect.OpenForm(entryId = entry.id, date = entry.startDate))
    }

    /**
     * The trash on an entry in the modal. A Kegiatan moves nobody, so it is asked about straight
     * away; a Libur is previewed first so the question can say who is recomputed, and so a delete
     * the server would refuse is explained instead of asked.
     */
    fun requestDelete(entryId: String) {
        val state = _uiState.value
        val entry = state.dialogEntries.firstOrNull { it.id == entryId } ?: return
        if (!state.canChange(entry) || state.isDeleting) return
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
                            // The modal was closed while the preview was out: ask nothing.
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

    /** "Batal" in the delete question; ignored once the delete is out, which cannot be called back. */
    fun cancelDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(deletion = null) }
    }

    /**
     * "Hapus". It carries the manager's confirmation only when the question showed an impact that
     * needed it; otherwise the server keeps its own last check, and a change in attendance since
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
                            // Gone on the server: drop it here at once, so the modal it returns to
                            // no longer lists it, then read the month again.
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

    /**
     * The form leaves the saved entry's first and last dates on this screen's back stack entry,
     * whose handle is this ViewModel's: bring the first date's month forward, read it fresh, and
     * say it was saved. The selection stays when it is one of the entry's dates, and moves to the
     * first date otherwise.
     */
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

    /** Previous and next month leave the selection where it is: a date in the new month is picked only by a tap. */
    private fun showMonth(month: YearMonth) = show(month, selectedDate = _uiState.value.selectedDate)

    /**
     * Shows [month] with [selectedDate] selected, which need not be in it. Reads the month when it
     * changes, when asked to, or when the last read failed, so a month that never loaded is never
     * left looking empty.
     */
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
                    // With nothing on screen the area under the month spins; over shown entries it
                    // is the pull-to-refresh indicator, and only when the reader pulled.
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
                            // The modal follows its date: emptied by a delete, it closes.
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
