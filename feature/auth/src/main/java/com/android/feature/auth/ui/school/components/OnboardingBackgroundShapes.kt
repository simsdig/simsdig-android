package com.android.feature.auth.ui.school.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Primary

// Geometry of the Figma component `Onboarding / Background shapes` (170:490), in dp from the
// screen's top-left corner. The box is anchored to the top: 550.56 x 710 at (-70.56, 80), the 80
// being the frame's 52 dp status bar plus 28. Inside it sit a 220 dp rounded square rotated 45
// degrees about its unrotated top-left corner, and two circles. Nothing here is a token - the
// coordinates are the drawing, and the only colour is Primary.
private val BoxOrigin = DpOffset((-70.56).dp, 80.dp)

private val DiamondOrigin = DpOffset(155.56.dp, 0.dp)
private val DiamondSide = 220.dp
private val DiamondCornerRadius = 18.dp
private const val DIAMOND_ROTATION_DEGREES = 45f

private val LargeCircleCenter = DpOffset(465.56.dp, 335.dp)
private val LargeCircleRadius = 85.dp
private val SmallCircleCenter = DpOffset(95.56.dp, 635.dp)
private val SmallCircleRadius = 75.dp

/**
 * The blue shapes behind the sign-in screen, drawn rather than shipped as an SVG so they take the
 * theme's [Primary] like everything else.
 *
 * The shapes are placed relative to the screen, not to this canvas: [screenOrigin] is where this
 * canvas's top-left corner sits on the screen, in pixels, and the drawing is shifted back by that
 * amount. Left at zero for the canvas that fills the screen; the card passes its own position so
 * the blurred copy behind its tint lines up with the shapes around it.
 */
@Composable
fun OnboardingBackgroundShapes(
    modifier: Modifier = Modifier,
    screenOrigin: Offset = Offset.Zero,
) {
    val color = Primary
    Canvas(modifier = modifier) {
        translate(
            left = BoxOrigin.x.toPx() - screenOrigin.x,
            top = BoxOrigin.y.toPx() - screenOrigin.y,
        ) {
            val diamondOrigin = toPx(DiamondOrigin)
            rotate(degrees = DIAMOND_ROTATION_DEGREES, pivot = diamondOrigin) {
                drawRoundRect(
                    color = color,
                    topLeft = diamondOrigin,
                    size = Size(DiamondSide.toPx(), DiamondSide.toPx()),
                    cornerRadius = CornerRadius(DiamondCornerRadius.toPx()),
                )
            }
            drawCircle(color = color, radius = LargeCircleRadius.toPx(), center = toPx(LargeCircleCenter))
            drawCircle(color = color, radius = SmallCircleRadius.toPx(), center = toPx(SmallCircleCenter))
        }
    }
}

private fun DrawScope.toPx(offset: DpOffset): Offset = Offset(offset.x.toPx(), offset.y.toPx())
