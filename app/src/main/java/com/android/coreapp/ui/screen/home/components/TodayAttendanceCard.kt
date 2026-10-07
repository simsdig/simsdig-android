package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Info16
import com.android.core.designsystem.theme.Neutral16
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.shadowLightXs
import com.android.coreapp.R
import com.android.coreapp.ui.components.shimmerEffect
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.badge
import com.android.feature.jadwal.domain.model.ScheduleEntry
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.android.feature.attendance.R as AttendanceR

/**
 * Beranda "Card / Hari ini" (Figma 268:47): today's attendance and agenda in one card, replacing the
 * old pair of square Presensi and Jadwal widgets.
 *
 * Top to bottom: today's date with the day's status chip; the Masuk and Pulang stamps ("—" until
 * stamped); a full-width button that opens the Presensi screen, naming the gate on offer or, after a
 * Masuk, the departure still to open ("Presensi masuk" / "Presensi pulang"), else the neutral
 * "Presensi", with the window it opens in underneath;
 * a divider; and the "Agenda hari ini" row, which opens Jadwal and says what today holds: the period
 * on now or next, or today's holiday in place of the lessons, and today's Kegiatan (see [todayAgenda]).
 *
 * The attendance part reads today's active [AttendanceSlot] from GET /attendance/me/config — the
 * same bootstrap the Presensi screen uses, so the card never re-derives the attendance rules — and
 * shows only while [showAttendance] (the user owes attendance: the literal submit:attendance). The
 * agenda row is ungated, as GET /api/schedules is.
 *
 * [queuedCheckIn] and [queuedCheckOut] say a punch for today is waiting in the offline queue, so the
 * button moves past it as the Presensi screen does, rather than offering the same punch again.
 *
 * [timeZone] is the school's own zone, also from the config. The window times are wall-clock, so
 * the date, the stamps and the late check are all read in that zone, never the phone's.
 *
 * [now] is the school zone's date and minute of day (see [rememberSchoolNow]); the card reads its
 * own when the caller passes none.
 */
@Composable
fun TodayAttendanceCard(
    attendance: AttendanceSlot?,
    timeZone: String?,
    isAttendanceLoading: Boolean,
    showAttendance: Boolean,
    agenda: AgendaDetail,
    onAttendanceClick: () -> Unit,
    onAgendaClick: () -> Unit,
    modifier: Modifier = Modifier,
    queuedCheckIn: Boolean = false,
    queuedCheckOut: Boolean = false,
    /** The school zone's date and minute of day; a fixed one in previews. */
    now: Pair<LocalDate, Int>? = null
) {
    val zoneId = remember(timeZone) { schoolZone(timeZone) }
    val today = (now ?: rememberSchoolNow(zoneId)).first
    val cardShape = RoundedCornerShape(BorderRadius.xl)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadowLightXs(cardShape)
            .clip(cardShape)
            .background(BackgroundPaperLight)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        val status = if (showAttendance) dayStatus(attendance, zoneId) else null
        DateRow(date = todayDateLabel(today), status = status)

        if (showAttendance) {
            StampRow(
                attendance = attendance,
                zoneId = zoneId,
                isLoading = isAttendanceLoading && attendance == null
            )
            AttendanceAction(
                action = todayAction(attendance, queuedCheckIn, queuedCheckOut),
                onClick = onAttendanceClick
            )
            HorizontalDivider(thickness = 1.dp, color = DividerLight)
        }

        AgendaRow(agenda = agenda, onClick = onAgendaClick)
    }
}

// ---- Rows --------------------------------------------------------------------------------

/**
 * The date on the left and the status chip on the right. When a large font leaves no room for both
 * on one line the chip drops under the date instead of squeezing it, so the date is never cut short
 * (it wraps rather than ellipsizes when it alone is wider than the card).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateRow(date: String, status: StatusBadgeUi?) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = date,
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondaryLight,
            // The 8dp gap to the chip when the two share a line.
            modifier = Modifier.padding(end = Spacing.xs)
        )
        if (status != null) StatusChip(status)
    }
}

/**
 * Figma "Chip / Status": the status colour as a 16 % tint behind a 6dp dot of the full colour, the
 * label in text/primary so it reads on the tint in light and dark alike. Read-only, never a button.
 */
