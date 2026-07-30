package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.TrackLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.ArcTone
import com.android.feature.attendance.ui.AttendanceUiState
import com.android.feature.attendance.ui.DayArcGate
import com.android.feature.attendance.ui.DayArcPresenter
import com.android.feature.attendance.ui.DayArcState
import com.android.feature.attendance.ui.LocationFetchState

// ============================================================================
// KARTU PRESENSI — the day arc, its two gates, and one line of location truth.
//
// This card is the whole status story. It replaced four widgets that each told
// part of it and sometimes disagreed: a presence dot with its own label, a
// separate countdown row, a location accuracy line, and a CTA whose text
// doubled as a status message. There is exactly one headline on this screen now,
// and it lives in the middle of the arc.
// ============================================================================

@Composable
fun DayArcCard(
    uiState: AttendanceUiState,
    onRetryLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val arc = DayArcPresenter.derive(uiState)
    val accent = arc.tone.accentColor()
    val arcFill = arc.tone.fillColor()
    val surface = BackgroundPaperLight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(surface)
    ) {
        CardHeader(
            slotLabel = uiState.activeSlot?.label?.takeIf { it.isNotBlank() } ?: "Presensi hari ini",
            date = uiState.currentDate
        )

        if (arc.hasSpan) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                DayArc(
                    state = arc,
                    accent = accent,
                    fillColor = arcFill,
                    trackColor = TrackLight,
                    mutedColor = TextDisabledLight,
                    surfaceColor = surface
                ) {
                    ArcCentre(arc = arc, accent = accent)
                }
            }
        } else {
            // No usable window times came back, so there is no span to draw. The same words and the
            // same number, without a geometry that would be inventing its own scale.
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                ArcCentre(arc = arc, accent = accent)
            }
        }

        GateLegend(
            gates = arc.gates,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(1.dp)
                .background(DividerLight)
        )

        LocationStrip(uiState = uiState, onRetry = onRetryLocation)
    }
}

@Composable
private fun CardHeader(slotLabel: String, date: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = slotLabel,
            modifier = Modifier.weight(1f, fill = false),
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = date.uppercase(),
            fontFamily = CustomFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = TextSecondaryLight.copy(alpha = 0.7f),
            maxLines = 1
        )
    }
}

/**
 * What sits inside the arc: the state in words, then the one number that matters, then what that
 * number measures. State first — a reader needs to know where they stand before they can use a
 * figure.
 */
