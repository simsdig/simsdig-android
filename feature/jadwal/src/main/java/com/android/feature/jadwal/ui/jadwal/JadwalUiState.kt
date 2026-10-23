package com.android.feature.jadwal.ui.jadwal

import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.ui.util.DayOfWeekLabels

data class ClassOption(val id: String, val name: String)

data class JadwalUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val allEntries: List<ScheduleEntry> = emptyList(),
    val selectedDay: Int? = null,
    val selectedClassId: String? = null,
    val error: String? = null,
) {
    val availableDays: List<Int>
        get() = allEntries.map { it.dayOfWeek }.distinct().sortedBy { DayOfWeekLabels.orderIndex(it) }

    val classes: List<ClassOption>
        get() = allEntries
            .map { ClassOption(it.classId, it.className) }
            .distinctBy { it.id }
            .sortedBy { it.name }

    val visibleEntries: List<ScheduleEntry>
        get() = allEntries.filter { entry ->
            entry.dayOfWeek == selectedDay &&
                (selectedClassId == null || entry.classId == selectedClassId)
        }

    val selectedClassName: String?
        get() = selectedClassId?.let { id -> classes.firstOrNull { it.id == id }?.name }

    val showClassFilter: Boolean get() = classes.size > 1

    val isEmpty: Boolean get() = !isLoading && error == null && allEntries.isEmpty()

    val isDayEmpty: Boolean
        get() = !isLoading && error == null && allEntries.isNotEmpty() && visibleEntries.isEmpty()

    val showError: Boolean get() = !isLoading && error != null && allEntries.isEmpty()
}

sealed interface JadwalEffect {
    data class ShowToast(val message: String) : JadwalEffect
}
