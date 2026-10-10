package com.android.feature.attendance.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.domain.model.AttendanceSchedule
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceWeek
import java.time.DayOfWeek

/** One gate of a schedule: when it is due and when its window runs. */
data class ScheduleGateUi(val label: String, val window: String?, val time: String?)

/** One card of the Figma "Schedule sheet": one schedule of one weekday. */
data class ScheduleDayUi(
    /** "Senin", or "Senin · Jadwal 1" on a day with more than one schedule. */
    val day: String,
    /** Masuk, and Pulang only when the schedule asks for a check-out. */
    val gates: List<ScheduleGateUi>,
    /** "Setiap 30 menit", or null when the schedule asks for no periodic tap. */
    val periodic: String?
)

/** What the sheet lists, and what it says when that is nothing. */
data class ScheduleSheetUi(val days: List<ScheduleDayUi>, val emptyMessage: String)

/** ISO weekday order, named as Core names them (`ATTENDANCE_DAY_LABELS`). */
private val DAY_NAMES = mapOf(
    DayOfWeek.MONDAY to "Senin",
    DayOfWeek.TUESDAY to "Selasa",
    DayOfWeek.WEDNESDAY to "Rabu",
    DayOfWeek.THURSDAY to "Kamis",
    DayOfWeek.FRIDAY to "Jumat",
    DayOfWeek.SATURDAY to "Sabtu",
    DayOfWeek.SUNDAY to "Minggu"
)

internal fun DayOfWeek.dayName(): String = DAY_NAMES.getValue(this)

/**
 * The schedule sheet: every weekday of the reader's group from the weekly schedule (SG-200), Monday
 * first, a weekday with no schedule left out. Until a week has been read — fresh or saved — it falls
 * back to today's schedules from `/me/config`, which is all that answer carries.
 */
internal fun scheduleSheet(week: AttendanceWeek?, today: DayOfWeek, slot: AttendanceSlot?): ScheduleSheetUi {
    if (week != null) {
        return ScheduleSheetUi(days = scheduleDays(week), emptyMessage = "Tidak ada jadwal presensi.")
    }
    val days = if (slot == null) emptyList() else scheduleDays(today, slot)
    return ScheduleSheetUi(days = days, emptyMessage = "Tidak ada jadwal presensi hari ini.")
}

/** One card per schedule of every weekday that has one, Monday first. */
internal fun scheduleDays(week: AttendanceWeek): List<ScheduleDayUi> =
    week.days
        .sortedBy { it.dayOfWeek }
        .flatMap { day -> scheduleDays(day.dayOfWeek, day.schedules) }

/** Today's schedules from `/me/config`, or the slot's own window from a server that sends none. */
internal fun scheduleDays(day: DayOfWeek, slot: AttendanceSlot): List<ScheduleDayUi> {
    val schedules = slot.schedules.ifEmpty {
        listOf(
            AttendanceSchedule(
                scheduleId = slot.scheduleId,
                window = slot.window,
                requiresCheckOut = slot.requiresCheckOut
            )
        )
    }
    return scheduleDays(day, schedules)
}

/**
 * One card per schedule of [day]. A day with two schedules reads "Senin · Jadwal 1" and "Senin ·
 * Jadwal 2", as iOS names them (`docs/specs/attendance.md` item 11).
 */
internal fun scheduleDays(day: DayOfWeek, schedules: List<AttendanceSchedule>): List<ScheduleDayUi> {
    val name = day.dayName()
    return schedules.mapIndexed { index, schedule ->
        val window = schedule.window
        ScheduleDayUi(
            day = if (schedules.size > 1) "$name · Jadwal ${index + 1}" else name,
            gates = listOfNotNull(
                ScheduleGateUi("Masuk", range(window.checkInOpenAt, window.checkInCloseAt), window.startAt?.dotted()),
                ScheduleGateUi("Pulang", range(window.checkOutOpenAt, window.checkOutCloseAt), window.endAt?.dotted())
                    .takeIf { schedule.requiresCheckOut }
            ),
            periodic = window.periodicTapIntervalMinutes?.takeIf { it > 0 }?.let { "Setiap $it menit" }
        )
    }
}

private fun range(from: String?, to: String?): String? =
    if (from != null && to != null) "Dibuka ${from.dotted()} – ${to.dotted()}" else null

private fun String.dotted(): String = replace(':', '.')

/** Figma "Schedule sheet": tall, on bg/body, one card per day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleSheet(sheet: ScheduleSheetUi, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundBodySolid,
        dragHandle = { SheetDragHandle() }
    ) {
        ScheduleSheetContent(sheet.days, sheet.emptyMessage)
    }
}

@Composable
internal fun ScheduleSheetContent(
    days: List<ScheduleDayUi>,
    emptyMessage: String = "Tidak ada jadwal presensi."
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = Spacing.xl)
    ) {
        Text(
            text = "Jadwal",
            modifier = Modifier.padding(horizontal = Spacing.md),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight
        )
        if (days.isEmpty()) {
            Text(
                text = emptyMessage,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.md),
                style = CustomTypography.rowBody,
                color = TextSecondaryLight
            )
        }
        days.forEach { day ->
            Column(modifier = Modifier.padding(horizontal = Spacing.md)) {
                SectionHeader(text = day.day, horizontalPadding = Spacing.md)
                AttendanceCard {
                    day.gates.forEachIndexed { index, gate ->
                        if (index > 0) InsetDivider(start = Spacing.md, end = Spacing.md)
                        ScheduleRow(title = gate.label, caption = gate.window, value = gate.time)
                    }
                    day.periodic?.let {
                        InsetDivider(start = Spacing.md, end = Spacing.md)
                        ScheduleRow(title = "Kehadiran berkala", caption = null, value = it)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleRow(title: String, caption: String?, value: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(title, value, caption).joinToString(", ")
            }
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)) {
            Text(text = title, style = CustomTypography.rowBody, color = TextPrimaryLight)
            caption?.let { Text(text = it, style = CustomTypography.rowCaption, color = TextSecondaryLight) }
        }
        value?.let { Text(text = it, style = CustomTypography.rowBody, color = TextSecondaryLight) }
    }
}
