package com.android.core.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Figma "Shadow/Light/xs" colour: #303030 at 16 %. */
private val ShadowLightXsColor = Color(0x29303030)

/**
 * Figma "Shadow/Light/xs": #303030 at 16 %, 2dp down, 4dp blur, drawn as the design draws it.
 *
 * [Elevation] is Material's tonal elevation, which casts the platform's own shadow and cannot match
 * a drawn effect. The Beranda cards, tile plates and the header once content scrolls under it use
 * this one. The dark frames keep the same effect; on the dark ground it all but disappears, as it
 * does there.
 *
 * [alpha] lets a surface fade the shadow in, read at draw time.
 */
fun Modifier.shadowLightXs(shape: Shape, alpha: () -> Float = { 1f }): Modifier =
    dropShadow(shape) {
        radius = 4.dp.toPx()
        offset = Offset(0f, 2.dp.toPx())
        color = ShadowLightXsColor
        this.alpha = alpha()
    }
