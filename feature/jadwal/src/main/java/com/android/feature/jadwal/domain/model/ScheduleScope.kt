package com.android.feature.jadwal.domain.model

sealed interface ScheduleScope {

    data class OfClass(val classId: String) : ScheduleScope

    data class OfTeacher(val teacherId: String) : ScheduleScope

    data object WholeSchool : ScheduleScope

    data object Unassigned : ScheduleScope
}
