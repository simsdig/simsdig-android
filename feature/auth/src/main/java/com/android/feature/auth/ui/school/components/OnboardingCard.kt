package com.android.feature.auth.ui.school.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BlackNeutral
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.GlassTint
import com.android.core.designsystem.theme.Spacing

/** Figma: background blur 32. Not a token - it is the one blur in the app. */
private val BackdropBlurRadius = 32.dp

/** How far past the card the blurred copy is laid out, in blur radii: past the reach of the blur. */
private const val BLEED_FACTOR = 2

/** Figma: 0 8 12 at 8 %. The 8 dp is [Elevation.xl]; the alpha is what makes it as faint as the frame. */
private const val SHADOW_ALPHA = 0.08f

/**
 * The frosted card at the bottom of the sign-in screen - the Figma component `Onboarding / Card`
 * (170:1962). Full width minus the caller's gutters, radius 28, clipped, with [content] laid out in
 * a column padded and spaced by [Spacing.xl].
 *
 * The frost is Figma's backdrop blur rebuilt from the bottom up, because Compose cannot blur what
 * is already behind a layer. First an opaque [BackgroundBodySolid], which is the screen's own
 * ground and hides the sharp shapes behind the card; then, on API 31 and newer, a second
 * [OnboardingBackgroundShapes] drawn exactly where the screen's are and blurred through
 * [Modifier.blur], a `RenderEffect` that needs Android 12; then [GlassTint] over both. On API 29
 * and 30 the blur modifier is a no-op, and a sharp copy under a 70 % tint is not the design, so
 * those two versions get the ground and the tint alone. No third-party blur library, on purpose.
 *
 * [backdropOrigin] is where this card's top-left corner sits on the screen the shapes are drawn on,
 * in pixels. The caller owns both the shapes and the card, so it is the one that knows.
 */
@Composable
fun OnboardingCard(
    backdropOrigin: Offset,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(BorderRadius.xlPlus)
    val shadowTint = BlackNeutral.copy(alpha = SHADOW_ALPHA)

    Box(
        modifier = modifier
            .shadow(
                elevation = Elevation.xl,
                shape = shape,
                ambientColor = shadowTint,
                spotColor = shadowTint,
            )
            .clip(shape),
    ) {
        Box(modifier = Modifier.matchParentSize().background(BackgroundBodySolid))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The blur samples nothing past its layer's edge, so a copy the size of the card would
            // fade out along the border while the real shape outside carries on. The copy is laid
            // out wider than the card by the blur's reach on every side and shifted back, so the
            // edge it fades at is one the card's clip never shows.
            val bleedPx = with(LocalDensity.current) { (BackdropBlurRadius * BLEED_FACTOR).roundToPx() }
            OnboardingBackgroundShapes(
                screenOrigin = backdropOrigin - Offset(bleedPx.toFloat(), bleedPx.toFloat()),
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints.fixed(
                                width = constraints.maxWidth + 2 * bleedPx,
                                height = constraints.maxHeight + 2 * bleedPx,
                            )
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(-bleedPx, -bleedPx)
                        }
                    }
                    .blur(BackdropBlurRadius, BlurredEdgeTreatment.Unbounded),
            )
        }
        Box(modifier = Modifier.matchParentSize().background(GlassTint))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            content = content,
        )
    }
}
