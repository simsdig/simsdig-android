package com.android.feature.lms.domain.usecase

import com.android.feature.lms.domain.model.ReportKind
import com.android.feature.lms.domain.repository.TeacherLmsRepository

class ExportCourseReportUseCase(private val repository: TeacherLmsRepository) {
    operator fun invoke(courseId: String, kind: ReportKind, format: String) = when (kind) {
        ReportKind.PROGRESS -> repository.exportProgress(courseId, format)
        ReportKind.GRADEBOOK -> repository.exportGradebook(courseId, format)
    }
}
