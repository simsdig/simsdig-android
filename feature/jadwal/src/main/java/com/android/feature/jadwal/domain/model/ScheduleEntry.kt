package com.android.feature.jadwal.domain.model

data class ScheduleEntry(
    val id: String,
    val dayOfWeek: Int,
    val classId: String,
    val className: String,
    val grade: Int?,
    val subjectName: String,
    val subjectCode: String?,
    val teacherName: String?,
    val timeSlotName: String,
    val startTime: String,
    val endTime: String,
    val order: Int,
    val academicPeriodName: String?,
)
