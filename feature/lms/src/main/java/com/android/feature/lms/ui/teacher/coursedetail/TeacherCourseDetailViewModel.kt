package com.android.feature.lms.ui.teacher.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    // Buffered: a save can fail while the settings screen covers this one.
    private val _effect = Channel<TeacherCourseDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var courseId: String = ""

    private var isSavingOrder = false
    private var reloadAfterSave = false

    // Counts the changes of the order and the ends of saving, which is when a list read earlier is out of date.
    private var orderVersion = 0

    fun load(courseId: String) {
        if (this.courseId == courseId && _uiState.value.course != null) return
        this.courseId = courseId
        loadHeader()
    }

    fun back() = _effect.trySend(TeacherCourseDetailEffect.NavigateBack)

    fun reloadHeader() = loadHeader()

    fun selectTab(tab: TeacherCourseTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        when (tab) {
            TeacherCourseTab.SUMMARY -> Unit
            TeacherCourseTab.MEMBERS -> if (!_uiState.value.members.loaded) loadMembers()
            TeacherCourseTab.MATERIALS -> {
                if (!_uiState.value.topics.loaded) loadTopics()
                if (!_uiState.value.materials.loaded) loadMaterials()
                if (!_uiState.value.assignments.loaded) loadAssignments()
                if (!_uiState.value.quizzes.loaded) loadQuizzes()
            }
            TeacherCourseTab.GRADES -> {
                if (!_uiState.value.gradebook.loaded) loadGradebook()
                if (!_uiState.value.progress.loaded) loadProgress()
            }
        }
    }

    // `isRefreshing` clears on the first finished loader, so the spinner may stop before the slowest.
    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        when (_uiState.value.selectedTab) {
            TeacherCourseTab.SUMMARY -> loadHeader()
            TeacherCourseTab.MEMBERS -> loadMembers()
            TeacherCourseTab.MATERIALS -> loadClassworkLists()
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

    fun reorderSection(sectionId: String, itemIds: List<String>) = changeOrder { order ->
        val topicId = topicIdOf(sectionId)
        val current = order.itemsIn(topicId)
        order.withItems(topicId, itemIds.filter { it in current } + current.filterNot { it in itemIds })
    }

    fun moveClasswork(itemId: String, toSectionId: String, toFront: Boolean) = changeOrder { order ->
        val from = order.items[itemId]?.topicId
        val to = topicIdOf(toSectionId)
        if (itemId !in order.items || from == to) return@changeOrder order
        val target = order.itemsIn(to)
        order.withItems(from, order.itemsIn(from) - itemId)
            .withItems(to, if (toFront) listOf(itemId) + target else target + itemId)
    }

    fun requestMoveToTopic(item: ClassworkItem, from: ClassworkSection) {
        if (!_uiState.value.isClassworkComplete) {
            _effect.trySend(
                TeacherCourseDetailEffect.ShowToast("Daftar pembelajaran belum dimuat lengkap. Muat ulang, lalu coba lagi."),
            )
            return
        }
        _uiState.update { it.copy(moveSheetTarget = MoveClassworkTarget(item, from)) }
    }

    fun dismissMoveSheet() = _uiState.update { it.copy(moveSheetTarget = null) }

    fun confirmMoveToTopic(topicId: String) {
        val target = _uiState.value.moveSheetTarget ?: return
        dismissMoveSheet()
        moveClasswork(target.item.id, topicId, toFront = false)
    }

    fun reorderSections(topicIds: List<String>) = changeOrder { order ->
        order.withTopics(topicIds.filter { it in order.topics })
    }

    // Always applied to the order on screen now, never to the lists the gesture started with (SG-760).
    private fun changeOrder(change: (ClassworkOrder) -> ClassworkOrder) {
        val current = _uiState.value.classworkOrder
        val changed = change(current)
        if (changed == current) return
        orderVersion++
        _uiState.update { it.withOrder(changed) }
        if (!isSavingOrder) saveOrder(onServer = current)
    }

    // One save at a time: the server keeps what arrives last, so two at once can end in the older order. What
    // changes meanwhile goes out next, as it is by then. Leaving the class does not drop a save.
    private fun saveOrder(onServer: ClassworkOrder) {
        isSavingOrder = true
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    sendUntilSaved(onServer)
                } finally {
                    isSavingOrder = false
                    orderVersion++
                }
                if (reloadAfterSave) {
                    reloadAfterSave = false
                    loadClassworkLists()
                }
            }
        }
    }

    private suspend fun sendUntilSaved(onServer: ClassworkOrder) {
        // What the server may have. More than one order after a failure: only the answer may have been lost.
        var possible = listOf(onServer)
        while (true) {
            val sent = _uiState.value.classworkOrder
            val changes = possible.flatMap(sent::changesSince).distinct()
            if (changes.isEmpty()) return
            val failure = sendOrder(changes)
            if (failure == null) {
                possible = listOf(sent)
                continue
            }
            reloadAfterSave = true
            if (_uiState.value.classworkOrder == sent) {
                _uiState.update { it.withOrder(possible.first()) }
                _effect.trySend(TeacherCourseDetailEffect.ShowToast(failure.message ?: ORDER_NOT_SAVED))
                return
            }
            // Something newer is on screen: the next round carries both.
            possible = possible + sent
        }
    }

    // Read to its end: the repository catches what stops its flow at the error, emits once more and crashes.
    private suspend fun sendOrder(changes: List<ReorderClassworkEntry>): Resource<Unit>? = try {
        reorderClassworkUseCase(courseId, changes).toList().lastOrNull { it is Resource.Error }
    } catch (_: Exception) {
        // A cancellation too: this runs in NonCancellable, so it is not ours.
        Resource.Error(ORDER_NOT_SAVED)
    }

    private fun topicIdOf(sectionId: String): String? = sectionId.takeIf { it != "untopiced" }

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

    private fun loadClassworkLists() {
        loadTopics()
        loadMaterials()
        loadAssignments()
        loadQuizzes()
    }

    private fun loadTopics(): Unit =
        loadOrdered({ getCourseTopicsUseCase(courseId) }) { copy(topics = topics.reduce(it)) }

    private fun loadMaterials(): Unit =
        loadOrdered({ getCourseMaterialsUseCase(courseId) }) { copy(materials = materials.reduce(it)) }

    private fun loadAssignments(): Unit =
        loadOrdered({ getCourseAssignmentsUseCase(courseId) }) { copy(assignments = assignments.reduce(it)) }

    private fun loadQuizzes(): Unit =
        loadOrdered({ getCourseQuizzesUseCase(courseId) }) { copy(quizzes = quizzes.reduce(it)) }

    // A list asked for before or during a save can still have the old order, so it is asked for again instead.
    private fun <T> loadOrdered(
        read: () -> Flow<Resource<T>>,
        show: TeacherCourseDetailUiState.(Resource<T>) -> TeacherCourseDetailUiState,
    ) {
        val version = orderVersion
        viewModelScope.launch {
            read().collect { resource ->
                val isOutdated = resource is Resource.Success && (isSavingOrder || version != orderVersion)
                when {
                    !isOutdated -> _uiState.update {
                        it.show(resource).copy(isRefreshing = it.isRefreshing && resource is Resource.Loading)
                    }
                    isSavingOrder -> reloadAfterSave = true
                    else -> loadOrdered(read, show)
                }
            }
        }
    }

    private fun <T> TabData<T>.reduce(resource: Resource<T>): TabData<T> = when (resource) {
        is Resource.Loading -> copy(isLoading = !loaded)
        is Resource.Success -> copy(isLoading = false, data = resource.data, error = null, loaded = true)
        is Resource.Error -> copy(isLoading = false, error = resource.message)
        else -> this
    }

    private companion object {
        const val ORDER_NOT_SAVED = "Gagal menyimpan urutan"
    }
}
