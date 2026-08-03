package com.android.feature.jadwal.ui.jadwal

import com.android.feature.jadwal.domain.model.ScheduleEntry
import com.android.feature.jadwal.ui.util.DayOfWeekLabels

/** A selectable class in the filter dropdown. */
data class ClassOption(val id: String, val name: String)

data class JadwalUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    /**
     * The caller's own timetable, already scoped server-side and sorted by day then slot order
     * (see ScheduleMappers). For a student that is one rombel; for a teacher, every class they
     * teach; only staff/admin ever see the whole school here.
     */
    val allEntries: List<ScheduleEntry> = emptyList(),
    /** Currently selected day tab (raw `dayOfWeek`); null until data loads. */
    val selectedDay: Int? = null,
    /** Selected class filter; null = "Semua Kelas". */
    val selectedClassId: String? = null,
    val error: String? = null,
) {
    /** Distinct days present in the data, ordered Senin-first with Minggu last. */
    val availableDays: List<Int>
        get() = allEntries.map { it.dayOfWeek }.distinct().sortedBy { DayOfWeekLabels.orderIndex(it) }

    /** Distinct classes present in the data, for the filter dropdown (sorted by name). */
    val classes: List<ClassOption>
        get() = allEntries
            .map { ClassOption(it.classId, it.className) }
            .distinctBy { it.id }
            .sortedBy { it.name }

    /** Entries for the selected day and class filter, already ordered by slot. */
    val visibleEntries: List<ScheduleEntry>
        get() = allEntries.filter { entry ->
            entry.dayOfWeek == selectedDay &&
                (selectedClassId == null || entry.classId == selectedClassId)
        }

    val selectedClassName: String?
        get() = selectedClassId?.let { id -> classes.firstOrNull { it.id == id }?.name }

    /**
     * The class filter only earns its place when there is something to switch between. A student's
     * timetable is a single rombel, so the pill would just be a dead control offering "Semua Kelas"
     * and the one class they are already looking at.
     */
    val showClassFilter: Boolean get() = classes.size > 1

    val isEmpty: Boolean get() = !isLoading && error == null && allEntries.isEmpty()

    /** No entries for the current day/class filter, but data exists overall. */
    val isDayEmpty: Boolean
        get() = !isLoading && error == null && allEntries.isNotEmpty() && visibleEntries.isEmpty()

    /** Error with nothing already on screen -> full error state (otherwise a toast is enough). */
    val showError: Boolean get() = !isLoading && error != null && allEntries.isEmpty()
}

/** One-off UI effects. User intents are plain public functions on the ViewModel. */
sealed interface JadwalEffect {
    data class ShowToast(val message: String) : JadwalEffect
}
