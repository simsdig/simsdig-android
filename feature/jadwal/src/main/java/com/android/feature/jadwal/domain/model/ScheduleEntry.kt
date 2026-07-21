package com.android.feature.jadwal.domain.model

/**
 * One timetable slot, flattened from the API's nested `schedule` shape
 * ({ classSubject { class, subject, teacher }, timeSlot, academicPeriod }).
 *
 * [dayOfWeek] is the raw integer returned by the backend; label it via
 * [com.android.feature.jadwal.ui.util.DayOfWeekLabels] (convention still to be
 * confirmed against real data).
 */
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
    /** Slot ordering within a day (1st period, 2nd period, …). */
    val order: Int,
    val academicPeriodName: String?,
)
