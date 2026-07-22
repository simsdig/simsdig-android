package com.android.feature.lms.ui.teacher.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetTeacherDashboardUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TeacherDashboardViewModel(
    private val getTeacherDashboardUseCase: GetTeacherDashboardUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeacherDashboardUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<TeacherDashboardEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun refresh() = load(refresh = true)

    fun openCourse(courseId: String) {
        _effect.trySend(TeacherDashboardEffect.NavigateToCourse(courseId))
    }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getTeacherDashboardUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(isLoading = !refresh && it.dashboard == null, isRefreshing = refresh, error = null)
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, dashboard = resource.data, error = null)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }
                        _effect.trySend(TeacherDashboardEffect.ShowToast(resource.message ?: "Gagal memuat ringkasan"))
                    }

                    else -> Unit
                }
            }
        }
    }
}
