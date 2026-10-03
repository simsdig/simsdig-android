package com.android.feature.calendar.ui.preview

import com.android.feature.calendar.domain.model.AttendanceStatus
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.EntryTarget
import com.android.feature.calendar.domain.model.StatusCount
import com.android.feature.calendar.domain.model.TargetGroup
import com.android.feature.calendar.ui.calendar.CalendarUiState
import com.android.feature.calendar.ui.calendar.PendingDeletion
import com.android.feature.calendar.ui.form.EntryFormUiState
import java.time.LocalDate

/** The December 2026 the Figma frames draw, with "today" on the 16th. */
internal object CalendarPreviewData {

    val today: LocalDate = LocalDate.of(2026, 12, 16)

    private val everyone = EntryTarget(allGroups = true, groups = emptyList())

    val groups = listOf(
        TargetGroup("g-siswa", "Siswa"),
        TargetGroup("g-guru", "Guru"),
        TargetGroup("g-tendik", "Tendik"),
    )

    private fun entry(
        id: String,
        kind: EntryKind,
        title: String,
        start: LocalDate,
        end: LocalDate = start,
        description: String? = null,
        target: EntryTarget? = if (kind == EntryKind.HOLIDAY) everyone else null,
        hasStarted: Boolean = false,
    ) = CalendarEntry(id, kind, title, description, start, end, target, hasStarted)

    val assessment = entry("e-1", EntryKind.EVENT, "Asesmen Sumatif Akhir Semester", LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 12))
    val classMeeting = entry("e-2", EntryKind.EVENT, "Class Meeting", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18))
    val semesterBreak = entry(
        "e-3",
        EntryKind.HOLIDAY,
        "Libur Semester Ganjil",
        LocalDate.of(2026, 12, 21),
        LocalDate.of(2027, 1, 2),
        description = "Libur akhir semester ganjil.",
        target = EntryTarget(allGroups = false, groups = groups.take(2)),
    )
    val christmas = entry(
        "e-4",
        EntryKind.HOLIDAY,
        "Hari Raya Natal",
        LocalDate.of(2026, 12, 25),
        description = "Libur nasional Hari Raya Natal.",
    )
    val floodDay = entry(
        "e-5",
        EntryKind.HOLIDAY,
        "Libur Banjir",
        today,
        description = "Sekolah diliburkan karena banjir di sekitar sekolah.",
        hasStarted = true,
    )

    private val entries = listOf(assessment, classMeeting, semesterBreak, christmas)

    val default = CalendarUiState(today = today, entries = entries, canManage = true)
    val dateSelected = default.copy(selectedDate = LocalDate.of(2026, 12, 25))
    val detail = dateSelected.copy(openEntry = christmas)
    val deleteConfirm = detail.copy(deletion = PendingDeletion(christmas, impact = null))

    val viewDefault = default.copy(canManage = false)
    val viewDateSelected = dateSelected.copy(canManage = false)
    val viewDetail = default.copy(entries = entries + floodDay, canManage = false, openEntry = floodDay)

    val loading = CalendarUiState(today = today, isLoading = true, canManage = true)
    val failed = CalendarUiState(today = today, error = "Masalah koneksi internet", canManage = true)
    val emptyDate = default.copy(selectedDate = LocalDate.of(2026, 12, 20))

    val form = EntryFormUiState(
        entryId = null,
        title = "Libur Banjir",
        description = "Sekolah diliburkan karena banjir di sekitar sekolah.",
        startDate = today,
        groups = groups,
    )
    val formEvent = form.copy(kind = EntryKind.EVENT, title = "Class Meeting", description = "", endDate = LocalDate.of(2026, 12, 18))
    val formMissing = form.copy(title = "", allGroups = false, showTitleError = true, showTargetError = true)
    val edit = EntryFormUiState(
        entryId = semesterBreak.id,
        original = semesterBreak,
        kind = EntryKind.HOLIDAY,
        title = semesterBreak.title,
        description = semesterBreak.description.orEmpty(),
        startDate = semesterBreak.startDate,
        endDate = semesterBreak.endDate,
        allGroups = false,
        groupIds = setOf("g-siswa", "g-guru"),
        groups = groups,
    )
    val editStarted = edit.copy(
        entryId = floodDay.id,
        original = floodDay,
        title = floodDay.title,
        description = floodDay.description.orEmpty(),
        startDate = floodDay.startDate,
        endDate = floodDay.endDate,
        allGroups = true,
        groupIds = emptySet(),
    )

    /** The `Confirm` frame: a holiday added for today after people checked in. */
    val heldToday = CalendarImpact(
        touchesPastOrToday = true,
        liftsStartedHoliday = false,
        startsToday = true,
        held = listOf(
            StatusCount(AttendanceStatus.PRESENT, 214),
            StatusCount(AttendanceStatus.OFFICIAL_DUTY, 2),
            StatusCount(AttendanceStatus.EXCUSED, 6),
            StatusCount(AttendanceStatus.SICK, 9),
        ),
        released = emptyList(),
        requiresConfirmation = true,
    )

    /** A past holiday moved off its dates: those days are recomputed, some into Alfa. */
    val released = CalendarImpact(
        touchesPastOrToday = true,
        liftsStartedHoliday = false,
        startsToday = false,
        held = emptyList(),
        released = listOf(StatusCount(AttendanceStatus.PRESENT, 180), StatusCount(AttendanceStatus.ABSENT, 32)),
        requiresConfirmation = true,
    )
}
