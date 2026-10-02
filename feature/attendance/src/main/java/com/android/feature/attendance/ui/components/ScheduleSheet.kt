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
import com.android.feature.attendance.domain.model.SlotWindow
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** One gate of a schedule: when it is due and when its window runs. */
data class ScheduleGateUi(val label: String, val window: String?, val time: String?)

/** One day of the Figma "Schedule sheet". */
data class ScheduleDayUi(
    val day: String,
    val gates: List<ScheduleGateUi>,
    /** "Setiap 30 menit", or null when the schedule asks for no periodic tap. */
    val periodic: String?
)

/**
 * The schedule sheet's days, from what `/me/config` sends: today's schedules only — the contract has
 * no week in it. A day with two shifts shows as two blocks under the same name.
 */
internal fun scheduleDays(day: DayOfWeek, schedules: List<AttendanceSchedule>, fallback: SlotWindow?): List<ScheduleDayUi> {
    val windows = schedules.map { it.window }.ifEmpty { listOfNotNull(fallback) }
    val name = day.getDisplayName(TextStyle.FULL, Locale("id", "ID"))
    return windows.map { window ->
        ScheduleDayUi(
            day = name,
            gates = listOf(
                ScheduleGateUi("Masuk", range(window.checkInOpenAt, window.checkInCloseAt), window.startAt?.dotted()),
                ScheduleGateUi("Pulang", range(window.checkOutOpenAt, window.checkOutCloseAt), window.endAt?.dotted())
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
internal fun ScheduleSheet(days: List<ScheduleDayUi>, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundBodySolid,
        dragHandle = { SheetDragHandle() }
    ) {
        ScheduleSheetContent(days)
    }
}

@Composable
internal fun ScheduleSheetContent(days: List<ScheduleDayUi>) {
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
                text = "Tidak ada jadwal presensi hari ini.",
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
