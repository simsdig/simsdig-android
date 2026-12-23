package com.android.core.designsystem.components.zoom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

@Stable
class ImageViewerController internal constructor(
    private val onOpen: (url: String, contentDescription: String?) -> Unit,
) {
    fun open(url: String, contentDescription: String?) = onOpen(url, contentDescription)
}

/** Null outside an [ImageViewerHost], where a picture simply is not zoomable. */
val LocalImageViewer = staticCompositionLocalOf<ImageViewerController?> { null }

/**
 * Wrap a whole screen, Scaffold included, so the viewer covers the top bar and not only the scrolled
 * content. The open picture is saved so it survives a configuration change. It closes once [canView] is false,
 * for a screen that takes its content away.
 */
@Composable
fun ImageViewerHost(
    modifier: Modifier = Modifier,
    overlay: (@Composable () -> Unit)? = null,
    canView: Boolean = true,
    content: @Composable () -> Unit,
) {
    var url by rememberSaveable { mutableStateOf<String?>(null) }
    var description by rememberSaveable { mutableStateOf<String?>(null) }
    val controller = remember {
        ImageViewerController { newUrl, newDescription ->
            url = newUrl
            description = newDescription
        }
    }

    LaunchedEffect(canView) { if (!canView) url = null }

    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalImageViewer provides controller) { content() }
        url?.let { open ->
            ZoomableImageOverlay(
                url = open,
                contentDescription = description,
                onDismiss = { url = null },
                overlay = overlay,
            )
        }
    }
}
