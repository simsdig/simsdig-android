package com.android.feature.lms.ui.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetCoursesUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CoursesViewModel(
    private val getCoursesUseCase: GetCoursesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<CoursesEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun refresh() = load(refresh = true)

    fun openCourse(courseId: String) {
        _effect.trySend(CoursesEffect.NavigateToCourse(courseId))
    }

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    fun onSubjectFilter(subject: String?) = _uiState.update { it.copy(subjectFilter = subject) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getCoursesUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = !refresh && it.courses.isEmpty(), isRefreshing = refresh, error = null)
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            courses = resource.data.orEmpty(),
                            error = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }
                        _effect.trySend(CoursesEffect.ShowToast(resource.message ?: "Gagal memuat kelas"))
                    }

                    else -> Unit
                }
            }
        }
    }
}
