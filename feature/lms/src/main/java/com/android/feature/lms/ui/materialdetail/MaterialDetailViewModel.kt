package com.android.feature.lms.ui.materialdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetMaterialDetailUseCase
import com.android.feature.lms.domain.usecase.MarkMaterialCompleteUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MaterialDetailViewModel(
    private val getMaterialDetailUseCase: GetMaterialDetailUseCase,
    private val markMaterialCompleteUseCase: MarkMaterialCompleteUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MaterialDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<MaterialDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var courseId: String = ""
    private var materialId: String = ""
    private var started = false

    fun load(courseId: String, materialId: String) {
        if (started) return
        started = true
        this.courseId = courseId
        this.materialId = materialId
        fetch()
    }

    fun retry() = fetch()

    /** Pull-to-refresh: re-fetch this material. */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        fetch()
    }

    fun back() {
        _effect.trySend(MaterialDetailEffect.NavigateBack)
    }

    private fun fetch() {
        viewModelScope.launch {
            getMaterialDetailUseCase(courseId, materialId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoading = it.material == null, error = null) }
                    is Resource.Success -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, material = resource.data, error = null) }
                    is Resource.Error -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = resource.message) }
                    else -> Unit
                }
            }
        }
    }

    fun markComplete() {
        if (_uiState.value.material?.isCompleted == true) return
        viewModelScope.launch {
            markMaterialCompleteUseCase(materialId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isMarkingComplete = true) }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(isMarkingComplete = false, material = it.material?.copy(isCompleted = true))
                        }
                        _effect.trySend(MaterialDetailEffect.Celebrate)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isMarkingComplete = false) }
                        _effect.trySend(MaterialDetailEffect.ShowToast(resource.message ?: "Gagal menandai selesai"))
                    }

                    else -> Unit
                }
            }
        }
    }
}
