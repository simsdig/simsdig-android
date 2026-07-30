package com.android.feature.attendance.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.android.feature.attendance.ui.DayArcGate
import com.android.feature.attendance.ui.DayArcState
import com.android.feature.attendance.ui.GateStatus
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ============================================================================
// DAY ARC — the drawing half of the Kartu Presensi hero.
//
// A gauge that is open at the bottom, not a closed ring: a school day has a
// beginning and an end, it doesn't cycle. Read left to right, the way the day
// runs.
//
//   track   the whole obligation, from the moment check-in opens to the
//           moment check-out closes
//   fill    the part of it already spent
//   beads   the two gates, each sitting at the time it actually happened
//           (or is scheduled to)
//   marker  now, riding the leading edge of the fill
//
// Geometry is derived from the server's own window times (see DayArcPresenter).
// When those are missing the card drops the arc entirely rather than drawing a
// span built on assumptions.
// ============================================================================

/** 240° of sweep beginning at the lower left, leaving the bottom 120° open. */
private const val START_ANGLE = 150f
private const val TOTAL_SWEEP = 240f

/** Widest the arc is allowed to get, so it stays a card element on a tablet instead of a poster. */
private val MAX_ARC_WIDTH = 264.dp

/**
 * Beads are nudged this far off each end of the arc when drawn.
 *
 * A check-in gate sits near the very start of the span by nature — a 06:30–07:30 window on an
 * 06:30–16:30 day is the first 10% of it — which puts the bead on top of the track's rounded end cap
 * and reads as a smudge rather than a mark. 3.5% is about 8° of a 240° sweep: enough to clear the cap,
 * small enough that the bead still reads as "at the beginning". The position the presenter computed
 * stays untouched, so what the arc *means* is unchanged; only where the ink lands moves.
 */
private const val BEAD_SAFE_MARGIN = 0.035f

