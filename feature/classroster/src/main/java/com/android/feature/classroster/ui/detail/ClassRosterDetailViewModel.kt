package com.android.feature.classroster.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.UnassignStudentStatus
import com.android.feature.classroster.domain.usecase.AssignStudentsToClassUseCase
import com.android.feature.classroster.domain.usecase.GetAvailableStudentsUseCase
import com.android.feature.classroster.domain.usecase.GetClassDetailUseCase
import com.android.feature.classroster.domain.usecase.GetClassesUseCase
import com.android.feature.classroster.domain.usecase.MoveStudentsUseCase
import com.android.feature.classroster.domain.usecase.UnassignStudentsFromClassUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ClassRosterDetailViewModel(
    private val getClassDetail: GetClassDetailUseCase,
    private val getAvailableStudents: GetAvailableStudentsUseCase,
    private val getClasses: GetClassesUseCase,
    private val assignStudentsToClass: AssignStudentsToClassUseCase,
    private val moveStudents: MoveStudentsUseCase,
    private val unassignStudentsFromClass: UnassignStudentsFromClassUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClassRosterDetailUiState())
    val uiState = _uiState.asStateFlow()

    // Buffered so trySend never silently drops an effect while no collector is suspended yet.
    private val _effect = Channel<ClassRosterDetailEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var classId: String = ""
    private var started = false

    private var availableStudentsJob: Job? = null
    private var moveTargetJob: Job? = null

    fun load(classId: String) {
        if (started) return
        started = true
        this.classId = classId
        loadDetail(refresh = false)
    }

    fun refresh() = loadDetail(refresh = true)

    fun retry() = loadDetail(refresh = false)

    fun toggleStudentSelection(studentId: String) {
        _uiState.update {
            val selected = it.selectedStudentIds.toMutableSet()
            if (!selected.add(studentId)) selected.remove(studentId)
            it.copy(selectedStudentIds = selected)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedStudentIds = emptySet()) }
    }

    fun openAssignSheet() {
        _uiState.update {
            it.copy(
                showAssignSheet = true,
                availableStudentsQuery = "",
                selectedAvailableStudentIds = emptySet(),
                // Whoever was just added to a class would be offered again.
                availableStudents = emptyList(),
                availableStudentsCutOff = false,
            )
        }
        searchAvailableStudents()
    }

    fun dismissAssignSheet() {
        availableStudentsJob?.cancel()
        _uiState.update { it.copy(showAssignSheet = false) }
    }

    fun onAvailableStudentsQueryChange(query: String) {
        val searched = _uiState.value.availableStudentsQuery.trim()
        _uiState.update { it.copy(availableStudentsQuery = query) }
        if (query.trim() == searched) return
        searchAvailableStudents(debounceMillis = if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MILLIS)
    }

    fun retryAvailableStudents() = searchAvailableStudents()

    fun toggleAvailableStudentSelection(studentId: String) {
        _uiState.update {
            val selected = it.selectedAvailableStudentIds.toMutableSet()
            if (!selected.add(studentId)) selected.remove(studentId)
            it.copy(selectedAvailableStudentIds = selected)
        }
    }

    fun confirmAssign() {
        val studentIds = _uiState.value.selectedAvailableStudentIds.toList()
        if (studentIds.isEmpty()) return
        viewModelScope.launch {
            assignStudentsToClass(classId, studentIds).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(assigning = true) }

                    is Resource.Success -> {
                        availableStudentsJob?.cancel()
                        _uiState.update { it.copy(assigning = false, showAssignSheet = false) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast("${studentIds.size} siswa ditambahkan ke kelas"))
                        loadDetail(refresh = true)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(assigning = false) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal menambahkan siswa"))
                    }

                    else -> Unit
                }
            }
        }
    }

    fun openMoveSheet() {
        if (!_uiState.value.hasSelection) return
        _uiState.update { it.copy(showMoveSheet = true, moveTargetQuery = "", selectedTargetClassId = null) }
        moveTargetJob?.cancel()
        moveTargetJob = viewModelScope.launch { loadMoveTargetsNow() }
    }

    fun dismissMoveSheet() {
        _uiState.update { it.copy(showMoveSheet = false) }
    }

    fun onMoveTargetQueryChange(query: String) {
        _uiState.update { it.copy(moveTargetQuery = query) }
        val trimmed = query.trim()
        moveTargetJob?.cancel()
        if (trimmed.isNotEmpty() && trimmed.length < MIN_SEARCH_LENGTH) return
        moveTargetJob = viewModelScope.launch {
            if (trimmed.isNotEmpty()) delay(SEARCH_DEBOUNCE_MILLIS)
            loadMoveTargetsNow()
        }
    }

    fun selectMoveTarget(targetClassId: String) {
        _uiState.update { it.copy(selectedTargetClassId = targetClassId) }
    }

    fun confirmMove() {
        val state = _uiState.value
        val studentIds = state.selectedStudentIds.toList()
        val targetClassId = state.selectedTargetClassId
        if (studentIds.isEmpty() || targetClassId == null) return
        viewModelScope.launch {
            moveStudents(classId, targetClassId, studentIds).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(moving = true) }

                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(moving = false, showMoveSheet = false, selectedStudentIds = emptySet())
                        }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast("${result.data ?: studentIds.size} siswa dipindahkan"))
                        loadDetail(refresh = true)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(moving = false) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal memindahkan siswa"))
                    }

                    else -> Unit
                }
            }
        }
    }

    fun openUnassignDialog() {
        if (!_uiState.value.hasSelection) return
        _uiState.update { it.copy(showUnassignDialog = true, unassignStatus = null) }
    }

    fun dismissUnassignDialog() {
        _uiState.update { it.copy(showUnassignDialog = false) }
    }

    fun setUnassignStatus(status: UnassignStudentStatus?) {
        _uiState.update { it.copy(unassignStatus = status) }
    }

    fun confirmUnassign() {
        val state = _uiState.value
        val studentIds = state.selectedStudentIds.toList()
        if (studentIds.isEmpty()) return
        viewModelScope.launch {
            unassignStudentsFromClass(classId, studentIds, state.unassignStatus).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update { it.copy(unassigning = true) }

                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(unassigning = false, showUnassignDialog = false, selectedStudentIds = emptySet())
                        }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast("${studentIds.size} siswa dikeluarkan dari kelas"))
                        loadDetail(refresh = true)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(unassigning = false) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal mengeluarkan siswa"))
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun loadDetail(refresh: Boolean) {
        viewModelScope.launch {
            getClassDetail(classId).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(loading = !refresh && it.classDetail == null, refreshing = refresh, error = null)
                    }

                    is Resource.Success -> _uiState.update {
                        it.copy(loading = false, refreshing = false, classDetail = result.data, error = null)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(loading = false, refreshing = false, error = result.message) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal memuat kelas"))
                    }

                    else -> Unit
                }
            }
        }
    }

    /** Loading starts before the debounce, so nobody is said to be missing while the search is still to be sent. */
    private fun searchAvailableStudents(debounceMillis: Long = 0L) {
        val query = _uiState.value.availableStudentsQuery.trim()
        _uiState.update { it.copy(availableStudentsLoading = true, availableStudentsError = null) }
        availableStudentsJob?.cancel()
        availableStudentsJob = viewModelScope.launch {
            delay(debounceMillis)
            getAvailableStudents(classId, query.ifEmpty { null }).collect { result ->
                when (result) {
                    is Resource.Success -> _uiState.update { it.withAvailableStudents(query, result.data.orEmpty()) }

                    is Resource.Error -> {
                        val message = result.message ?: "Gagal memuat siswa tersedia"
                        _uiState.update { it.copy(availableStudentsLoading = false, availableStudentsError = message) }
                        _effect.trySend(ClassRosterDetailEffect.ShowToast(message))
                    }

                    else -> Unit
                }
            }
        }
    }

    /**
     * Without a search text the list is the server's first students again, and whoever is ticked. A complete answer
     * has everybody of that name who is still without a class, so anybody else of that name was added elsewhere.
     */
    private fun ClassRosterDetailUiState.withAvailableStudents(
        query: String,
        answer: List<AvailableStudent>,
    ): ClassRosterDetailUiState {
        val cutOff = answer.size >= AVAILABLE_STUDENTS_LIMIT
        val kept = availableStudents.filter {
            it.id in selectedAvailableStudentIds ||
                query.isNotEmpty() && (cutOff || !it.name.contains(query, ignoreCase = true))
        }
        return copy(
            availableStudentsLoading = false,
            availableStudents = (answer + kept).distinctBy { it.id }.sortedBy { it.name.lowercase() },
            availableStudentsCutOff = cutOff,
        )
    }

    private suspend fun loadMoveTargetsNow() {
        val query = _uiState.value.moveTargetQuery.trim().takeIf { it.length >= MIN_SEARCH_LENGTH }
        getClasses(query, null, null).collect { result ->
            when (result) {
                is Resource.Loading -> _uiState.update { it.copy(moveTargetClassesLoading = true) }

                is Resource.Success -> _uiState.update {
                    it.copy(
                        moveTargetClassesLoading = false,
                        moveTargetClasses = result.data.orEmpty().filter { c -> c.id != classId },
                    )
                }

                is Resource.Error -> {
                    _uiState.update { it.copy(moveTargetClassesLoading = false) }
                    _effect.trySend(ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal memuat daftar kelas"))
                }

                else -> Unit
            }
        }
    }

    private companion object {
        const val MIN_SEARCH_LENGTH = 3
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
