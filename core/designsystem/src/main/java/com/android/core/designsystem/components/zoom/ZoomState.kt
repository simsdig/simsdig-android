package com.android.core.designsystem.components.zoom

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class ZoomState internal constructor(
    val minScale: Float,
    val maxScale: Float,
    val doubleTapScale: Float,
    private val scope: CoroutineScope,
) {
    var scale by mutableFloatStateOf(minScale)
        private set

    var offset by mutableStateOf(Offset.Zero)
        private set

    private var animation: Job? = null

    internal fun onTransform(centroid: Offset, pan: Offset, zoom: Float, container: Size, content: Size) {
        animation?.cancel()
        val next = zoomAbout(
            current = ZoomTransform(scale, offset),
            centroid = centroid,
            pan = pan,
            zoom = zoom,
            minScale = minScale,
            maxScale = maxScale,
            container = container,
            content = content,
        )
        scale = next.scale
        offset = next.offset
    }

    internal fun onContainerChanged(container: Size, content: Size) {
        offset = clampOffset(offset, scale, container, content)
    }

    internal fun onDoubleTap(point: Offset, container: Size, content: Size) {
        val target = doubleTap(ZoomTransform(scale, offset), point, minScale, doubleTapScale, container, content)
        val fromScale = scale
        val fromOffset = offset
        animation?.cancel()
        animation = scope.launch {
            // One progress value drives both, otherwise the point under the finger drifts mid-animation.
            Animatable(0f).animateTo(1f) {
                scale = fromScale + (target.scale - fromScale) * value
                offset = fromOffset + (target.offset - fromOffset) * value
            }
        }
    }
}

@Composable
fun rememberZoomState(
    key: Any?,
    minScale: Float = 1f,
    maxScale: Float = 5f,
    doubleTapScale: Float = 2.5f,
): ZoomState {
    val scope = rememberCoroutineScope()
    return remember(key, minScale, maxScale, doubleTapScale) {
        ZoomState(minScale, maxScale, doubleTapScale, scope)
    }
}

/**
 * Pinch and pan follow the finger as it moves; only the double tap is animated, because animating a
 * pinch would draw the picture a frame behind where the reader is holding it.
 *
 * [contentSize] gives the picture's fitted size at 1x in the given container, or null while it is
 * unknown, in which case the whole container counts as content.
 */
fun Modifier.zoomable(state: ZoomState, contentSize: (container: Size) -> Size? = { null }): Modifier =
    this
        .onSizeChanged {
            val container = Size(it.width.toFloat(), it.height.toFloat())
            state.onContainerChanged(container, contentSize(container) ?: container)
        }
        .pointerInput(state) {
            detectTapGestures(
                onDoubleTap = { point ->
                    val container = Size(size.width.toFloat(), size.height.toFloat())
                    state.onDoubleTap(point, container, contentSize(container) ?: container)
                },
            )
        }
        .pointerInput(state) {
            detectTransformGestures { centroid, pan, zoom, _ ->
                val container = Size(size.width.toFloat(), size.height.toFloat())
                state.onTransform(centroid, pan, zoom, container, contentSize(container) ?: container)
            }
        }

fun Modifier.zoomLayer(state: ZoomState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.offset.x
    translationY = state.offset.y
}
