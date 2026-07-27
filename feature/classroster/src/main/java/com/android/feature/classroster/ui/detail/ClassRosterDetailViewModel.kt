package com.android.feature.classroster.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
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

    // ---- Roster selection ----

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

    // ---- Tambah Siswa (assign) ----

    fun openAssignSheet() {
        _uiState.update {
            it.copy(showAssignSheet = true, availableStudentsQuery = "", selectedAvailableStudentIds = emptySet())
        }
        availableStudentsJob?.cancel()
        availableStudentsJob = viewModelScope.launch { loadAvailableStudentsNow() }
    }

    fun dismissAssignSheet() {
        _uiState.update { it.copy(showAssignSheet = false) }
    }

    /**
     * The backend's `search` on this endpoint only matches by name, so name/NISN/NIPD filtering
     * happens client-side against the full list fetched once in [openAssignSheet] — see
     * [ClassRosterDetailUiState.visibleAvailableStudents]. No network call per keystroke.
     */
    fun onAvailableStudentsQueryChange(query: String) {
        _uiState.update { it.copy(availableStudentsQuery = query) }
    }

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

    // ---- Pindahkan (move) ----

    fun openMoveSheet() {
        if (!_uiState.value.hasSelection) return
        _uiState.update { it.copy(showMoveSheet = true, moveTargetQuery = "", selectedTargetClassId = null) }
        moveTargetJob?.cancel()
        moveTargetJob = viewModelScope.launch { loadMoveTargetsNow() }
    }

    fun dismissMoveSheet() {
        _uiState.update { it.copy(showMoveSheet = false) }
    }

    /** Same too-short-to-search gate + debounce as [onAvailableStudentsQueryChange]. */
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

    // ---- Keluarkan (unassign) ----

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

    // ---- private ----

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

    /** Fetches the full unfiltered list once; the sheet then filters client-side as the admin types. */
    private suspend fun loadAvailableStudentsNow() {
        getAvailableStudents(classId, null).collect { result ->
            when (result) {
                is Resource.Loading -> _uiState.update { it.copy(availableStudentsLoading = true) }

                is Resource.Success -> _uiState.update {
                    it.copy(availableStudentsLoading = false, availableStudents = result.data.orEmpty())
                }

                is Resource.Error -> {
                    _uiState.update { it.copy(availableStudentsLoading = false) }
                    _effect.trySend(
                        ClassRosterDetailEffect.ShowToast(result.message ?: "Gagal memuat siswa tersedia")
                    )
                }

                else -> Unit
            }
        }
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
