package com.android.feature.qrscan.ui.scanner

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

/**
 * Live back-camera feed with continuous QR decoding.
 *
 * The decode runs on every analysed frame and hands the raw string straight up, so a code that
 * rotates every 3 seconds is read and posted well inside its window — the reason the app scans
 * in-process instead of handing off to the stock camera.
 *
 * ### The preview never stretches, at any window shape
 *
 * The feed is scaled uniformly and centre-cropped ([PreviewView.ScaleType.FILL_CENTER], set
 * explicitly below rather than left to the default), so the image keeps the camera's own aspect
 * ratio whatever shape the window is — portrait, landscape, or half a tablet in split screen. What
 * a wider window changes is how much of the frame is *visible*, not its proportions.
 *
 * Decoding is unaffected either way: [ImageAnalysis] is a separate use case with its own buffer, so
 * `QrCodeAnalyzer` always sees the whole frame the camera produced, not the part the preview
 * happens to show. That makes the crop safe in the only direction that matters — anything the
 * student can see inside the viewfinder is inside the analysed frame.
 *
 * @param isPaused stops *reporting* decodes, not the preview. The camera stays live through a
 *   refusal so the student can re-aim at the next rotation without the screen flickering.
 * @param zoom shared with the on-screen chips, so pinching and tapping move the same ratio.
 */
@Composable
internal fun QrCameraPreview(
    torchOn: Boolean,
    isPaused: Boolean,
    zoom: ScannerZoomState,
    onQrCodeDetected: (String) -> Unit,
    onFlashAvailable: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<Camera?>(null) }

    val pausedState = rememberUpdatedState(isPaused)
    val onDetectedState = rememberUpdatedState(onQrCodeDetected)
    val onFlashAvailableState = rememberUpdatedState(onFlashAvailable)

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    LaunchedEffect(camera, torchOn) {
        val bound = camera ?: return@LaunchedEffect
        if (bound.cameraInfo.hasFlashUnit()) bound.cameraControl.enableTorch(torchOn)
    }

    // Collected rather than keyed on, because a pinch moves the ratio on every frame it travels —
    // as an effect key that would tear down and restart the effect sixty times a second.
    LaunchedEffect(camera) {
        val control = camera?.cameraControl ?: return@LaunchedEffect
        snapshotFlow { zoom.ratio }.collect { control.setZoomRatio(it) }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                val previewView = PreviewView(context).apply {
                    // Uniform scale + centre crop. Already the default, said out loud because it
                    // is the guarantee the scanner rests on: no window shape may stretch the feed,
                    // and a stretched feed is something a build cannot catch.
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val providerFuture = ProcessCameraProvider.getInstance(context)

                providerFuture.addListener({
                    val cameraProvider = providerFuture.get()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val analysis = ImageAnalysis.Builder()
                        // Only the newest frame matters: an older one holds a code that has already
                        // rotated out, so queueing them would just post stale strings.
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { imageAnalysis ->
                            imageAnalysis.setAnalyzer(
                                cameraExecutor,
                                QrCodeAnalyzer { raw ->
                                    if (!pausedState.value) onDetectedState.value(raw)
                                }
                            )
                        }

                    cameraProvider.unbindAll()
                    camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    ).also { bound ->
                        onFlashAvailableState.value(bound.cameraInfo.hasFlashUnit())
                        // What this camera can actually do, rather than a guessed range: the
                        // chips and the pinch clamp both follow whatever it reports.
                        bound.cameraInfo.zoomState.value?.let {
                            zoom.onRangeChanged(it.minZoomRatio, it.maxZoomRatio)
                        }
                    }
                }, ContextCompat.getMainExecutor(context))

                previewView
            },
        )

        // The pinch is caught on a layer of our own rather than on the preview: the camera view is
        // an Android view inside Compose, and whether it swallows a touch is its business, not
        // something the gesture should depend on.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(zoom) {
                    detectTransformGestures { _, _, gestureZoom, _ ->
                        if (gestureZoom != 1f) zoom.scaleBy(gestureZoom)
                    }
                }
        )
    }
}
