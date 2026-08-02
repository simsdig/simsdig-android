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
import com.android.feature.lms.domain.usecase.GetCourseQuizzesUseCase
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
    private val getCourseQuizzesUseCase: GetCourseQuizzesUseCase,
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

    /** Called after returning from the settings screen with an edit/archive/restore applied — the in-memory header snapshot is now stale. */
    fun reloadHeader() = loadHeader()

    fun selectTab(tab: TeacherCourseTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        when (tab) {
            TeacherCourseTab.SUMMARY -> Unit
            TeacherCourseTab.MEMBERS -> if (!_uiState.value.members.loaded) loadMembers()
            // Pembelajaran needs all four lists merged, so all load together the first time.
            TeacherCourseTab.MATERIALS -> {
                if (!_uiState.value.topics.loaded) loadTopics()
                if (!_uiState.value.materials.loaded) loadMaterials()
                if (!_uiState.value.assignments.loaded) loadAssignments()
                if (!_uiState.value.quizzes.loaded) loadQuizzes()
            }
            // Nilai now surfaces the learning-progress breakdown above the gradebook, so both
            // data sources load together the first time this tab is opened.
            TeacherCourseTab.GRADES -> {
                if (!_uiState.value.gradebook.loaded) loadGradebook()
                if (!_uiState.value.progress.loaded) loadProgress()
            }
        }
    }

    /**
     * Pull-to-refresh: reload whatever the current tab shows. `isRefreshing` clears itself once the
     * first of those reloads reports a non-loading result (mirrors the student `CourseDetailViewModel`'s
     * pattern) — with multiple loaders in flight for one tab (Pembelajaran/Nilai), the spinner can
     * disappear slightly before the slowest of them actually finishes; a minor, accepted quirk.
     */
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        when (_uiState.value.selectedTab) {
            TeacherCourseTab.SUMMARY -> loadHeader()
            TeacherCourseTab.MEMBERS -> loadMembers()
            TeacherCourseTab.MATERIALS -> {
                loadTopics()
                loadMaterials()
                loadAssignments()
                loadQuizzes()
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
     * Persist a drag-reorder within one section: optimistically renumbers every item in [section]
     * to its new position, then PATCHes. Cross-section moves go through [moveClasswork] instead — it
     * needs both sections' items renumbered as one atomic operation. On failure this reverts to the
     * materials/assignments snapshot from just before the drag — the server never returns updated
     * rows (`result: null`), so there is nothing to reconcile on success.
     */
    fun reorderSection(section: ClassworkSection, newOrder: List<ClassworkItem>) {
        val previousMaterials = _uiState.value.materials
        val previousAssignments = _uiState.value.assignments
        val previousQuizzes = _uiState.value.quizzes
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
                quizzes = state.quizzes.copy(
                    data = state.quizzes.data?.map { quiz ->
                        orderById["q-${quiz.id}"]?.let { quiz.copy(order = it, topicId = topicId) } ?: quiz
                    },
                ),
            )
        }

        val payload = newOrder.withIndex().map { (index, item) -> item.toReorderEntry(index, topicId) }

        viewModelScope.launch {
            reorderClassworkUseCase(courseId, payload).collect { resource ->
                if (resource is Resource.Error) {
                    _uiState.update {
                        it.copy(
                            materials = previousMaterials,
                            assignments = previousAssignments,
                            quizzes = previousQuizzes,
                        )
                    }
                    _effect.trySend(TeacherCourseDetailEffect.ShowToast(resource.message ?: "Gagal menyimpan urutan"))
                }
            }
        }
    }

    /**
     * Persist a cross-topic drag: [item] leaves [from] and lands in [to] (at the front if
     * [toFront], else the back). Unlike [reorderSection] this touches TWO sections' worth of items
     * at once, so both the optimistic state update and the PATCH payload are built here as ONE
     * atomic operation — not two sequential [reorderSection] calls. Two independent calls used to
     * be how this worked, each with its own revert-on-error snapshot; an error reverting just the
     * "remove from source" half could undo the move even after the "add to destination" half had
     * already succeeded, and a source topic left empty by the move sent a payload with zero entries
     * for it. Reverts to the pre-drag snapshot on failure, same as [reorderSection].
     */
    fun moveClasswork(item: ClassworkItem, from: ClassworkSection, to: ClassworkSection, toFront: Boolean) {
        val previousMaterials = _uiState.value.materials
        val previousAssignments = _uiState.value.assignments
        val previousQuizzes = _uiState.value.quizzes

        val remaining = from.items.filterNot { it.id == item.id }
        val target = if (toFront) listOf(item) + to.items else to.items + item
        val fromTopicId = from.id.takeIf { it != "untopiced" }
        val toTopicId = to.id.takeIf { it != "untopiced" }

        val placement = buildMap {
            remaining.withIndex().forEach { (index, entry) -> put(entry.id, index to fromTopicId) }
            target.withIndex().forEach { (index, entry) -> put(entry.id, index to toTopicId) }
        }

        _uiState.update { state ->
            state.copy(
                materials = state.materials.copy(
                    data = state.materials.data?.map { material ->
                        placement["m-${material.id}"]?.let { (index, topicId) -> material.copy(order = index, topicId = topicId) } ?: material
                    },
                ),
                assignments = state.assignments.copy(
                    data = state.assignments.data?.map { assignment ->
                        placement["a-${assignment.id}"]?.let { (index, topicId) -> assignment.copy(order = index, topicId = topicId) } ?: assignment
                    },
                ),
                quizzes = state.quizzes.copy(
                    data = state.quizzes.data?.map { quiz ->
                        placement["q-${quiz.id}"]?.let { (index, topicId) -> quiz.copy(order = index, topicId = topicId) } ?: quiz
                    },
                ),
            )
        }

        val payload = remaining.withIndex().map { (index, entry) -> entry.toReorderEntry(index, fromTopicId) } +
            target.withIndex().map { (index, entry) -> entry.toReorderEntry(index, toTopicId) }

        viewModelScope.launch {
            reorderClassworkUseCase(courseId, payload).collect { resource ->
                if (resource is Resource.Error) {
                    _uiState.update {
                        it.copy(
                            materials = previousMaterials,
                            assignments = previousAssignments,
                            quizzes = previousQuizzes,
                        )
                    }
                    _effect.trySend(TeacherCourseDetailEffect.ShowToast(resource.message ?: "Gagal memindahkan ke topik lain"))
                }
            }
        }
    }

    private fun ClassworkItem.toReorderEntry(order: Int, topicId: String?): ReorderClassworkEntry = when (this) {
        is ClassworkItem.MaterialWork -> ReorderClassworkEntry(ClassworkKind.MATERIAL, material.id, order, topicId)
        is ClassworkItem.AssignmentWork -> ReorderClassworkEntry(ClassworkKind.ASSIGNMENT, assignment.id, order, topicId)
        is ClassworkItem.QuizWork -> ReorderClassworkEntry(ClassworkKind.QUIZ, quiz.id, order, topicId)
    }

    /** Opens the "Pindah ke topik lain" sheet for [item], remembering which section it's leaving. */
    fun requestMoveToTopic(item: ClassworkItem, from: ClassworkSection) {
        _uiState.update { it.copy(moveSheetTarget = MoveClassworkTarget(item, from)) }
    }

    fun dismissMoveSheet() = _uiState.update { it.copy(moveSheetTarget = null) }

    /**
     * Commits the sheet's chosen destination topic via [moveClasswork] — the same atomic
     * persistence path the (unreliable) drag hand-off used. [topicId] may name a topic that
     * currently has zero items, in which case it has no [ClassworkSection] yet; an empty one is
     * synthesized here so [moveClasswork] still has somewhere to append the item.
     */
    fun confirmMoveToTopic(topicId: String, title: String) {
        val target = _uiState.value.moveSheetTarget ?: return
        dismissMoveSheet()
        val to = _uiState.value.classworkSections.find { it.id == topicId }
            ?: ClassworkSection(id = topicId, title = title, items = emptyList())
        moveClasswork(target.item, target.from, to, toFront = false)
    }

    /**
     * Persist a drag-reorder of the topics themselves (the "untopiced" bucket never takes part —
     * it isn't a real topic): optimistically renumbers every topic to its new position, then
     * PATCHes the same reorder endpoint with `TOPIC` entries (order only, topicId ignored
     * server-side for these). Reverts to the pre-drag topic snapshot on failure.
     */
    fun reorderSections(newOrder: List<ClassworkSection>) {
        val previousTopics = _uiState.value.topics
        val orderById = newOrder.withIndex().associate { (index, section) -> section.id to index }

        _uiState.update { state ->
            state.copy(
                topics = state.topics.copy(
                    data = state.topics.data?.map { topic ->
                        orderById[topic.id]?.let { topic.copy(order = it) } ?: topic
                    },
                ),
            )
        }

        val payload = newOrder.withIndex().map { (index, section) ->
            ReorderClassworkEntry(ClassworkKind.TOPIC, section.id, index, topicId = null)
        }

        viewModelScope.launch {
            reorderClassworkUseCase(courseId, payload).collect { resource ->
                if (resource is Resource.Error) {
                    _uiState.update { it.copy(topics = previousTopics) }
                    _effect.trySend(TeacherCourseDetailEffect.ShowToast(resource.message ?: "Gagal menyimpan urutan topik"))
                }
            }
        }
    }

    private fun loadHeader() {
        viewModelScope.launch {
            getCourseDetailUseCase(courseId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _uiState.update { it.copy(isLoadingHeader = it.course == null, headerError = null) }
                    is Resource.Success -> _uiState.update { it.copy(isLoadingHeader = false, course = resource.data, headerError = null, isRefreshing = false) }
                    is Resource.Error -> _uiState.update { it.copy(isLoadingHeader = false, headerError = resource.message, isRefreshing = false) }
                    else -> Unit
                }
            }
        }
    }

    private fun loadMembers() {
        viewModelScope.launch {
            getCourseMembersUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(members = it.members.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadProgress() {
        viewModelScope.launch {
            getCourseProgressUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(progress = it.progress.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadGradebook() {
        viewModelScope.launch {
            getCourseGradebookUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(gradebook = it.gradebook.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadTopics() {
        viewModelScope.launch {
            getCourseTopicsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(topics = it.topics.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadMaterials() {
        viewModelScope.launch {
            getCourseMaterialsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(materials = it.materials.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadAssignments() {
        viewModelScope.launch {
            getCourseAssignmentsUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(assignments = it.assignments.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
            }
        }
    }

    private fun loadQuizzes() {
        viewModelScope.launch {
            getCourseQuizzesUseCase(courseId).collect { resource ->
                _uiState.update { it.copy(quizzes = it.quizzes.reduce(resource), isRefreshing = it.isRefreshing && resource is Resource.Loading) }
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