@Composable
fun DayArc(
    state: DayArcState,
    /** Beads, and the metric above them, in the state's own tone. */
    accent: Color,
    /**
     * The filled stroke. Usually [accent], but deliberately separable: a whole arc painted in the
     * error red reads as an alarm, and a settled state like a missed window isn't one.
     */
    fillColor: Color,
    trackColor: Color,
    mutedColor: Color,
    /** The card's own surface — beads punch a hole in the track with it so they read as sitting on it. */
    surfaceColor: Color,
    modifier: Modifier = Modifier,
    centre: @Composable () -> Unit
) {
    val reduceMotion = rememberReducedMotion()

    // The arc sweeps up to its real value once on entry. Every later change (the per-second tick,
    // a punch landing) rides the same spec, which is slow enough to read and short enough not to
    // lag behind the clock.
    var appeared by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { appeared = true }
    val progress by animateFloatAsState(
        targetValue = if (appeared) state.progress else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 720, easing = FastOutSlowInEasing),
        label = "day-arc-progress"
    )

    // A single slow breath on the marker while the state is genuinely changing second to second.
    // The only motion on the screen, and it stops the moment the day is settled.
    val pulse = if (state.isLive && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "day-arc-pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "day-arc-pulse-progress"
        ).value
    } else {
        null
    }

    val density = LocalDensity.current
    val strokePx = with(density) { 11.dp.toPx() }
    val beadRadiusPx = with(density) { 8.dp.toPx() }
    val beadRingPx = with(density) { 2.5.dp.toPx() }
    val markerRadiusPx = with(density) { 4.5.dp.toPx() }

    Box(
        modifier = modifier
            // widthIn has to clamp the incoming constraint BEFORE fillMaxWidth pins the width to it —
            // the other order leaves fillMaxWidth's minimum overriding the cap on a wide screen.
            .widthIn(max = MAX_ARC_WIDTH)
            .fillMaxWidth()
            // width : height of a 240° arc's occupied box is 2r : 1.5r.
            .aspectRatio(2f / 1.5f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(2f / 1.5f)) {
            // Beads overhang the stroke, so the inset has to clear the larger of the two.
            val inset = maxOf(strokePx / 2f, beadRadiusPx)
            val radius = min(
                (size.width - inset * 2f) / 2f,
                (size.height - inset * 2f) / 1.5f
            )
            if (radius <= 0f) return@Canvas

            val centreX = size.width / 2f
            val centreY = inset + radius
            val boxTopLeft = Offset(centreX - radius, centreY - radius)
            val boxSize = Size(radius * 2f, radius * 2f)

            drawArc(
                color = trackColor,
                startAngle = START_ANGLE,
                sweepAngle = TOTAL_SWEEP,
                useCenter = false,
                topLeft = boxTopLeft,
                size = boxSize,
                style = Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )

            if (progress > 0f) {
                drawArc(
                    color = fillColor,
                    startAngle = START_ANGLE,
                    sweepAngle = TOTAL_SWEEP * progress,
                    useCenter = false,
                    topLeft = boxTopLeft,
                    size = boxSize,
                    style = Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }

            state.gates.forEach { gate ->
                drawGateBead(
                    gate = gate,
                    centreX = centreX,
                    centreY = centreY,
                    radius = radius,
                    beadRadius = beadRadiusPx,
                    ringWidth = beadRingPx,
                    accent = accent,
                    trackColor = trackColor,
                    mutedColor = mutedColor,
                    surfaceColor = surfaceColor
                )
            }

            if (state.isLive) {
                val markerPoint = pointOnArc(centreX, centreY, radius, progress)
                pulse?.let { phase ->
                    drawCircle(
                        color = accent.copy(alpha = 0.30f * (1f - phase)),
                        radius = markerRadiusPx * (1f + phase * 2.2f),
                        center = markerPoint
                    )
                }
                // A white pip rather than a coloured one: it has to stay legible against the
                // accent-filled arc it sits on top of.
                drawCircle(color = surfaceColor, radius = markerRadiusPx, center = markerPoint)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                // Nudged up: the arc's own visual centre sits above the box centre, because the
                // bottom 120° is open.
                .padding(bottom = 26.dp),
            contentAlignment = Alignment.Center
        ) {
            centre()
        }
    }
}

/**
 * One gate, as a bead on the track. The track is knocked out behind it with the card's own surface
 * colour so the bead reads as threaded onto the arc rather than floating over it.
 */
private fun DrawScope.drawGateBead(
    gate: DayArcGate,
    centreX: Float,
    centreY: Float,
    radius: Float,
    beadRadius: Float,
    ringWidth: Float,
    accent: Color,
    trackColor: Color,
    mutedColor: Color,
    surfaceColor: Color
) {
    val point = pointOnArc(centreX, centreY, radius, gate.position, margin = BEAD_SAFE_MARGIN)

    drawCircle(color = surfaceColor, radius = beadRadius + ringWidth * 0.6f, center = point)

    when (gate.status) {
        // Cleared: solid, the only fully filled mark on the arc.
        GateStatus.PASSED -> drawCircle(color = accent, radius = beadRadius, center = point)

        // Open right now: a hollow bead in the accent, so it reads as the thing being aimed at.
        GateStatus.ACTIVE -> {
            drawCircle(color = surfaceColor, radius = beadRadius, center = point)
            drawCircle(
                color = accent,
                radius = beadRadius - ringWidth / 2f,
                center = point,
                style = Stroke(width = ringWidth)
            )
        }

        // Still ahead: present but quiet, in the track's own colour.
        GateStatus.PENDING -> {
            drawCircle(color = surfaceColor, radius = beadRadius, center = point)
            drawCircle(
                color = trackColor,
                radius = beadRadius - ringWidth / 2f,
                center = point,
                style = Stroke(width = ringWidth)
            )
        }

        // Gone: filled, but in the disabled tone — a closed gate is settled, not pending.
        GateStatus.MISSED -> drawCircle(color = mutedColor, radius = beadRadius, center = point)
    }
}

/**
 * Maps a 0f..1f position along the span onto a point on the arc. [margin] holds a mark clear of the
 * track's rounded end caps — see [BEAD_SAFE_MARGIN].
 */
private fun pointOnArc(
    centreX: Float,
    centreY: Float,
    radius: Float,
    position: Float,
    margin: Float = 0f
): Offset {
    val degrees = START_ANGLE + TOTAL_SWEEP * position.coerceIn(margin, 1f - margin)
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(
        x = centreX + radius * cos(radians).toFloat(),
        y = centreY + radius * sin(radians).toFloat()
    )
}
