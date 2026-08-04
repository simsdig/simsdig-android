package com.android.feature.extracurricular.ui.list

import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.ui.JoinState

data class ExtracurricularListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val all: List<Extracurricular> = emptyList(),
    val query: String = "",
    val error: String? = null,
    /** Club id -> membership, from the locally recorded join outcomes. */
    val joinStates: Map<String, JoinState> = emptyMap(),
    /** Club id -> membership as the server reports it (`GET api/extracurriculars/me`). */
    val serverJoinStates: Map<String, JoinState> = emptyMap(),
    /** Whether that call has answered — an empty map means "no memberships", not "unknown". */
    val serverMembershipsLoaded: Boolean = false,
) {
    /**
     * Once the server has answered it is the whole truth, absences included: a club missing
     * from `me` is one the student is not in, whatever a stale local record says. Until then
     * the recorded join outcomes stand in, so a fresh application does not read as "belum".
     */
    fun joinStateOf(id: String): JoinState = when {
        serverMembershipsLoaded -> serverJoinStates[id] ?: JoinState.Idle
        else -> joinStates[id] ?: JoinState.Idle
    }

    /** Client-side filter (the club list is small); server search is not used. */
    val visible: List<Extracurricular>
        get() = if (query.isBlank()) {
            all
        } else {
            all.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.shortDescription.contains(query, ignoreCase = true)
            }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && visible.isEmpty()
    val showError: Boolean get() = !isLoading && error != null && all.isEmpty()
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface ExtracurricularListEffect {
    data class NavigateToDetail(val slug: String, val id: String) : ExtracurricularListEffect
    data class ShowToast(val message: String) : ExtracurricularListEffect
}
