package com.android.feature.qrscan.ui.scanner

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
 * @param isPaused stops *reporting* decodes, not the preview. The camera stays live through a
 *   refusal so the student can re-aim at the next rotation without the screen flickering.
 */
@Composable
internal fun QrCameraPreview(
    torchOn: Boolean,
    isPaused: Boolean,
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

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val previewView = PreviewView(context)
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
                }
            }, ContextCompat.getMainExecutor(context))

            previewView
        },
    )
}
