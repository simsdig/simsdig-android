package com.android.feature.classroster.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.usecase.GetClassAcademicYearsUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ClassRosterListViewModel(
    private val getClasses: GetClassesUseCase,
    private val getAcademicYears: GetClassAcademicYearsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClassRosterListUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so trySend never silently drops an effect while no collector is suspended yet.
    private val _effect = Channel<ClassRosterListEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    // Single cancellable job for every class-list load, so a fast typist's earlier in-flight
    // request never lands after (and clobbers) a newer one.
    private var loadJob: Job? = null

    init {
        loadAcademicYears()
        loadClasses(refresh = false)
    }

    /**
     * 1-2 characters are too broad to be worth a server round trip (and the backend rejects a
     * too-short search), so we hold off until there's a real query — same threshold the sheets
     * use — and only then debounce so a fast typist costs one request per pause, not per key.
     */
    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        val trimmed = query.trim()
        loadJob?.cancel()
        if (trimmed.isNotEmpty() && trimmed.length < MIN_SEARCH_LENGTH) return
        loadJob = viewModelScope.launch {
            if (trimmed.isNotEmpty()) delay(SEARCH_DEBOUNCE_MILLIS)
            loadClassesNow(refresh = false)
        }
    }

    fun onAcademicYearChange(year: String?) {
        _uiState.update { it.copy(selectedAcademicYear = year) }
        loadClasses(refresh = false)
    }

    fun openClass(schoolClass: SchoolClass) {
        _effect.trySend(ClassRosterListEffect.NavigateToDetail(schoolClass.id))
    }

    fun refresh() = loadClasses(refresh = true)

    fun retry() = loadClasses(refresh = false)

    private fun loadAcademicYears() {
        viewModelScope.launch {
            getAcademicYears().collect { result ->
                if (result is Resource.Success) {
                    _uiState.update { it.copy(academicYears = result.data.orEmpty()) }
                }
            }
        }
    }

    private fun loadClasses(refresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { loadClassesNow(refresh) }
    }

    private suspend fun loadClassesNow(refresh: Boolean) {
        val state = _uiState.value
        val search = state.query.trim().takeIf { it.length >= MIN_SEARCH_LENGTH }
        getClasses(search = search, academicYear = state.selectedAcademicYear).collect { result ->
            when (result) {
                is Resource.Loading -> _uiState.update {
                    it.copy(loading = !refresh && it.classes.isEmpty(), refreshing = refresh, error = null)
                }

                is Resource.Success -> _uiState.update {
                    it.copy(loading = false, refreshing = false, classes = result.data.orEmpty(), error = null)
                }

                is Resource.Error -> {
                    _uiState.update { it.copy(loading = false, refreshing = false, error = result.message) }
                    _effect.trySend(ClassRosterListEffect.ShowToast(result.message ?: "Gagal memuat kelas"))
                }

                else -> Unit
            }
        }
    }

    private companion object {
        const val MIN_SEARCH_LENGTH = 3
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