@Composable
private fun StatusChip(status: StatusBadgeUi) {
    val (tint, dot) = statusColors(status.tone)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(tint)
            .padding(start = Spacing.xs, end = 10.dp, top = Spacing.xxs, bottom = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimaryLight,
            maxLines = 1
        )
    }
}

@Composable
private fun statusColors(tone: StatusTone): Pair<Color, Color> = when (tone) {
    StatusTone.SUCCESS -> Success16 to Success
    StatusTone.WARNING -> Warning16 to Warning
    StatusTone.ERROR -> Error16 to Error
    StatusTone.INFO -> Info16 to Info
    StatusTone.NEUTRAL -> Neutral16 to TextSecondaryLight
}

/**
 * Figma "Row / Catatan tap": the Masuk and Pulang tiles side by side. A schedule that needs no
 * departure ([AttendanceSlot.requiresCheckOut] false) has no Pulang tile, as the Presensi screen's
 * timeline has no Pulang row; Masuk keeps its half so the row does not reflow.
 */
@Composable
private fun StampRow(attendance: AttendanceSlot?, zoneId: ZoneId, isLoading: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        StampTile(
            icon = R.drawable.ic_ph_sign_in,
            label = "Masuk",
            time = stampLabel(attendance?.checkInAt, zoneId),
            isLoading = isLoading,
            modifier = Modifier.weight(1f)
        )
        if (attendance?.requiresCheckOut != false) {
            StampTile(
                icon = R.drawable.ic_ph_sign_out,
                label = "Pulang",
                time = stampLabel(attendance?.checkOutAt, zoneId),
                isLoading = isLoading,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StampTile(
    icon: Int,
    label: String,
    time: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryLight
            )
        }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .padding(vertical = Spacing.xxs)
                    .width(56.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(BorderRadius.xs))
                    .shimmerEffect()
            )
        } else {
            Text(
                text = time,
                style = CustomTypography.numberMedium,
                color = TextPrimaryLight,
                maxLines = 1
            )
        }
    }
}

