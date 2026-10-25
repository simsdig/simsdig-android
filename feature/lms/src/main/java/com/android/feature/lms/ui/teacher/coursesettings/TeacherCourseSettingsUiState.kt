package com.android.feature.lms.ui.teacher.coursesettings

import com.android.feature.lms.domain.model.TeacherCourseDetail

data class TeacherCourseSettingsUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val course: TeacherCourseDetail? = null,
    val descriptionInput: String = "",
    val isUploadingCover: Boolean = false,
    val pendingCoverKey: String? = null,
    val pendingCoverPreview: String? = null,
    val isSaving: Boolean = false,
    val isPerformingAction: Boolean = false,
    val showArchiveConfirm: Boolean = false,
) {
    val hasUnsavedChanges: Boolean
        get() = course != null && (descriptionInput != course.description || pendingCoverKey != null)

    val isArchived: Boolean
        get() = course?.course?.status.equals("ARCHIVED", ignoreCase = true)

    val coverPreview: String
        get() = pendingCoverPreview ?: course?.course?.coverImage.orEmpty()
}

sealed interface TeacherCourseSettingsEffect {
    data class ShowToast(val message: String) : TeacherCourseSettingsEffect
    data object NavigateBack : TeacherCourseSettingsEffect

    data object CourseChanged : TeacherCourseSettingsEffect
}
