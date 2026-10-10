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
import com.android.feature.calendar.ui.form.PendingSave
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
        target: EntryTarget? = if (kind == EntryKind.HOLIDAY) everyone else null,
        hasStarted: Boolean = false,
    ) = CalendarEntry(id, kind, title, start, end, target, hasStarted)

    val assessment = entry("e-1", EntryKind.EVENT, "Asesmen Sumatif Akhir Semester", LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 12))
    val classMeeting = entry("e-2", EntryKind.EVENT, "Class Meeting", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 17))
    val semesterBreak = entry(
        "e-3",
        EntryKind.HOLIDAY,
        "Libur Semester Ganjil",
        LocalDate.of(2026, 12, 21),
        LocalDate.of(2027, 1, 2),
        target = EntryTarget(allGroups = false, groups = groups.take(2)),
    )
    val christmas = entry("e-4", EntryKind.HOLIDAY, "Hari Raya Natal", LocalDate.of(2026, 12, 25))
    val floodDay = entry("e-5", EntryKind.HOLIDAY, "Libur Banjir", today, hasStarted = true)

    private val entries = listOf(assessment, classMeeting, semesterBreak, christmas)

    val default = CalendarUiState(today = today, entries = entries, canManage = true)
    val dateDialog = default.copy(selectedDate = LocalDate.of(2026, 12, 25), dialogDate = LocalDate.of(2026, 12, 25))
    val dateDialogStarted = default.copy(entries = entries + floodDay, dialogDate = today)
    val deleteConfirm = dateDialog.copy(deletion = PendingDeletion(christmas, impact = null))
    val deleteEvent = default.copy(deletion = PendingDeletion(classMeeting, impact = null))

    val viewDefault = default.copy(canManage = false)
    val viewDateDialog = dateDialog.copy(canManage = false)
    val viewDateDialogStarted = dateDialogStarted.copy(canManage = false)

    val loading = CalendarUiState(today = today, isLoading = true, canManage = true)
    val failed = CalendarUiState(today = today, error = "Masalah koneksi internet", canManage = true)

    val form = EntryFormUiState(entryId = null, title = "Libur Banjir", startDate = today, groups = groups)
    val formEvent = form.copy(kind = EntryKind.EVENT, title = "Class Meeting", endDate = LocalDate.of(2026, 12, 18))
    val formMissing = form.copy(title = "", allGroups = false, showTitleError = true, showTargetError = true)
    val formSaving = form.copy(isSaving = true)
    val formGroupsFailed = form.copy(groups = emptyList(), groupsError = "Masalah koneksi internet")
    val formLoadingEntry = EntryFormUiState(entryId = "e-3", startDate = today, isLoadingEntry = true)
    val formLoadFailed = EntryFormUiState(entryId = "e-3", startDate = today, loadError = "Data kalender tidak ditemukan (E-420003)")
    val edit = EntryFormUiState(
        entryId = semesterBreak.id,
        original = semesterBreak,
        kind = EntryKind.HOLIDAY,
        title = semesterBreak.title,
        startDate = semesterBreak.startDate,
        endDate = semesterBreak.endDate,
        allGroups = false,
        groupIds = setOf("g-siswa", "g-guru"),
        groups = groups,
    )

    /** A Libur that has started: only its title takes input, and the footer says why. */
    val editStarted = EntryFormUiState(
        entryId = floodDay.id,
        original = floodDay,
        kind = EntryKind.HOLIDAY,
        title = floodDay.title,
        startDate = floodDay.startDate,
        endDate = floodDay.endDate,
        groups = groups,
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

    /** A holiday added over past dates people had worked. */
    val heldPast = heldToday.copy(startsToday = false)

    /** A past holiday moved off its dates: those days are recomputed, some into Alfa. */
    val released = CalendarImpact(
        touchesPastOrToday = true,
        liftsStartedHoliday = false,
        startsToday = false,
        held = emptyList(),
        released = listOf(StatusCount(AttendanceStatus.PRESENT, 180), StatusCount(AttendanceStatus.ABSENT, 32)),
        requiresConfirmation = true,
    )

    fun confirming(impact: CalendarImpact) = form.copy(confirmation = PendingSave(impact, form.draft))
}
