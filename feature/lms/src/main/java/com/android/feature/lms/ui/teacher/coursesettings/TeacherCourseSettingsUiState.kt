package com.android.feature.lms.ui.teacher.coursesettings

import com.android.feature.lms.domain.model.TeacherCourseDetail

data class TeacherCourseSettingsUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val course: TeacherCourseDetail? = null,
    val descriptionInput: String = "",
    val isUploadingCover: Boolean = false,
    // Set once a new cover has been uploaded to storage but not yet PATCHed onto the course.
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

    /** Cover shown in the preview: the just-uploaded pending one, else the course's current cover. */
    val coverPreview: String
        get() = pendingCoverPreview ?: course?.course?.coverImage.orEmpty()
}

sealed interface TeacherCourseSettingsEffect {
    data class ShowToast(val message: String) : TeacherCourseSettingsEffect
    data object NavigateBack : TeacherCourseSettingsEffect

    /** Tells the screen to flag the course-detail entry below it so it reloads instead of showing stale data. */
    data object CourseChanged : TeacherCourseSettingsEffect
}
