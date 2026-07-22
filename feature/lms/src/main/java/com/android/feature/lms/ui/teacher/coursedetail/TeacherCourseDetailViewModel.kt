package com.android.feature.lms.ui.teacher.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.lms.domain.model.ClassworkKind
import com.android.feature.lms.domain.model.ReorderClassworkEntry
import com.android.feature.lms.domain.model.ReportKind
import com.android.feature.lms.domain.usecase.ExportCourseReportUseCase
import com.android.feature.lms.domain.usecase.GetCourseAssignmentsUseCase
import com.android.feature.lms.domain.usecase.GetCourseGradebookUseCase
import com.android.feature.lms.domain.usecase.GetCourseMaterialsUseCase
import com.android.feature.lms.domain.usecase.GetCourseMembersUseCase
import com.android.feature.lms.domain.usecase.GetCourseProgressUseCase
import com.android.feature.lms.domain.usecase.GetCourseTopicsUseCase
import com.android.feature.lms.domain.usecase.GetTeacherCourseDetailUseCase
import com.android.feature.lms.domain.usecase.ReorderClassworkUseCase
import com.android.feature.lms.ui.coursedetail.ClassworkItem
import com.android.feature.lms.ui.coursedetail.ClassworkSection
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TeacherCourseDetailViewModel(
    private val getCourseDetailUseCase: GetTeacherCourseDetailUseCase,
    private val getCourseMembersUseCase: GetCourseMembersUseCase,
    private val getCourseProgressUseCase: GetCourseProgressUseCase,
    private val getCourseGradebookUseCase: GetCourseGradebookUseCase,
    private val exportCourseReportUseCase: ExportCourseReportUseCase,
    private val getCourseMaterialsUseCase: GetCourseMaterialsUseCase,
    private val getCourseAssignmentsUseCase: GetCourseAssignmentsUseCase,
    private val getCourseTopicsUseCase: GetCourseTopicsUseCase,
    private val reorderClassworkUseCase: ReorderClassworkUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeacherCourseDetailUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<TeacherCourseDetailEffect>()
    val effect = _effect.receiveAsFlow()

    private var courseId: String = ""

    fun load(courseId: String) {
        if (this.courseId == courseId && _uiState.value.course != null) return
        this.courseId = courseId
        loadHeader()
    }

    fun back() = _effect.trySend(TeacherCourseDetailEffect.NavigateBack)

    fun selectTab(tab: TeacherCourseTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        when (tab) {
            TeacherCourseTab.SUMMARY -> Unit
            TeacherCourseTab.MEMBERS -> if (!_uiState.value.members.loaded) loadMembers()
            // Pembelajaran needs all three lists merged, so all load together the first time.
            TeacherCourseTab.MATERIALS -> {
                if (!_uiState.value.topics.loaded) loadTopics()
                if (!_uiState.value.materials.loaded) loadMaterials()
                if (!_uiState.value.assignments.loaded) loadAssignments()
            }
            // Nilai now surfaces the learning-progress breakdown above the gradebook, so both
            // data sources load together the first time this tab is opened.
            TeacherCourseTab.GRADES -> {
                if (!_uiState.value.gradebook.loaded) loadGradebook()
                if (!_uiState.value.progress.loaded) loadProgress()
            }
        }
    }

    fun refresh() {
        when (_uiState.value.selectedTab) {
            TeacherCourseTab.SUMMARY -> loadHeader()
            TeacherCourseTab.MEMBERS -> loadMembers()
            TeacherCourseTab.MATERIALS -> {
                loadTopics()
                loadMaterials()
                loadAssignments()
            }
            TeacherCourseTab.GRADES -> {
                loadGradebook()
                loadProgress()
            }
        }
    }

    fun requestExport(kind: ReportKind) = _uiState.update { it.copy(exportSheetFor = kind) }

    fun dismissExportSheet() = _uiState.update { it.copy(exportSheetFor = null) }

    fun exportAs(format: String) {
        val kind = _uiState.value.exportSheetFor ?: return
        _uiState.update { it.copy(exportSheetFor = null, isExporting = true) }
        viewModelScope.launch {
            exportCourseReportUseCase(courseId, kind, format).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(isExporting = false) }
                        resource.data?.let { _effect.trySend(TeacherCourseDetailEffect.SaveReport(it)) }
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(isExporting = false) }
                        _effect.trySend(TeacherCourseDetailEffect.ShowToast(resource.message ?: "Gagal mengekspor"))
                    }

                    is Resource.Loading -> _uiState.update { it.copy(isExporting = true) }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Persist a drag-reorder within [section]: optimistically renumbers every item in the section
     * to its new position (and, for a cross-section move, [section]'s topicId), then PATCHes. On
     * failure it reverts to the materials/assignments snapshot from just before the drag — the
     * server never returns updated rows (`result: null`), so there is nothing to reconcile on success.
     */
    fun reorderSection(section: ClassworkSection, newOrder: List<ClassworkItem>) {
        val previousMaterials = _uiState.value.materials
        val previousAssignments = _uiState.value.assignments
        val topicId = section.id.takeIf { it != "untopiced" }
        val orderById = newOrder.withIndex().associate { (index, item) -> item.id to index }

        _uiState.update { state ->
            state.copy(
                materials = state.materials.copy(
                    data = state.materials.data?.map { material ->
                        orderById["m-${material.id}"]?.let { material.copy(order = it, topicId = topicId) } ?: material
                    },
                ),
                assignments = state.assignments.copy(
                    data = state.assignments.data?.map { assignment ->
                        orderById["a-${assignment.id}"]?.let { assignment.copy(order = it, topicId = topicId) } ?: assignment
                    },
                ),
            )
        }

        val payload = newOrder.withIndex().map { (index, item) ->
            when (item) {
                is ClassworkItem.MaterialWork -> ReorderClassworkEntry(ClassworkKind.MATERIAL, item.material.id, index, topicId)
                is ClassworkItem.AssignmentWork -> ReorderClassworkEntry(ClassworkKind.ASSIGNMENT, item.assignment.id, index, topicId)
            }
        }

        viewModelScope.launch {
            reorderClassworkUseCase(courseId, payload).collect { resource ->
                if (resource is Resource.Error) {
                    _uiState.update { it.copy(materials = previousMaterials, assignments = previousAssignments) }
                    _effect.trySend(TeacherCourseDetailEffect.ShowToast(resource.message ?: "Gagal menyimpan urutan"))
                }
            }
        }
    }

    private fun loadHeader() {
        viewModelScope.launch {
            getCourseDetailUseCase(courseId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingHeader = it.course == null, headerError = null) }
                    is Resource.Success -> _uiState.update { it.copy(isLoadingHeader = false, course = resource.data, headerError = null) }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingHeader = false, headerError = resource.message) }
                    else -> Unit
                }
            }
        }
    }

    private fun loadMembers() {
        viewModelScope.launch {
            getCourseMembersUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(members = it.members.reduce(resource)) }
            }
        }
    }

    private fun loadProgress() {
        viewModelScope.launch {
            getCourseProgressUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(progress = it.progress.reduce(resource)) }
            }
        }
    }

    private fun loadGradebook() {
        viewModelScope.launch {
            getCourseGradebookUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(gradebook = it.gradebook.reduce(resource)) }
            }
        }
    }

    private fun loadTopics() {
        viewModelScope.launch {
            getCourseTopicsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(topics = it.topics.reduce(resource)) }
            }
        }
    }

    private fun loadMaterials() {
        viewModelScope.launch {
            getCourseMaterialsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(materials = it.materials.reduce(resource)) }
            }
        }
    }

    private fun loadAssignments() {
        viewModelScope.launch {
            getCourseAssignmentsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(assignments = it.assignments.reduce(resource)) }
            }
        }
    }

    private fun <T> TabData<T>.reduce(resource: Resource<T>): TabData<T> = when (resource) {
        is Resource.Loading -> copy(isLoading = !loaded)
        is Resource.Success -> copy(isLoading = false, data = resource.data, error = null, loaded = true)
        is Resource.Error -> copy(isLoading = false, error = resource.message)
        else -> this
    }
}
