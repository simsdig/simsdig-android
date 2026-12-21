package com.android.feature.violation.ui.student

import com.android.feature.violation.domain.model.AchievementOption
import com.android.feature.violation.domain.model.PointReductionForm
import com.android.feature.violation.domain.model.StudentHistoryEntry
import com.android.feature.violation.domain.model.StudentPointsDetail

data class ViolationStudentUiState(
    val isLoading: Boolean = true,
    val detail: StudentPointsDetail? = null,
    val timeline: List<StudentHistoryEntry> = emptyList(),
    /** A load failure that asking again can fix, such as being offline. */
    val error: String? = null,
    /** The student is gone or this account may no longer see points: only Kembali is offered. */
    val unavailableMessage: String? = null,
    val reduction: ReductionDialogState = ReductionDialogState()
) {
    val canReduce: Boolean
        get() = detail?.canReduce == true && !reduction.isSaving
}

data class ReductionDialogState(
    val isVisible: Boolean = false,
    val form: PointReductionForm = PointReductionForm(),
    /** Made when the form opens and kept until it closes, so every retry of this submission carries the same key. */
    val idempotencyKey: String = "",
    val pointsError: String? = null,
    val reasonError: String? = null,
    val achievementError: String? = null,
    val achievements: List<AchievementOption> = emptyList(),
    val achievementsLoading: Boolean = false,
    val achievementsLoaded: Boolean = false,
    val achievementsLoadError: String? = null,
    val isSaving: Boolean = false
) {
    /** The web hides the picker once the list has loaded empty, and then links nothing, whatever was picked before. */
    val hasNoAchievements: Boolean
        get() = achievementsLoaded && achievementsLoadError == null && achievements.isEmpty()

    val showsAchievementPicker: Boolean
        get() = achievementsLoadError == null && !hasNoAchievements

    val selectedAchievementName: String?
        get() = achievements.firstOrNull { it.id == form.achievementId }?.name
}

sealed interface ViolationStudentEffect {
    data class ShowToast(val message: String) : ViolationStudentEffect
    data class ShowSuccess(val message: String) : ViolationStudentEffect
    data class NavigateToReport(val violationId: String) : ViolationStudentEffect
    data object NavigateBack : ViolationStudentEffect

    /** The total changed, so the ranking the user came from shows an old number and maybe an old order. */
    data object PointsAreStale : ViolationStudentEffect
}
