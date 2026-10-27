package com.android.feature.cbt.ui.examrunner.capture

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.feature.cbt.ui.components.permission.hasPermission
import com.android.feature.cbt.ui.components.permission.rememberCameraPermissionRequester
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A CAMERA denial means no frames, never a blocked exam (AND-52). */
@Composable
fun ExamCameraCapture(active: Boolean, onFrameCaptured: (ByteArray) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    val requestCameraPermission = rememberCameraPermissionRequester(
        onPermissionGranted = { hasCameraPermission = true },
    )

    LaunchedEffect(active) {
        if (active && !hasCameraPermission) requestCameraPermission()
    }

    val capturing = active && hasCameraPermission
    if (!capturing) return

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { cameraExecutor.shutdown() } }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    DisposableEffect(lifecycleOwner) {
        var disposed = false
        var bound: ImageCapture? = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            // The provider can arrive after the capture has stopped; binding then would hold the camera.
            if (disposed) return@addListener
            try {
                // get() rethrows a failed CameraX start (a phone with a broken camera list): no frames, not a crash (SG-325).
                val provider = providerFuture.get()
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, capture)
                bound = capture
                imageCapture = capture
            } catch (e: Exception) {
                Log.w(TAG, "Failed to bind front camera for proctoring capture", e)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            imageCapture = null
            // Only our own use case: the provider is shared, and the next screen may already have bound its camera.
            bound?.let { capture -> runCatching { providerFuture.get().unbind(capture) } }
        }
    }

    LaunchedEffect(imageCapture) {
        val capture = imageCapture ?: return@LaunchedEffect
        while (isActive) {
            val frame = try {
                capture.takePictureSuspend(cameraExecutor)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Proctoring frame capture failed", e)
                null
            }

            if (frame != null) {
                val jpegBytes = try {
                    withContext(Dispatchers.Default) {
                        cropAndEncodeCameraFrame(frame.toBitmap(), frame.imageInfo.rotationDegrees)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Proctoring frame processing failed", e)
                    null
                } finally {
                    frame.close()
                }
                if (jpegBytes != null) onFrameCaptured(jpegBytes)
            }

            delay(CAPTURE_INTERVAL_MS)
        }
    }
}

private suspend fun ImageCapture.takePictureSuspend(executor: Executor): ImageProxy =
    suspendCancellableCoroutine { continuation ->
        takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                if (continuation.isActive) continuation.resume(image) else image.close()
            }

            override fun onError(exception: ImageCaptureException) {
                continuation.resumeWithException(exception)
            }
        })
    }

private fun ImageProxy.toBitmap(): Bitmap {
    val buffer = planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        ?: error("Could not decode captured proctoring frame")
}

private const val TAG = "ExamCameraCapture"
private const val CAPTURE_INTERVAL_MS = 15_000L
