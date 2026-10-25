package com.android.core.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val ShadowLightXsColor = Color(0x29303030)

/** [Elevation] casts the platform's own shadow and cannot match a drawn effect; this draws the Figma one. */
fun Modifier.shadowLightXs(shape: Shape, alpha: () -> Float = { 1f }): Modifier =
    dropShadow(shape) {
        radius = 4.dp.toPx()
        offset = Offset(0f, 2.dp.toPx())
        color = ShadowLightXsColor
        this.alpha = alpha()
    }
