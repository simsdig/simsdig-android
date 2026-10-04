package com.android.feature.calendar.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.feature.calendar.R
import com.android.feature.calendar.domain.model.AttendanceStatus
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.StatusCount

/*
 * How an entry and a status are named and coloured, in one place, so the dot in the grid and the
 * badge in the modal can never disagree.
 */

@get:StringRes
internal val EntryKind.labelRes: Int
    get() = when (this) {
        EntryKind.HOLIDAY -> R.string.calendar_kind_holiday
        EntryKind.EVENT -> R.string.calendar_kind_event
    }

/** Figma "Status badge": Libur in the Error tone, Kegiatan in the Primary tone. */
internal val EntryKind.badgeTone: BadgeTone
    get() = when (this) {
        EntryKind.HOLIDAY -> BadgeTone.ERROR
        EntryKind.EVENT -> BadgeTone.PRIMARY
    }

/** Figma "Calendar / Day": Libur = status/error, Kegiatan = brand/primary. */
internal val EntryKind.markerColor: Color
    @Composable get() = when (this) {
        EntryKind.HOLIDAY -> Error
        EntryKind.EVENT -> Primary
    }

@Composable
internal fun KindBadge(kind: EntryKind) = StatusBadge(label = stringResource(kind.labelRes), tone = kind.badgeTone)

@get:StringRes
internal val AttendanceStatus.labelRes: Int
    get() = when (this) {
        AttendanceStatus.PRESENT -> R.string.calendar_status_present
        AttendanceStatus.OFFICIAL_DUTY -> R.string.calendar_status_official_duty
        AttendanceStatus.DISPENSATION -> R.string.calendar_status_dispensation
        AttendanceStatus.LEAVE -> R.string.calendar_status_leave
        AttendanceStatus.EXCUSED -> R.string.calendar_status_excused
        AttendanceStatus.SICK -> R.string.calendar_status_sick
        AttendanceStatus.ABSENT -> R.string.calendar_status_absent
    }

/** "Semua", the group names joined, or a dash for a Libur that reaches nobody. Null on a Kegiatan. */
@Composable
internal fun CalendarEntry.targetText(): String? {
    val target = target ?: return null
    return when {
        target.allGroups -> stringResource(R.string.calendar_target_all)
        target.groups.isEmpty() -> stringResource(R.string.calendar_target_none)
        else -> target.groups.joinToString(", ") { it.name }
    }
}

/** "Hadir 214, Dinas Luar 2, Izin 6, dan Sakit 9", as the design writes the counts in a sentence. */
@Composable
internal fun countsText(counts: List<StatusCount>): String {
    val items = counts.map { (status, count) -> stringResource(R.string.calendar_status_count, stringResource(status.labelRes), count) }
    return when (items.size) {
        0 -> ""
        1 -> items.single()
        2 -> stringResource(R.string.calendar_list_two, items[0], items[1])
        else -> stringResource(R.string.calendar_list_last, items.dropLast(1).joinToString(", "), items.last())
    }
}
