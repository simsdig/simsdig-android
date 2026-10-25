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

private val BoxOrigin = DpOffset((-70.56).dp, 80.dp)

private val DiamondOrigin = DpOffset(155.56.dp, 0.dp)
private val DiamondSide = 220.dp
private val DiamondCornerRadius = 18.dp
private const val DIAMOND_ROTATION_DEGREES = 45f

private val LargeCircleCenter = DpOffset(465.56.dp, 335.dp)
private val LargeCircleRadius = 85.dp
private val SmallCircleCenter = DpOffset(95.56.dp, 635.dp)
private val SmallCircleRadius = 75.dp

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