@Composable
private fun ArcCentre(arc: DayArcState, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = arc.headline,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp,
            maxLines = 2
        )
        if (arc.metric != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = arc.metric,
                fontFamily = CustomFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                color = accent,
                // Tabular figures so a ticking countdown doesn't shuffle its own width.
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
            if (arc.metricCaption != null) {
                Text(
                    text = arc.metricCaption,
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * The two gates in words, positioned to match the arc above: the earlier gate on the left, the later
 * one on the right. No status dots here — the beads on the arc already carry that, and repeating
 * them would be the third place on one card saying the same thing.
 */
@Composable
private fun GateLegend(gates: List<DayArcGate>, modifier: Modifier = Modifier) {
    if (gates.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (gates.size > 1) Arrangement.SpaceBetween else Arrangement.Start
    ) {
        gates.forEachIndexed { index, gate ->
            val alignToEnd = gates.size > 1 && index == gates.lastIndex
            Column(
                horizontalAlignment = if (alignToEnd) Alignment.End else Alignment.Start
            ) {
                Text(
                    text = gate.label.uppercase(),
                    fontFamily = CustomFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = TextSecondaryLight.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = gate.stampedAt ?: "--:--",
                    fontFamily = CustomFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (gate.stampedAt != null) TextPrimaryLight else TextDisabledLight,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                if (gate.window != null) {
                    Text(
                        text = gate.window,
                        fontFamily = CustomFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight.copy(alpha = 0.75f),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

/**
 * One line of location truth at the foot of the card. The only place accuracy, zone status and
 * location failure are reported — and the only tappable retry, so a failed fix is fixable from
 * where it's reported.
 */
@Composable
private fun LocationStrip(
    uiState: AttendanceUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRetryable = uiState.locationState == LocationFetchState.Error || uiState.isMockLocationDetected

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isRetryable) Modifier.clickable { onRetry() } else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            uiState.isMockLocationDetected -> {
                StripIcon(R.drawable.ic_warning_24, Error)
                StripLabel("Lokasi palsu terdeteksi", Error, weight = FontWeight.SemiBold)
                StripTrailing("Coba lagi", Error)
            }

            uiState.locationState == LocationFetchState.Error -> {
                StripIcon(R.drawable.ic_refresh_24, Error)
                StripLabel(
                    uiState.locationErrorMessage ?: "Lokasi belum bisa dibaca",
                    Error,
                    weight = FontWeight.SemiBold
                )
                StripTrailing("Coba lagi", Error)
            }

            uiState.locationState != LocationFetchState.Success -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = TextSecondaryLight
                )
                Spacer(Modifier.width(8.dp))
                StripLabel("Menentukan lokasi…", TextSecondaryLight)
            }

            uiState.isUserInsideZone -> {
                StripIcon(R.drawable.ic_check_circle_24, Success)
                StripLabel("Di dalam area sekolah", TextPrimaryLight)
                uiState.accuracy?.let { StripTrailing("±${it.toInt()} m", TextSecondaryLight) }
            }

            else -> {
                // Outside the zone isn't a failure for a teacher or staff member on dinas luar, so
                // the tone follows the role rather than always reading as a problem.
                val tone = if (uiState.role.outsideZoneIsRoutine) Info else WarningDark
                StripIcon(R.drawable.ic_location_24, tone)
                StripLabel("Di luar area sekolah", tone, weight = FontWeight.SemiBold)
                uiState.accuracy?.let { StripTrailing("±${it.toInt()} m", TextSecondaryLight) }
            }
        }
    }
}

@Composable
private fun StripIcon(resId: Int, tint: Color) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(15.dp)
    )
    Spacer(Modifier.width(8.dp))
}

@Composable
private fun RowScope.StripLabel(
    text: String,
    color: Color,
    weight: FontWeight = FontWeight.Medium
) {
    Text(
        text = text,
        modifier = Modifier.weight(1f),
        fontFamily = CustomFontFamily,
        fontSize = 12.5.sp,
        fontWeight = weight,
        color = color,
        maxLines = 2
    )
}

@Composable
private fun StripTrailing(text: String, color: Color) {
    Spacer(Modifier.width(8.dp))
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        style = TextStyle(fontFeatureSettings = "tnum"),
        maxLines = 1
    )
}

/**
 * Semantic tone to a real token. Warning resolves to [WarningDark] rather than the palette's
 * Warning500: that yellow is bright enough to work as a small icon accent but sits at roughly 1.5:1
 * against a light surface, which is unreadable as a 34sp figure.
 */
@Composable
private fun ArcTone.accentColor(): Color = when (this) {
    ArcTone.SUCCESS -> Success
    ArcTone.WARNING -> WarningDark
    ArcTone.ERROR -> Error
    ArcTone.INFO -> Info
    ArcTone.NEUTRAL -> TextSecondaryLight
}

/**
 * What the filled part of the arc is painted with — not always the accent.
 *
 * Two deliberate departures, both found by looking at the thing rather than reasoning about it:
 *
 *  - ERROR: a full arc in the error red turns a settled fact ("the window closed without you") into a
 *    fire alarm covering the whole card. The stroke drops to the disabled tone and the headline, the
 *    metric and the beads keep the red, which is where the verdict belongs.
 *  - NEUTRAL: [TextSecondaryLight] is body-text dark, and an 11dp stroke of it outweighs every other
 *    element on the card for a state that is explicitly uneventful. A step lighter settles it down
 *    while staying clearly ahead of the track.
 */
@Composable
private fun ArcTone.fillColor(): Color = when (this) {
    ArcTone.ERROR -> TextDisabledLight
    ArcTone.NEUTRAL -> TextDisabledLight
    else -> accentColor()
}
