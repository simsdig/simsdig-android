package com.android.coreapp.ui.screen.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error

/**
 * Label is measured first and its height is the diameter, so one digit stays a circle at any font scale.
 * The label has its own TextStyle: an inherited lineHeight made the badge 26dp (SG-60). Font scale is capped so it never covers the 22dp bell.
 */
@Composable
fun NotificationCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    minSize: Dp = 14.dp,
    fontSize: TextUnit = 9.sp,
    maxFontScale: Float = 1.3f,
    containerColor: Color = Error,
    contentColor: Color = Color.White,
) {
    if (count <= 0) return

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .then(CircleBadgeLayout(minSize)),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val labelDensity = Density(density.density, minOf(density.fontScale, maxFontScale))
        CompositionLocalProvider(LocalDensity provides labelDensity) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                style = TextStyle(
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = contentColor,
                ),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 3.dp),
            )
        }
    }
}

/** A class, not Modifier.layout: an intrinsic query runs layout against a placeholder as tall as the asked height, and the badge reported screen width (SG-102). */
private data class CircleBadgeLayout(private val minSize: Dp) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // Measure unbounded from below: a parent's minimum must not be mistaken for the text size.
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val diameter = maxOf(minSize.roundToPx(), placeable.height)
        val width = maxOf(diameter, placeable.width)
        return layout(width, diameter) {
            placeable.place(
                x = (width - placeable.width) / 2,
                y = (diameter - placeable.height) / 2,
            )
        }
    }

    private fun IntrinsicMeasureScope.diameter(measurable: IntrinsicMeasurable): Int =
        maxOf(minSize.roundToPx(), measurable.maxIntrinsicHeight(Constraints.Infinity))

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        maxOf(diameter(measurable), measurable.minIntrinsicWidth(Constraints.Infinity))

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        maxOf(diameter(measurable), measurable.maxIntrinsicWidth(Constraints.Infinity))

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        diameter(measurable)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        diameter(measurable)
}

@Composable
private fun BadgeRow() {
    Row(
        modifier = Modifier.padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NotificationCountBadge(count = 3)
        NotificationCountBadge(count = 12)
        NotificationCountBadge(count = 128)
        NotificationCountBadge(count = 3, minSize = 16.dp, fontSize = 10.sp)
        NotificationCountBadge(count = 128, minSize = 16.dp, fontSize = 10.sp)
    }
}

@Preview(name = "Lencana notifikasi", showBackground = true)
@Composable
private fun NotificationCountBadgePreview() {
    CoreAppTheme {
        BadgeRow()
    }
}

@Preview(name = "Lencana notifikasi — font terbesar", showBackground = true, fontScale = 2f)
@Composable
private fun NotificationCountBadgeLargeFontPreview() {
    CoreAppTheme {
        BadgeRow()
    }
}
