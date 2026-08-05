package com.android.feature.qrscan.ui.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import kotlin.math.roundToInt

/**
 * How far the scanner is zoomed in, and how far this camera is willing to go.
 *
 * Zoom is a decoding aid here rather than a photographic one: the crop happens on the sensor, so
 * the analyser gets the magnified frame too — which is the whole point when the code is on a
 * projector across the hall and its modules are a couple of pixels wide.
 */
@Stable
internal class ScannerZoomState {

    var ratio by mutableFloatStateOf(1f)
        private set

    private var minRatio by mutableFloatStateOf(1f)
    private var maxRatio by mutableFloatStateOf(1f)

    /**
     * The ratios offered as taps, widest first. Derived from what the camera reports instead of a
     * fixed list, so a phone that stops at 3x never advertises a 4x that would silently clamp.
     */
    val steps: List<Float>
        get() = buildList {
            if (minRatio < WIDE_THRESHOLD) add(minRatio)
            PRESETS.filterTo(this) { it in minRatio..maxRatio }
        }

    /** A camera with a single usable ratio gets no controls at all rather than a dead row. */
    val canZoom: Boolean get() = steps.size > 1

    /** Called once the camera is bound; the current ratio is pulled back into the new range. */
    fun onRangeChanged(min: Float, max: Float) {
        minRatio = min
        // Phones advertise 30x and worse through digital upscaling. Past ~8x the image is mush and
        // nothing decodes, so the extra range would only give the user somewhere useless to go.
        maxRatio = max.coerceAtMost(MAX_USEFUL)
        ratio = ratio.coerceIn(minRatio, maxRatio)
    }

    /** Pinch reports a multiplier, so zoom compounds the way the fingers actually moved. */
    fun scaleBy(factor: Float) = zoomTo(ratio * factor)

    fun zoomTo(value: Float) {
        ratio = value.coerceIn(minRatio, maxRatio)
    }
}

@Composable
internal fun rememberScannerZoomState(): ScannerZoomState = remember { ScannerZoomState() }

/**
 * The preset ratios as tap targets, for the hand that is holding a phone one-handed and cannot
 * pinch. The active chip carries the live ratio, so a pinch to 1.7x reads as `1.7x` instead of
 * snapping its label back to the preset underneath it.
 */
@Composable
internal fun ScannerZoomChips(
    zoom: ScannerZoomState,
    modifier: Modifier = Modifier,
) {
    val steps = zoom.steps
    if (steps.size < 2) return

    val active = steps.lastOrNull { it <= zoom.ratio + STEP_TOLERANCE } ?: steps.first()

    Row(
        modifier = modifier
            .background(color = Color.Black.copy(alpha = 0.4f), shape = CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEach { step ->
            val isActive = step == active
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (isActive) Color.White.copy(alpha = 0.22f) else Color.Transparent
                    )
                    .clickable(
                        onClickLabel = "Perbesar ${formatZoom(step)}",
                        onClick = { zoom.zoomTo(step) },
                    )
                    .height(34.dp)
                    .widthIn(min = 46.dp)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatZoom(if (isActive) zoom.ratio else step),
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.7f),
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * `1x`, `1.7x`, `0.6x`. Built by hand rather than through `String.format`, whose decimal separator
 * follows the device locale — camera zoom is read with a dot everywhere, including on an Indonesian
 * phone that would otherwise render `1,7x`.
 */
private fun formatZoom(ratio: Float): String {
    val tenths = (ratio * 10f).roundToInt()
    val whole = tenths / 10
    val rest = tenths % 10
    return if (rest == 0) "${whole}x" else "$whole.${rest}x"
}

private val PRESETS = listOf(1f, 2f, 4f)
private const val MAX_USEFUL = 8f
private const val WIDE_THRESHOLD = 0.95f
private const val STEP_TOLERANCE = 0.05f
