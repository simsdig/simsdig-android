package com.android.feature.classroster.ui.detail

import com.android.feature.classroster.domain.model.AvailableStudent
import com.android.feature.classroster.domain.model.ClassDetail
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.domain.model.UnassignStudentStatus

/** The server returns no more students than this per search, and has no next page. */
const val AVAILABLE_STUDENTS_LIMIT = 50

data class ClassRosterDetailUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val classDetail: ClassDetail? = null,
    val error: String? = null,

    val selectedStudentIds: Set<String> = emptySet(),

    val showAssignSheet: Boolean = false,
    val availableStudentsLoading: Boolean = false,
    val availableStudentsError: String? = null,
    /** Everybody the searches of this sheet brought in, so a NISN or NIPD can be matched among them. */
    val availableStudents: List<AvailableStudent> = emptyList(),
    /** The last answer was full, so there may be students that are not in it. */
    val availableStudentsCutOff: Boolean = false,
    val availableStudentsQuery: String = "",
    val selectedAvailableStudentIds: Set<String> = emptySet(),
    val assigning: Boolean = false,

    val showMoveSheet: Boolean = false,
    val moveTargetClassesLoading: Boolean = false,
    val moveTargetClasses: List<SchoolClass> = emptyList(),
    val moveTargetQuery: String = "",
    val selectedTargetClassId: String? = null,
    val moving: Boolean = false,

    val showUnassignDialog: Boolean = false,
    val unassignStatus: UnassignStudentStatus? = null,
    val unassigning: Boolean = false,
) {
    val students get() = classDetail?.students.orEmpty()
    val isEmpty: Boolean get() = !loading && error == null && classDetail != null && students.isEmpty()
    val showError: Boolean get() = !loading && error != null && classDetail == null
    val hasSelection: Boolean get() = selectedStudentIds.isNotEmpty()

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

    /** The students shown are from an earlier answer, and the server is still being asked for the rest. */
    val showSearchingMoreStudents: Boolean
        get() = availableStudentsLoading && visibleAvailableStudents.isNotEmpty()

    /** Not while loading: until then [availableStudentsCutOff] is about the text before. */
    val showAvailableStudentsHint: Boolean
        get() = availableStudentsCutOff && !availableStudentsLoading && availableStudentsError == null &&
            visibleAvailableStudents.isNotEmpty()
}

sealed interface ClassRosterDetailEffect {
    data class ShowToast(val message: String) : ClassRosterDetailEffect
}
