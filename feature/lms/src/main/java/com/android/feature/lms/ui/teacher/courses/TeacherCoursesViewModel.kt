package com.android.feature.lms.ui.teacher.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetTeacherCoursesUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TeacherCoursesViewModel(
    private val getTeacherCoursesUseCase: GetTeacherCoursesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeacherCoursesUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<TeacherCoursesEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun refresh() = load(refresh = true)

    fun openCourse(courseId: String) {
        _effect.trySend(TeacherCoursesEffect.NavigateToCourse(courseId))
    }

    fun openDashboard() {
        _effect.trySend(TeacherCoursesEffect.NavigateToDashboard)
    }

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getTeacherCoursesUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = !refresh && it.courses.isEmpty(), isRefreshing = refresh, error = null)
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, courses = resource.data.orEmpty(), error = null)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }
                        _effect.trySend(TeacherCoursesEffect.ShowToast(resource.message ?: "Gagal memuat kelas"))
                    }

                    else -> Unit
                }
            }
        }
    }
}
