package com.android.feature.qrscan.ui.scanner

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.AdaptivePreviews

/**
 * The dark scrim with a clear window in the middle, corner brackets, and a sweeping line while the
 * camera is live.
 *
 * The window is decoration, not a constraint: decoding runs on the whole frame, so a code read
 * slightly outside the brackets still counts. It exists to tell a student where to aim.
 *
 * Its size comes off the *shorter* side of whatever it is drawn into and is then capped at
 * [WINDOW_MAX], so it is already right at any window shape: 297dp on a phone in portrait, 300dp on
 * a tablet either way up, and a square either way — it never becomes a letterbox slot on a landscape
 * tablet, and never grows past what a hand-held code fills.
 */
@Composable
internal fun ScannerViewfinder(
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "viewfinder")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweep",
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            // The clear window is punched out of the scrim, which needs its own layer to composite.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val window = viewfinderRect(size)

        drawRect(color = Color.Black.copy(alpha = SCRIM_ALPHA))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = window.topLeft,
            size = window.size,
            cornerRadius = CornerRadius(WINDOW_CORNER.toPx()),
            blendMode = BlendMode.Clear,
        )

        drawCornerBrackets(window)

        if (isActive) drawSweepLine(window, sweep)
    }
}

/** A centred square, a little above the middle so the hint below it has room. */
private fun DrawScope.viewfinderRect(canvas: Size): Rect {
    val side = (minOf(canvas.width, canvas.height) * WINDOW_FRACTION)
        .coerceAtMost(WINDOW_MAX.toPx())
    val left = (canvas.width - side) / 2f
    val top = (canvas.height - side) / 2f - canvas.height * WINDOW_RISE
    return Rect(offset = Offset(left, top), size = Size(side, side))
}

private fun DrawScope.drawCornerBrackets(window: Rect) {
    val arm = BRACKET_ARM.toPx()
    val stroke = Stroke(width = BRACKET_STROKE.toPx(), cap = StrokeCap.Round)
    val color = Color.White

    fun line(from: Offset, to: Offset) =
        drawLine(color = color, start = from, end = to, strokeWidth = stroke.width, cap = stroke.cap)

    // Top-left
    line(Offset(window.left, window.top + arm), Offset(window.left, window.top))
    line(Offset(window.left, window.top), Offset(window.left + arm, window.top))
    // Top-right
    line(Offset(window.right - arm, window.top), Offset(window.right, window.top))
    line(Offset(window.right, window.top), Offset(window.right, window.top + arm))
    // Bottom-right
    line(Offset(window.right, window.bottom - arm), Offset(window.right, window.bottom))
    line(Offset(window.right, window.bottom), Offset(window.right - arm, window.bottom))
    // Bottom-left
    line(Offset(window.left + arm, window.bottom), Offset(window.left, window.bottom))
    line(Offset(window.left, window.bottom), Offset(window.left, window.bottom - arm))
}

private fun DrawScope.drawSweepLine(window: Rect, progress: Float) {
    val inset = BRACKET_STROKE.toPx()
    val y = window.top + inset + (window.height - inset * 2) * progress

    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent),
            startX = window.left,
            endX = window.right,
        ),
        start = Offset(window.left, y),
        end = Offset(window.right, y),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private const val SCRIM_ALPHA = 0.62f
private const val WINDOW_FRACTION = 0.72f
private const val WINDOW_RISE = 0.06f
private val WINDOW_MAX: Dp = 300.dp
private val WINDOW_CORNER: Dp = 24.dp
private val BRACKET_ARM: Dp = 30.dp
private val BRACKET_STROKE: Dp = 4.dp

// === Previews ===

/**
 * The aim window at all three window widths (see [AdaptivePreviews]) — the one part of the scanner
 * a preview can render, since the camera feed underneath it needs a device. Drawn over black, which
 * is what the screen shows before the first frame arrives.
 */
@AdaptivePreviews
@Composable
private fun ScannerViewfinderPreview() {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        ScannerViewfinder(isActive = true)
    }
}
