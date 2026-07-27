package com.android.feature.classroster.ui.detail

import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus

data class ClassRosterDetailUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val classDetail: ClassDetail? = null,
    val error: String? = null,

    /** Roster multi-select — student ids checked for a move/unassign action. */
    val selectedStudentIds: Set<String> = emptySet(),

    // ---- Tambah Siswa (assign) sheet ----
    val showAssignSheet: Boolean = false,
    val availableStudentsLoading: Boolean = false,
    val availableStudents: List<AvailableStudent> = emptyList(),
    val availableStudentsQuery: String = "",
    val selectedAvailableStudentIds: Set<String> = emptySet(),
    val assigning: Boolean = false,

    // ---- Pindahkan (move) sheet ----
    val showMoveSheet: Boolean = false,
    val moveTargetClassesLoading: Boolean = false,
    val moveTargetClasses: List<SchoolClass> = emptyList(),
    val moveTargetQuery: String = "",
    val selectedTargetClassId: String? = null,
    val moving: Boolean = false,

    // ---- Keluarkan (unassign) dialog ----
    val showUnassignDialog: Boolean = false,
    val unassignStatus: UnassignStudentStatus? = null,
    val unassigning: Boolean = false,
) {
    val students get() = classDetail?.students.orEmpty()
    val isEmpty: Boolean get() = !loading && error == null && classDetail != null && students.isEmpty()
    val showError: Boolean get() = !loading && error != null && classDetail == null
    val hasSelection: Boolean get() = selectedStudentIds.isNotEmpty()

    /**
     * [availableStudents] is fetched once (unfiltered) per sheet open; the backend's own `search`
     * only matches by name, so name/NISN/NIPD filtering happens here, client-side, instead.
     */
    val visibleAvailableStudents: List<AvailableStudent>
        get() = availableStudentsQuery.trim().let { query ->
            if (query.isBlank()) {
                availableStudents
            } else {
                availableStudents.filter {
                    it.name.contains(query, ignoreCase = true) ||
                        it.nisn.contains(query, ignoreCase = true) ||
                        it.nipd.contains(query, ignoreCase = true)
                }
            }
        }
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ClassRosterDetailEffect {
    data class ShowToast(val message: String) : ClassRosterDetailEffect
}
