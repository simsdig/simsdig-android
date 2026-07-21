package com.android.feature.jadwal.data.mapper

import com.android.feature.jadwal.data.remote.dto.ScheduleDto
import com.android.feature.jadwal.data.remote.dto.ScheduleListResponse
import com.android.feature.jadwal.domain.model.ScheduleEntry

object ScheduleMappers {

    fun toDomainList(response: ScheduleListResponse): List<ScheduleEntry> =
        response.result.orEmpty()
            .mapNotNull { it.toDomainOrNull() }
            .sortedWith(compareBy({ it.dayOfWeek }, { it.order }))

    /**
     * Drops rows missing the essentials (id, dayOfWeek, class, subject, timeSlot) —
     * everything downstream can assume those exist.
     */
    private fun ScheduleDto.toDomainOrNull(): ScheduleEntry? {
        val entryId = id ?: return null
        val day = dayOfWeek ?: return null
        val clazz = classSubject?.clazz ?: return null
        val classId = clazz.id ?: return null
        val subject = classSubject.subject ?: return null
        val slot = timeSlot ?: return null

        return ScheduleEntry(
            id = entryId,
            dayOfWeek = day,
            classId = classId,
            className = clazz.name?.takeIf { it.isNotBlank() } ?: "(Tanpa kelas)",
            grade = clazz.grade,
            subjectName = subject.name?.takeIf { it.isNotBlank() } ?: "(Tanpa mapel)",
            subjectCode = subject.code?.takeIf { it.isNotBlank() },
            teacherName = classSubject.teacher?.name?.takeIf { it.isNotBlank() },
            timeSlotName = slot.name?.takeIf { it.isNotBlank() } ?: "-",
            startTime = slot.startTime.orEmpty(),
            endTime = slot.endTime.orEmpty(),
            order = slot.order ?: 0,
            academicPeriodName = academicPeriod?.name?.takeIf { it.isNotBlank() },
        )
    }
}
