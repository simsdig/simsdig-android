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

@Stable
internal class ScannerZoomState {

    var ratio by mutableFloatStateOf(1f)
        private set

    private var minRatio by mutableFloatStateOf(1f)
    private var maxRatio by mutableFloatStateOf(1f)

    val steps: List<Float>
        get() = buildList {
            if (minRatio < WIDE_THRESHOLD) add(minRatio)
            PRESETS.filterTo(this) { it in minRatio..maxRatio }
        }

    val canZoom: Boolean get() = steps.size > 1

    fun onRangeChanged(min: Float, max: Float) {
        minRatio = min
        maxRatio = max.coerceAtMost(MAX_USEFUL)
        ratio = ratio.coerceIn(minRatio, maxRatio)
    }

    fun scaleBy(factor: Float) = zoomTo(ratio * factor)

    fun zoomTo(value: Float) {
        ratio = value.coerceIn(minRatio, maxRatio)
    }
}

@Composable
internal fun rememberScannerZoomState(): ScannerZoomState = remember { ScannerZoomState() }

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

// Not String.format: its decimal separator follows the locale, zoom must render `1.7x`.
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
