package com.android.feature.lms.ui.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseDetailUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCourseQuizzesUseCase
import com.android.feature.lms.domain.usecase.GetCourseTopicsUseCase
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
    private val getCourseTopicsUseCase: GetCourseTopicsUseCase,
    private val getCourseQuizzesUseCase: GetCourseQuizzesUseCase,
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
        // Both tabs read the same merged classwork (topics + materials + assignments + quizzes), so
        // all four load up front rather than per-tab.
        loadTopics(force = false)
        loadMaterials(force = false)
        loadAssignments(force = false)
        loadQuizzes(force = false)
    }

    fun selectTab(tab: CourseTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun openMaterial(materialId: String) {
        _effect.trySend(CourseDetailEffect.NavigateToMaterial(materialId))
    }

    fun openAssignment(assignmentId: String) {
        _effect.trySend(CourseDetailEffect.NavigateToAssignment(assignmentId))
    }

    fun openQuiz(quizId: String) {
        _effect.trySend(CourseDetailEffect.NavigateToQuiz(quizId))
    }

    fun retry() {
        if (_uiState.value.course == null) loadHeader()
        refreshLists()
    }

    /** Pull-to-refresh: reload the header and all three lists from scratch. */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadHeader()
        refreshLists()
    }

    private fun refreshLists() {
        loadTopics(force = true)
        loadMaterials(force = true)
        loadAssignments(force = true)
        loadQuizzes(force = true)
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

    private fun loadTopics(force: Boolean) {
        if (_uiState.value.topics.loaded && !force) return
        viewModelScope.launch {
            getCourseTopicsUseCase(courseId).collect { resource ->
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = state.isRefreshing && resource is Resource.Loading,
                        topics = when (resource) {
                            is Resource.Loading -> state.topics.copy(isLoading = true, error = null)
                            is Resource.Success -> TabData(items = resource.data.orEmpty(), loaded = true)
                            is Resource.Error -> state.topics.copy(isLoading = false, error = resource.message, loaded = true)
                            else -> state.topics
                        }
                    )
                }
            }
        }
    }

    private fun loadMaterials(force: Boolean) {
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

    private fun loadAssignments(force: Boolean) {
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

    /** Also refreshed on the way back from a quiz, so a just-finished attempt flips the row's dot. */
    private fun loadQuizzes(force: Boolean) {
        if (_uiState.value.quizzes.loaded && !force) return
        viewModelScope.launch {
            getCourseQuizzesUseCase(courseId).collect { resource ->
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = state.isRefreshing && resource is Resource.Loading,
                        quizzes = when (resource) {
                            is Resource.Loading -> state.quizzes.copy(isLoading = true, error = null)
                            is Resource.Success -> TabData(items = resource.data.orEmpty(), loaded = true)
                            is Resource.Error -> state.quizzes.copy(isLoading = false, error = resource.message, loaded = true)
                            else -> state.quizzes
                        }
                    )
                }
            }
        }
    }
}
