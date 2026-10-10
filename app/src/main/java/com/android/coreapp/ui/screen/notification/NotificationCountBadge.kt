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
 * The red unread-count lozenge, wherever an unread count is shown: the bell on the header, the
 * "Notifikasi" list header, and — later — a full Notifikasi screen. One composable so the label
 * rule and the shape cannot drift apart between them.
 *
 * The shape is built, not arithmetic that happens to agree. [CircleShape] is a 50% rounded corner,
 * so it only draws a circle while the box is square; the earlier hand-rolled badges set a minimum
 * size and horizontal padding and hoped the two sides would match. They matched at one font scale
 * and drew an ellipse on a device with the system font enlarged, because the text line height grew
 * past the floor while the width did not.
 *
 * Here the label is measured first, the height is taken as the diameter, and the width can only
 * ever be that same diameter or wider. A single digit is a true circle at any font scale; "12" and
 * "99+" widen into a pill whose height is still that diameter, which is what a count badge should
 * do — the round ends stay round.
 *
 * That rule is only as honest as the label's height, so the label carries a [TextStyle] of its own
 * instead of a few overrides on the ambient one. Setting only `fontSize` left `lineHeight` to come
 * from [androidx.compose.material3.LocalTextStyle] — 26sp under CoreAppTheme, from `bodyLarge` on
 * the header and `titleLarge` inside a top app bar — and the line height, not the font, decided how
 * tall the text measured: the badge that read as 16dp in the code was 26dp on the screen, 52dp with
 * the system font at 2×, and covered the bell it was meant to mark (SG-60).
 *
 * The label follows the system font size only up to [maxFontScale]. The bell it sits on is a fixed
 * 22dp icon, so a label that kept growing reached the icon's own size at the largest font (22.5dp at
 * 2×) and covered it again. Past the cap the digit is still bold, white on red and larger than at
 * the default scale, which is as much as a one- or two-character marker needs.
 *
 * Nothing is drawn for a count of zero: a dot that is always lit stops meaning anything.
 *
 * Deliberately free of anything about where it sits — the white separating ring the bell needs
 * belongs to the bell, not in here.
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
            // Drawn outside the sizing below, so the circle covers the size that layout reports
            // rather than the bare size of the text inside it.
            .clip(CircleShape)
            .background(containerColor)
            .then(CircleBadgeLayout(minSize)),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        // Only the font scale is capped; the dp padding and the floor above stay as they are.
        val labelDensity = Density(density.density, minOf(density.fontScale, maxFontScale))
        CompositionLocalProvider(LocalDensity provides labelDensity) {
            Text(
                // Stops at 99+ so a busy inbox cannot push the header around.
                text = if (count > 99) "99+" else count.toString(),
                // No lineHeight, on purpose: the text is then exactly as tall as its glyphs, and the
                // diameter above grows with the font scale rather than with whatever line height the
                // surrounding text style happens to carry.
                style = TextStyle(
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = contentColor,
                ),
                maxLines = 1,
                // Keeps the two-character labels off the curve of the circle.
                modifier = Modifier.padding(horizontal = 3.dp),
            )
        }
    }
}

/**
 * Sizes the badge from its label: the height is the diameter — never smaller than [minSize], and it
 * grows with the (capped) font scale — and the width starts at that diameter, so one digit is
 * square and the badge only widens when the label genuinely needs more room.
 *
 * A class rather than `Modifier.layout { }` for the intrinsics. An intrinsic-width query runs a
 * `layout { }` block against a placeholder child as tall as the height it was asked at, so the
 * badge took that height as its diameter and reported itself as wide as the whole screen (SG-102):
 * the Notifikasi top bar, which asks its title for its intrinsic width, then decided the actions
 * never fit beside it. The intrinsics below come from the label's own natural height instead.
 */
private data class CircleBadgeLayout(private val minSize: Dp) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // Measure the label unbounded from below: a minimum handed down by the parent must not be
        // mistaken for the size of the text.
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

// ============================================================================
// Previews for the badge. One digit must read as a circle and the two wider labels as a pill of
// the same height — at the default font scale and with the system font enlarged, which is the
// setting the ellipse was reported on.
// ============================================================================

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
        // The list-header size, one step up from the bell's default.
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
