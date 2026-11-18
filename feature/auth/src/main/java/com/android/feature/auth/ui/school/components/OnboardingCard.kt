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

private val BackdropBlurRadius = 32.dp

private const val BLEED_FACTOR = 2

private const val SHADOW_ALPHA = 0.08f

/** Blur is rebuilt bottom-up since Compose cannot blur what is behind a layer; Modifier.blur needs API 31, so below API 31 gets ground and tint only. */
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
            // The blur samples nothing past its layer edge, so the copy is laid out wider by the blur's reach and shifted back.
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
