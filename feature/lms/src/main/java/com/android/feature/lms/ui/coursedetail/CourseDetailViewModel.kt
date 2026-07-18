package com.android.feature.lms.ui.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CourseDetailViewModel(
    private val getCourseDetailUseCase: GetCourseDetailUseCase,
    private val getCourseMaterialsUseCase: GetCourseMaterialsUseCase,
    private val getCourseAssignmentsUseCase: GetCourseAssignmentsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CourseDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<CourseDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var courseId: String = ""
    private var started = false

    fun load(courseId: String) {
        if (started) return
        started = true
        this.courseId = courseId
        loadHeader()
        // Forum is the landing tab and merges both lists, so neither can wait for its own tab tap.
        loadTab(CourseTab.MATERIALS, force = false)
        loadTab(CourseTab.ASSIGNMENTS, force = false)
    }

    fun selectTab(tab: CourseTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        // No-ops once load() has run; kept so a failed initial load can still recover on tab switch.
        when (tab) {
            CourseTab.FORUM -> {
                loadTab(CourseTab.MATERIALS, force = false)
                loadTab(CourseTab.ASSIGNMENTS, force = false)
            }

            CourseTab.MATERIALS -> loadTab(CourseTab.MATERIALS, force = false)
            CourseTab.ASSIGNMENTS -> loadTab(CourseTab.ASSIGNMENTS, force = false)
        }
    }

    fun openMaterial(materialId: String) {
        _effect.trySend(CourseDetailEffect.NavigateToMaterial(materialId))
    }

    fun openAssignment(assignmentId: String) {
        _effect.trySend(CourseDetailEffect.NavigateToAssignment(assignmentId))
    }

    fun retry() {
        if (_uiState.value.course == null) loadHeader()
        refreshLists()
    }

    /** Pull-to-refresh: reload the header and both lists from scratch. */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadHeader()
        refreshLists()
    }

    /** Both lists always refresh together — Forum reads from both, so refreshing one would skew it. */
    private fun refreshLists() {
        loadTab(CourseTab.MATERIALS, force = true)
        loadTab(CourseTab.ASSIGNMENTS, force = true)
    }

    fun back() {
        _effect.trySend(CourseDetailEffect.NavigateBack)
    }

    private fun loadHeader() {
        viewModelScope.launch {
            getCourseDetailUseCase(courseId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingHeader = it.course == null) }
                    is Resource.Success -> _uiState.update { it.copy(isLoadingHeader = false, course = resource.data) }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingHeader = false) }
                    else -> Unit
                }
            }
        }
    }

    private fun loadTab(tab: CourseTab, force: Boolean) {
        when (tab) {
            // Forum owns no list of its own — it renders whatever the other two have fetched.
            CourseTab.FORUM -> Unit

            CourseTab.MATERIALS -> {
                if (_uiState.value.materials.loaded && !force) return
                viewModelScope.launch {
                    getCourseMaterialsUseCase(courseId).collect { resource ->
                        _uiState.update { state ->
                            state.copy(
                                isRefreshing = state.isRefreshing && resource is Resource.Loading,
                                materials = when (resource) {
                                    is Resource.Loading -> state.materials.copy(isLoading = true, error = null)
                                    is Resource.Success -> TabData(items = resource.data.orEmpty(), loaded = true)
                                    is Resource.Error -> state.materials.copy(isLoading = false, error = resource.message, loaded = true)
                                    else -> state.materials
                                }
                            )
                        }
                    }
                }
            }

            CourseTab.ASSIGNMENTS -> {
                if (_uiState.value.assignments.loaded && !force) return
                viewModelScope.launch {
                    getCourseAssignmentsUseCase(courseId).collect { resource ->
                        _uiState.update { state ->
                            state.copy(
                                isRefreshing = state.isRefreshing && resource is Resource.Loading,
                                assignments = when (resource) {
                                    is Resource.Loading -> state.assignments.copy(isLoading = true, error = null)
                                    is Resource.Success -> TabData(items = resource.data.orEmpty(), loaded = true)
                                    is Resource.Error -> state.assignments.copy(isLoading = false, error = resource.message, loaded = true)
                                    else -> state.assignments
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
