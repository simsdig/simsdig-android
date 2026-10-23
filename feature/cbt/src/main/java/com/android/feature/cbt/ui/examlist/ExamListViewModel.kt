package com.android.feature.cbt.ui.examlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import com.android.feature.cbt.navigation.CbtRoutes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExamListViewModel(
    private val getMyExams: GetMyExamsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<ExamListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        load(refresh = false)
    }

    fun onResume() = load(refresh = false)

    fun refresh() = load(refresh = true)

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    fun clearSearch() = _uiState.update { it.copy(query = "") }

    fun onExamClick(exam: Exam) {
        _effect.trySend(
            ExamListEffect.NavigateToRoute(
                CbtRoutes.examDetail(exam.id, exam.displayStatus, exam.attempt?.status, exam.attempt?.id)
            )
        )
    }

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            getMyExams(forceRefresh = refresh).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(
                            isLoading = !refresh && it.exams.isEmpty(),
                            isRefreshing = refresh,
                            error = null,
                        )
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            exams = result.data.orEmpty(),
                            error = null,
                        )
                    }

                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoading = false, isRefreshing = false, error = result.message)
                        }
                        _effect.trySend(
                            ExamListEffect.ShowToast(result.message ?: "Gagal memuat daftar ujian")
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}
