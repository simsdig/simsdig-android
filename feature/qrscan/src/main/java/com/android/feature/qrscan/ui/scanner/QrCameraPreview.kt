package com.android.feature.qrscan.ui.scanner

import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

@Composable
internal fun QrCameraPreview(
    torchOn: Boolean,
    isPaused: Boolean,
    zoom: ScannerZoomState,
    onQrCodeDetected: (String) -> Unit,
    onFlashAvailable: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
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

    LaunchedEffect(camera) {
        val control = camera?.cameraControl ?: return@LaunchedEffect
        snapshotFlow { zoom.ratio }.collect { control.setZoomRatio(it) }
    }

    DisposableEffect(lifecycleOwner) {
        var disposed = false
        var bound: Array<UseCase> = emptyArray()
        val providerFuture = ProcessCameraProvider.getInstance(context)

        providerFuture.addListener({
            // The provider can arrive after the scanner has closed; binding then would hold the camera.
            if (disposed) return@addListener
            try {
                // get() rethrows a failed CameraX start (a phone with a broken camera list): no scan, not a crash.
                val cameraProvider = providerFuture.get()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val analysis = ImageAnalysis.Builder()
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
                ).also { started ->
                    bound = arrayOf(preview, analysis)
                    onFlashAvailableState.value(started.cameraInfo.hasFlashUnit())
                    started.cameraInfo.zoomState.value?.let {
                        zoom.onRangeChanged(it.minZoomRatio, it.maxZoomRatio)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to bind the camera for QR scanning", e)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            camera = null
            // Only our own use cases: the provider is shared, and the next screen may already have bound its camera.
            if (bound.isNotEmpty()) runCatching { providerFuture.get().unbind(*bound) }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { previewView },
        )

        // Pinch is caught on our own layer: the camera view may swallow touches.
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

private const val TAG = "QrCameraPreview"
