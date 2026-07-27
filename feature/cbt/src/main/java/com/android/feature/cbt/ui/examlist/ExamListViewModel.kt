package com.android.feature.cbt.ui.examlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.cbt.domain.model.Exam
import com.android.feature.cbt.domain.model.ExamAttemptStatus
import com.android.feature.cbt.domain.model.ExamDisplayStatus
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

    fun refresh() = load(refresh = true)

    /**
     * Routes to the Start Exam Attempt flow (not started yet, or resuming an in-progress attempt),
     * or straight to the result screen once the attempt has been submitted/graded/locked.
     * Exams the student can't act on yet (scheduled, or finished without ever starting) just toast.
     */
    fun onExamClick(exam: Exam) {
        val attempt = exam.attempt
        val route = when {
            attempt == null && exam.displayStatus == ExamDisplayStatus.ONGOING -> CbtRoutes.examStart(exam.id)
            attempt?.status == ExamAttemptStatus.IN_PROGRESS -> CbtRoutes.examStart(exam.id)
            attempt?.status == ExamAttemptStatus.SUBMITTED ||
                attempt?.status == ExamAttemptStatus.GRADED ||
                attempt?.status == ExamAttemptStatus.LOCKED -> CbtRoutes.examResult(exam.id)
            else -> null
        }

        if (route != null) {
            _effect.trySend(ExamListEffect.NavigateToRoute(route))
        } else {
            val message = when (exam.displayStatus) {
                ExamDisplayStatus.SCHEDULED -> "Ujian ini belum bisa dikerjakan sebelum jadwalnya dimulai"
                ExamDisplayStatus.FINISHED -> "Waktu pengerjaan ujian ini sudah berakhir"
                else -> "Ujian ini belum bisa dibuka"
            }
            _effect.trySend(ExamListEffect.ShowToast(message))
        }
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
