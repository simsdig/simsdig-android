package com.android.feature.extracurricular.ui.list

import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.ui.JoinState

data class ExtracurricularListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val all: List<Extracurricular> = emptyList(),
    val query: String = "",
    val error: String? = null,
    /** Club id -> membership, for clubs the student has a recorded status for. */
    val joinStates: Map<String, JoinState> = emptyMap(),
) {
    /** Anything unrecorded reads as "not joined yet". */
    fun joinStateOf(id: String): JoinState = joinStates[id] ?: JoinState.Idle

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
    data class NavigateToDetail(val slug: String) : ExtracurricularListEffect
    data class ShowToast(val message: String) : ExtracurricularListEffect
}
