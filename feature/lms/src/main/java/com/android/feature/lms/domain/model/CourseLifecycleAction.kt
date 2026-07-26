package com.android.feature.lms.domain.model

/** Actions the teacher-facing settings screen can send to `POST /courses/{id}/actions`. */
enum class CourseLifecycleAction {
    ARCHIVE,
    RESTORE,
}
