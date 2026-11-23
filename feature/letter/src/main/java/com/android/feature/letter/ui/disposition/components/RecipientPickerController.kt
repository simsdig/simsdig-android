package com.android.feature.letter.ui.disposition.components

import com.android.core.common.Resource
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Person
import com.android.feature.letter.domain.model.disposition.PositionOption
import com.android.feature.letter.domain.usecase.disposition.GetRecipientOptionsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PEOPLE_SEARCH_MIN_CHARS = 3

/** A chosen recipient plus the text the form shows for it. */
data class SelectedRecipient(val recipient: DispositionRecipient, val label: String)

data class RecipientPickerState(
    val visible: Boolean = false,
    val query: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val allPositions: List<PositionOption> = emptyList(),
    val people: List<Person> = emptyList(),
) {
    val searchesPeople: Boolean get() = query.trim().length >= PEOPLE_SEARCH_MIN_CHARS

    /** Positions are offered whole; the search box only narrows them by name or holder. */
    val positions: List<PositionOption>
        get() {
            val needle = query.trim()
            if (needle.isEmpty()) return allPositions
            return allPositions.filter {
                it.name.contains(needle, ignoreCase = true) ||
                    it.holder?.name?.contains(needle, ignoreCase = true) == true
            }
        }
}

/**
 * Search state shared by the recipient picker and the assignee picker. It lives in the owning
 * ViewModel so the sheet survives rotation and the logic stays JVM-testable.
 */
class RecipientPickerController(
    private val scope: CoroutineScope,
    private val getRecipientOptions: GetRecipientOptionsUseCase,
    // Positions are for recipients only; assignees are always people.
    private val withPositions: Boolean = true,
    // A disposition cannot go back to its current holder, neither by name nor by position.
    private val excludedPersonId: () -> String? = { null },
) {

    private val _state = MutableStateFlow(RecipientPickerState())
    val state: StateFlow<RecipientPickerState> = _state.asStateFlow()

    private var job: Job? = null

    fun open() {
        _state.update { it.copy(visible = true, query = "", people = emptyList(), error = null) }
        if (withPositions && _state.value.allPositions.isEmpty()) loadPositions()
    }

    fun dismiss() {
        job?.cancel()
        _state.update { it.copy(visible = false, isLoading = false) }
    }

    fun retry() {
        if (_state.value.searchesPeople) searchPeople(_state.value.query.trim()) else loadPositions()
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, error = null) }
        val trimmed = query.trim()
        if (trimmed.length < PEOPLE_SEARCH_MIN_CHARS) {
            job?.cancel()
            _state.update { it.copy(people = emptyList(), isLoading = false) }
        } else {
            searchPeople(trimmed)
        }
    }

    private fun loadPositions() {
        job?.cancel()
        job = scope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = getRecipientOptions(null)) {
                is Resource.Success -> {
                    val excluded = excludedPersonId()
                    val positions = result.data?.positions.orEmpty().filter { excluded == null || it.holder?.id != excluded }
                    _state.update { it.copy(isLoading = false, allPositions = positions) }
                }
                else -> _state.update { it.copy(isLoading = false, error = result.message ?: "Gagal memuat daftar penerima") }
            }
        }
    }

    private fun searchPeople(search: String) {
        job?.cancel()
        job = scope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = getRecipientOptions(search)) {
                is Resource.Success -> {
                    val excluded = excludedPersonId()
                    val people = result.data?.people.orEmpty().filter { it.id != excluded }
                    _state.update { it.copy(isLoading = false, people = people) }
                }
                else -> _state.update { it.copy(isLoading = false, error = result.message ?: "Gagal mencari orang") }
            }
        }
    }
}
