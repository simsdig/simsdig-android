package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.TrackLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendanceRecap
import com.android.feature.attendance.ui.history.outcomeColor

// ============================================================================
// REKAP BULAN — the question the screen never used to answer.
//
// GET /attendance/me/recap and its use case have existed, wired into DI, unused
// by any ViewModel. The history page showed a raw paginated list, so "how am I
// doing this month" took counting by hand. This is that answer, and it's the same
// component in both places it's asked.
//
// Form: a hero figure plus a stacked meter — magnitude of a whole made of parts,
// not a chart. Colours come from the reserved status palette (hadir / izin /
// menunggu / alpa), never a categorical ramp, and every segment is named in the
// legend beneath it, so identity is never carried by colour alone.
//
// `late` is deliberately NOT a segment. A late day is still a present day, so
// stacking it would double-count the month; it reads as its own line instead.
// ============================================================================

@Composable
fun MonthRecapCard(
    recap: AttendanceRecap?,
    monthLabel: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "REKAP KEHADIRAN",
                fontFamily = CustomFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = TextSecondaryLight
            )
            Text(
                text = monthLabel,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryLight.copy(alpha = 0.8f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BackgroundPaperLight)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            if (recap == null || recap.total <= 0) {
                Text(
                    text = "Belum ada catatan kehadiran untuk periode ini.",
                    fontFamily = CustomFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight
                )
                return@Column
            }

            // One segment per status (KB SG-A-12 rules 24 and 70) — Izin, Sakit, Cuti, Dinas Luar and
            // Dispensasi used to share a single "Izin" slice, which could not tell a sick day from a
            // day on duty. Belum Presensi goes last: it is the part of the month still running.
            val segments = RECAP_ORDER
                .map { outcome -> RecapSegment(outcome.label, recap.count(outcome), outcome.outcomeColor()) }
                .filter { it.count > 0 }

            // Hadir alone, as the monthly recap defines attendance (rule 91): Dinas Luar is its own
            // segment beside it, not a share of this number.
            HeroFigure(present = recap.count(AttendanceOutcome.PRESENT), total = recap.total)

            Spacer(Modifier.height(14.dp))
            StackedMeter(segments = segments, total = recap.total)
            Spacer(Modifier.height(12.dp))

            Legend(segments = segments)

            if (recap.late > 0) {
                Spacer(Modifier.height(10.dp))
                LateLine(count = recap.late)
            }
        }
    }
}

private data class RecapSegment(val label: String, val count: Int, val color: Color)

private val RECAP_ORDER = listOf(
    AttendanceOutcome.PRESENT,
    AttendanceOutcome.OFFICIAL_DUTY,
    AttendanceOutcome.DISPENSATION,
    AttendanceOutcome.LEAVE,
    AttendanceOutcome.EXCUSED,
    AttendanceOutcome.SICK,
    AttendanceOutcome.ABSENT,
    AttendanceOutcome.PENDING
)

/**
 * The headline. One figure, big, with its denominator spelled out beside it rather than left implicit
 * — "92%" alone invites the reader to guess what it's 92% of.
 */
@Composable
private fun HeroFigure(present: Int, total: Int) {
    val percent = if (total > 0) (present * 100f / total).toInt() else 0

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$percent",
            fontFamily = CustomFontFamily,
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.5).sp,
            color = TextPrimaryLight,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Text(
            text = "%",
            fontFamily = CustomFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondaryLight,
            modifier = Modifier.padding(bottom = 5.dp, start = 1.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "hadir\n$present dari $total hari",
            fontFamily = CustomFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            lineHeight = 15.sp,
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

/**
 * The month as one bar. A 2dp surface gap between segments keeps adjacent status colours from reading
 * as a blend, and the ends are rounded so the bar has a shape of its own against the track.
 */
@Composable
private fun StackedMeter(segments: List<RecapSegment>, total: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(TrackLight),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        segments.forEach { segment ->
            Box(
                modifier = Modifier
                    .weight(segment.count.toFloat() / total)
                    .height(9.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(segment.color)
            )
        }
        // Whatever the outcomes haven't accounted for stays as visible track rather than being
        // silently absorbed into the last segment.
        val counted = segments.sumOf { it.count }
        if (counted < total) {
            Box(modifier = Modifier.weight((total - counted).toFloat() / total))
        }
    }
}

@Composable
private fun Legend(segments: List<RecapSegment>) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        segments.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { segment ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(segment.color)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${segment.count} ${segment.label.lowercase()}",
                            fontFamily = CustomFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            // Text keeps its ink token — the dot beside it carries the identity.
                            color = TextSecondaryLight,
                            maxLines = 1
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Lateness is an attribute of days already counted as present, so it reads as a note, not a slice. */
@Composable
private fun LateLine(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(WarningDark)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$count di antaranya terlambat",
            fontFamily = CustomFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight
        )
    }
}
