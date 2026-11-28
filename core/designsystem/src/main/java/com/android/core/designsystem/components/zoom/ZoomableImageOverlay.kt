package com.android.core.designsystem.components.zoom

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize

/**
 * Drawn inside the screen's own window, not in a Dialog: an exam's lockdown (hidden system bars,
 * FLAG_SECURE, the obscured-touch filter) is applied to the activity window and a Dialog would escape
 * it. The lifecycle is untouched too, so nothing reads this as the student switching away, and the
 * global toasts, drawn above the whole graph, stay on top of it.
 *
 * The full-size box owns the pointer input, which is also what keeps taps from reaching the screen
 * underneath. Back is handled here and, being composed after the screen's own handler, wins over it.
 */
@Composable
fun ZoomableImageOverlay(
    url: String,
    contentDescription: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    overlay: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val request = remember(url) {
        ImageRequest.Builder(context).data(url).size(CoilSize.ORIGINAL).build()
    }
    val zoom = rememberZoomState(key = url)
    var intrinsic by remember(url) { mutableStateOf(Size.Zero) }

    BackHandler(onBack = onDismiss)

    // Where the bars show (a result screen), the light theme's dark icons would vanish on the black backdrop.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        val lightStatus = bars?.isAppearanceLightStatusBars
        val lightNavigation = bars?.isAppearanceLightNavigationBars
        bars?.isAppearanceLightStatusBars = false
        bars?.isAppearanceLightNavigationBars = false
        onDispose {
            if (lightStatus != null) bars.isAppearanceLightStatusBars = lightStatus
            if (lightNavigation != null) bars.isAppearanceLightNavigationBars = lightNavigation
        }
    }

    // Literal black: a photo viewer is black in both themes, and the theme's scrim is grey in light mode.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .zoomable(zoom) { container -> fitted(container, intrinsic) },
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().zoomLayer(zoom),
            onSuccess = { state ->
                val image = state.result.image
                intrinsic = Size(image.width.toFloat(), image.height.toFloat())
            },
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp, color = Color.White)
                }
            },
            error = {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.BrokenImage,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(text = "Gambar gagal dimuat", color = Color.White)
                }
            },
        )

        // Top inset only matters while the bars are visible; under a lockdown it is zero.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(start = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(modifier = Modifier.padding(top = 8.dp)) { overlay?.invoke() }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup",
                    tint = Color.White,
                )
            }
        }
    }
}
