package com.android.feature.violation.ui.create

import com.android.feature.violation.domain.model.SchoolCalendar
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.ViolationType
import java.time.LocalDate

enum class PhotoStatus { UPLOADING, UPLOADED, FAILED }

/** [bytes] stay for the thumbnail and for a retry, so a failed upload never asks the user to pick again. */
class ViolationPhoto(
    val id: Int,
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val status: PhotoStatus,
    val key: String? = null,
    val error: String? = null
) {
    fun copy(status: PhotoStatus = this.status, key: String? = this.key, error: String? = this.error) =
        ViolationPhoto(id, fileName, mimeType, bytes, status, key, error)
}

data class ViolationCreateErrors(
    val students: String? = null,
    val type: String? = null,
    val date: String? = null,
    val description: String? = null,
    val photos: String? = null
)

data class ViolationCreateUiState(
    val today: LocalDate,
    val date: LocalDate,
    val selectedStudents: List<StudentOption> = emptyList(),
    val studentQuery: String = "",
    val studentResults: List<StudentOption> = emptyList(),
    val isSearchingStudents: Boolean = false,
    val studentSearchError: String? = null,
    val types: List<ViolationType> = emptyList(),
    val isLoadingTypes: Boolean = false,
    val typesError: String? = null,
    val selectedTypeId: String? = null,
    val description: String = "",
    val photos: List<ViolationPhoto> = emptyList(),
    val errors: ViolationCreateErrors = ViolationCreateErrors(),
    val isSubmitting: Boolean = false
) {
    val isUploading: Boolean get() = photos.any { it.status == PhotoStatus.UPLOADING }

    val hasFailedUpload: Boolean get() = photos.any { it.status == PhotoStatus.FAILED }

    val canAddPhoto: Boolean get() = photos.size < ViolationRules.MAX_PHOTOS && !isSubmitting

    val canAddStudent: Boolean get() = selectedStudents.size < ViolationRules.MAX_STUDENTS

    val isDateInFuture: Boolean get() = SchoolCalendar.isInFuture(date, today)

    val uploadedPhotoKeys: List<String>
        get() = photos.filter { it.status == PhotoStatus.UPLOADED }.mapNotNull { it.key }

    val descriptionCounter: String get() = "${description.length}/${ViolationRules.MAX_DESCRIPTION_LENGTH}"

    val canSubmit: Boolean
        get() = selectedStudents.isNotEmpty() &&
            selectedTypeId != null &&
            !isDateInFuture &&
            !isUploading &&
            !hasFailedUpload &&
            !isSubmitting
}

sealed interface ViolationCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : ViolationCreateEffect

    data object Submitted : ViolationCreateEffect
}
