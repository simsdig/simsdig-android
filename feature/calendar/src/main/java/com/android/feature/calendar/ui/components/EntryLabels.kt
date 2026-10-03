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
import com.android.feature.calendar.ui.util.CalendarFormat

/*
 * How an entry and a status are named and coloured, in one place, so the dot in the grid, the badge
 * in the list and the badge in the sheet can never disagree.
 */

@get:StringRes
internal val EntryKind.labelRes: Int
    get() = when (this) {
        EntryKind.HOLIDAY -> R.string.calendar_kind_holiday
        EntryKind.EVENT -> R.string.calendar_kind_event
    }

/** Figma "Calendar / Entry row": Libur in the Error tone, Kegiatan in the Primary tone. */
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

/** Figma "Status badge" mapping: Hadir Success, Sakit Warning, Alfa Error, the declared ones Info. */
internal val AttendanceStatus.badgeTone: BadgeTone
    get() = when (this) {
        AttendanceStatus.PRESENT -> BadgeTone.SUCCESS
        AttendanceStatus.SICK -> BadgeTone.WARNING
        AttendanceStatus.ABSENT -> BadgeTone.ERROR
        AttendanceStatus.OFFICIAL_DUTY,
        AttendanceStatus.DISPENSATION,
        AttendanceStatus.LEAVE,
        AttendanceStatus.EXCUSED,
        -> BadgeTone.INFO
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

/** The entry row's second line: the range, plus " · target" for a Libur. */
@Composable
internal fun CalendarEntry.rangeWithTarget(): String {
    val range = CalendarFormat.range(startDate, endDate)
    val targetText = targetText() ?: return range
    return stringResource(R.string.calendar_entry_with_target, range, targetText)
}