/** Figma "Col / Aksi": the filled button and the helper line centred under it. */
@Composable
private fun AttendanceAction(action: TodayAction, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        ButtonCustom(
            text = action.label,
            onClick = onClick,
            enabled = action.enabled,
            isFullWidth = true,
            icon = action.arrival?.let { arrival ->
                {
                    Icon(
                        painter = painterResource(if (arrival) R.drawable.ic_ph_sign_in else R.drawable.ic_ph_sign_out),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        )
        action.helper?.let { helper ->
            Text(
                text = helper,
                style = CustomTypography.rowCaption,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Figma "Row / Agenda": the brand-tinted calendar plate, the title over the detail, a caret. The
 * detail is one or two lines: the holiday or the lesson, then today's Kegiatan.
 */
@Composable
private fun AgendaRow(agenda: AgendaDetail, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Primary16),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(AttendanceR.drawable.ic_ph_calendar_dots),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Agenda hari ini",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val lines = when (agenda) {
                AgendaDetail.Loading -> null
                AgendaDetail.Failed -> listOf(AGENDA_FAILED)
                AgendaDetail.Empty -> listOf(AGENDA_EMPTY)
                is AgendaDetail.Lines -> agenda.lines
            }
            if (lines == null) {
                Box(
                    modifier = Modifier
                        .padding(vertical = Spacing.xxs)
                        .fillMaxWidth(0.6f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(BorderRadius.xs))
                        .shimmerEffect()
                )
            } else {
                // A lone line may wrap to two; two lines keep one each, so the Kegiatan is never
                // pushed out of sight by a long lesson or holiday name.
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = CustomTypography.rowBody,
                        color = TextSecondaryLight,
                        maxLines = if (lines.size == 1) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Icon(
            painter = painterResource(AttendanceR.drawable.ic_ph_caret_right),
            contentDescription = null,
            tint = TextDisabledLight,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ---- What the card says, kept free of Compose so it can be tested -----------------------

/** The school's zone, or the phone's when the config has not named one (or named a bad one). */
internal fun schoolZone(timeZone: String?): ZoneId =
    runCatching { ZoneId.of(timeZone.orEmpty()) }.getOrElse { ZoneId.systemDefault() }

/** Today's date and the minute of day (minutes past midnight) on [clock]. */
internal fun schoolNow(clock: Clock): Pair<LocalDate, Int> {
    val time = LocalTime.now(clock)
    return LocalDate.now(clock) to time.hour * 60 + time.minute
}

/**
 * The school zone's date and minute of day, kept current: read again every time the screen resumes
 * and on each minute boundary while it stays resumed. A Beranda left in the background overnight
 * shows the new day's date as soon as it comes back, and the agenda line moves on to the next
 * period without a refresh. Nothing ticks while the screen is not resumed.
 */
@Composable
internal fun rememberSchoolNow(zoneId: ZoneId): Pair<LocalDate, Int> {
    val clock = remember(zoneId) { Clock.system(zoneId) }
    var now by remember(clock) { mutableStateOf(schoolNow(clock)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, clock) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                // An equal pair does not invalidate, so this recomposes once a minute at most.
                now = schoolNow(clock)
                delay(MILLIS_PER_MINUTE - clock.millis() % MILLIS_PER_MINUTE)
            }
        }
    }
    return now
}

private const val MILLIS_PER_MINUTE = 60_000L

private val DATE_LABEL = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))

/** "Kamis, 17 September 2026". */
internal fun todayDateLabel(date: LocalDate): String = DATE_LABEL.format(date)

/** The em dash the design shows while a stamp is missing. */
internal const val EMPTY_STAMP = "—"

private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH.mm")

/** An ISO 8601 instant as "07.05" in [zoneId] — the school's zone — or [EMPTY_STAMP]. */
internal fun stampLabel(instant: String?, zoneId: ZoneId): String =
    instant?.zonedAt(zoneId)?.format(HOUR_MINUTE) ?: EMPTY_STAMP

/**
 * The status chip, or null when there is no attendance slot today to have a status for.
 *
 * The day's outcome comes from the server ([AttendanceSlot.outcome]), "Belum Presensi" while it
 * has none and nothing is stamped. A Hadir day that started late or ended early says so instead —
 * "Terlambat" / "Pulang Cepat", the two Hadir refinements the Figma "Chip / Status" lists — which
 * is where the late colouring of the old widget's clock times went.
 */
internal fun dayStatus(slot: AttendanceSlot?, zoneId: ZoneId): StatusBadgeUi? {
    slot ?: return null
    val outcome = slot.outcome
        ?: if (slot.checkInAt != null) AttendanceOutcome.PRESENT else AttendanceOutcome.PENDING
    if (outcome == AttendanceOutcome.PRESENT) {
        if (checkInTimeState(slot, zoneId) == TimeState.LATE) return StatusBadgeUi("Terlambat", StatusTone.WARNING)
        if (checkOutTimeState(slot, zoneId) == TimeState.LATE) return StatusBadgeUi("Pulang Cepat", StatusTone.WARNING)
    }
    return outcome.badge()
}

/**
 * The card's button: [label], the gate it names ([arrival], which picks the icon; null when it names
 * none — the day is done, the gates have closed, the arrival gate is not open yet, or there is no
 * slot), whether it can be pressed, and the [helper] line under it.
 */
internal data class TodayAction(
    val label: String,
    val arrival: Boolean?,
    val enabled: Boolean,
    val helper: String?
)

/** The button's label while no gate is on offer (iOS `TodayAttendanceCard.ctaLabel`). */
internal const val NEUTRAL_ACTION = "Presensi"

/**
 * Which gate the button offers and whether it is open, from the server's [AttendanceSlot.state] —
 * the same reading the Presensi screen makes of it, never a clock check of its own — and from the
 * offline queue, which knows a punch the server has not seen yet.
 *
 *  - The arrival gate until a check-in is stamped or queued ([queuedCheckIn]), or the server
 *    already offers check-out; the departure gate after.
 *  - Open while the server's state is that gate's: "Presensi masuk" / "Presensi pulang", with
 *    "Dibuka 06.00 – 10.00", plus "Foto wajib" when the schedule requires a photo.
 *  - Not open yet, disabled (pressed it would only bounce) and saying when the gate opens. Once a
 *    Masuk is stamped or queued, the departure is what comes next, so the button already names it:
 *    "Presensi pulang" with "Presensi pulang dibuka 15.00 – 17.00" (Figma 270:4120 "Sudah presensi
 *    masuk"). Before the arrival gate opens, with nothing stamped or queued, it reads the neutral
 *    "Presensi" with "Presensi masuk dibuka 06.00 – 08.00".
 *  - Closed: the neutral "Presensi", disabled, "… sudah ditutup": nothing is left to offer.
 *  - Day done: "Presensi selesai", disabled. Done is the server's DONE, a check-out already stamped
 *    or queued ([queuedCheckOut]) — whatever the state says while the departure window is still
 *    open — or a check-in stamped or queued on a schedule that needs no departure: the same reading
 *    as the Presensi screen's `AttendanceUiState.isDayComplete`, whose server state goes DONE on
 *    such an arrival.
 *
 * With no slot at all (the config is still loading, failed, or sets no schedule today, as on a
 * holiday) the button reads the neutral "Presensi" and keeps opening the Presensi screen, which
 * explains the day. A label naming a gate appears only when that gate is the action on offer or,
 * after a Masuk, the departure that comes next.
 */
internal fun todayAction(
    slot: AttendanceSlot?,
    queuedCheckIn: Boolean = false,
    queuedCheckOut: Boolean = false
): TodayAction {
    slot ?: return TodayAction(NEUTRAL_ACTION, arrival = null, enabled = true, helper = null)
    val checkedIn = slot.checkInAt != null || queuedCheckIn
    val checkedOut = slot.checkOutAt != null || queuedCheckOut
    val dayDone = slot.state == SlotState.DONE || checkedOut || (!slot.requiresCheckOut && checkedIn)
    if (dayDone) {
        return TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null)
    }

    val arrival = !checkedIn && slot.state != SlotState.CHECK_OUT
    val gate = if (arrival) "masuk" else "pulang"
    val window = slot.window
    val range = timeRange(
        if (arrival) window.checkInOpenAt else window.checkOutOpenAt,
        if (arrival) window.checkInCloseAt else window.checkOutCloseAt
    )
    val open = slot.state == if (arrival) SlotState.CHECK_IN else SlotState.CHECK_OUT

    return when {
        open -> TodayAction(
            "Presensi $gate",
            arrival,
            enabled = true,
            helper = listOfNotNull(
                range?.let { "Dibuka $it" },
                "Foto wajib".takeIf { slot.photoPolicy == PhotoPolicy.REQUIRED }
            ).joinToString(" · ").ifEmpty { null }
        )
        slot.state == SlotState.CLOSED ->
            TodayAction(NEUTRAL_ACTION, arrival = null, enabled = false, helper = "Presensi $gate sudah ditutup")
        else -> TodayAction(
            // After a Masuk the departure is the next step, so it is named while it waits; before
            // any arrival the button stays neutral until the check-in gate opens.
            if (arrival) NEUTRAL_ACTION else "Presensi $gate",
            arrival = if (arrival) null else false,
            enabled = false,
            helper = range?.let { "Presensi $gate dibuka $it" }
        )
    }
}

/** "06.00 – 10.00", or null unless both ends are known. */
private fun timeRange(from: String?, to: String?): String? =
    if (!from.isNullOrBlank() && !to.isNullOrBlank()) "${from.dotted()} – ${to.dotted()}" else null

/** The server's "HH:mm" as the design writes a time, "HH.mm". */
private fun String.dotted(): String = trim().replace(':', '.')

/**
 * The lesson line of "Agenda hari ini": the period on now, else the next one, else the day's last —
 * "13.00 – 14.30 · Matematika" — or null on a day with no lessons.
 * [entries] is today's timetable, already in period order; [nowMinutes] is minutes past midnight.
 */
internal fun agendaLine(entries: List<ScheduleEntry>, nowMinutes: Int): String? {
    val entry = nearestEntry(entries, nowMinutes) ?: return null
    val time = timeRange(entry.startTime, entry.endTime)
    return listOfNotNull(time, entry.subjectName.ifBlank { null }).joinToString(" · ").ifEmpty { null }
}

/** The period happening now, else the next upcoming one, else the last one of the day. */
private fun nearestEntry(entries: List<ScheduleEntry>, nowMinutes: Int): ScheduleEntry? {
    entries.firstOrNull { it.isOngoing(nowMinutes) }?.let { return it }
    entries
        .filter { (it.startTime.toMinutesOrNull() ?: Int.MAX_VALUE) > nowMinutes }
        .minByOrNull { it.startTime.toMinutesOrNull() ?: Int.MAX_VALUE }
        ?.let { return it }
    return entries.lastOrNull()
}

private fun ScheduleEntry.isOngoing(nowMinutes: Int): Boolean {
    val start = startTime.toMinutesOrNull() ?: return false
    val end = endTime.toMinutesOrNull() ?: return false
    return nowMinutes in start until end
}

/** Parses a "HH:mm" string into minutes since midnight, or null if blank or unparsable. */
private fun String.toMinutesOrNull(): Int? = clockSecondOfDay()?.div(60)

// ---- Timeliness --------------------------------------------------------------------------

/**
 * How a stamp stands against its window: [ON_TIME], [LATE] (for a check-out: early), [UNKNOWN]
 * when the window doesn't carry the mark to judge against, [NONE] while there is no punch at all.
 */
internal enum class TimeState { NONE, ON_TIME, LATE, UNKNOWN }

/**
 * Late when the arrival landed past the window's `startAt` — not `checkInOpenAt`, which only says
 * when the gate opened — and `lateToleranceMinutes` suppresses the flag without moving the mark.
 * Matches iOS `TodayAttendanceCard.checkInTint`.
 *
 * This is display only: the server still owns the verdict it files on the record.
 */
internal fun checkInTimeState(slot: AttendanceSlot?, zoneId: ZoneId): TimeState {
    val at = slot?.checkInAt?.secondOfDayIn(zoneId) ?: return TimeState.NONE
    val startAt = slot.window.startAt?.clockSecondOfDay() ?: return TimeState.UNKNOWN
    return if (at > startAt + slot.window.lateToleranceMinutes * 60) TimeState.LATE else TimeState.ON_TIME
}

/** Early (LATE) when the person left before the window's `endAt`, allowing for the early-leave tolerance. */
internal fun checkOutTimeState(slot: AttendanceSlot?, zoneId: ZoneId): TimeState {
    val at = slot?.checkOutAt?.secondOfDayIn(zoneId) ?: return TimeState.NONE
    val endAt = slot.window.endAt?.clockSecondOfDay() ?: return TimeState.UNKNOWN
    return if (at < endAt - slot.window.earlyLeaveToleranceMinutes * 60) TimeState.LATE else TimeState.ON_TIME
}

/** The same instant as seconds past midnight in [zoneId], so it can be measured against a window. */
private fun String.secondOfDayIn(zoneId: ZoneId): Int? =
    zonedAt(zoneId)?.toLocalTime()?.toSecondOfDay()

/** Tolerates both an explicit offset ("…+07:00") and a plain "…Z" instant. */
private fun String.zonedAt(zoneId: ZoneId) = runCatching {
    OffsetDateTime.parse(this).atZoneSameInstant(zoneId)
}.recoverCatching {
    Instant.parse(this).atZone(zoneId)
}.getOrNull()

/** Parses the server's wall-clock "HH:mm" times. Null on anything unexpected, never a guess. */
private fun String.clockSecondOfDay(): Int? {
    val parts = split(':')
    if (parts.size < 2) return null
    val hour = parts[0].trim().toIntOrNull() ?: return null
    val minute = parts[1].trim().toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 3600 + minute * 60
}
