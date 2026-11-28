package com.android.core.designsystem.components.zoom

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

internal data class ZoomTransform(val scale: Float, val offset: Offset)

internal fun clampScale(scale: Float, min: Float, max: Float): Float = scale.coerceIn(min, max)

/**
 * [content] is the picture's fitted size at 1x, not the container, so a picture that is still
 * smaller than the screen on one axis stays centred on that axis while the other can be panned.
 */
internal fun clampOffset(offset: Offset, scale: Float, container: Size, content: Size): Offset {
    if (scale <= 1f) return Offset.Zero
    val maxX = max(0f, (content.width * scale - container.width) / 2f)
    val maxY = max(0f, (content.height * scale - container.height) / 2f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

internal fun fitted(container: Size, intrinsic: Size): Size {
    if (intrinsic.width <= 0f || intrinsic.height <= 0f) return container
    val ratio = min(container.width / intrinsic.width, container.height / intrinsic.height)
    return Size(intrinsic.width * ratio, intrinsic.height * ratio)
}

/**
 * The layer scales around its centre, so keeping the point under the fingers fixed means moving
 * the offset by the centroid's distance from the container centre times (1 - z).
 */
internal fun zoomAbout(
    current: ZoomTransform,
    centroid: Offset,
    pan: Offset,
    zoom: Float,
    minScale: Float,
    maxScale: Float,
    container: Size,
    content: Size,
): ZoomTransform {
    val next = clampScale(current.scale * zoom, minScale, maxScale)
    val z = next / current.scale
    val centre = Offset(container.width / 2f, container.height / 2f)
    val raw = (centroid - centre) * (1f - z) + current.offset * z + pan
    return ZoomTransform(next, clampOffset(raw, next, container, content))
}

internal fun doubleTap(
    current: ZoomTransform,
    point: Offset,
    minScale: Float,
    doubleTapScale: Float,
    container: Size,
    content: Size,
): ZoomTransform {
    if (current.scale > minScale) return ZoomTransform(minScale, Offset.Zero)
    val centre = Offset(container.width / 2f, container.height / 2f)
    val offset = clampOffset((point - centre) * (1f - doubleTapScale), doubleTapScale, container, content)
    return ZoomTransform(doubleTapScale, offset)
}
