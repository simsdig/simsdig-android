package com.android.feature.attendance.ui.scan

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.feature.attendance.ui.components.permission.PermissionRationaleDialog
import com.android.feature.attendance.ui.components.permission.PermissionState
import com.android.feature.attendance.ui.components.permission.getPermissionState
import com.android.feature.attendance.ui.components.permission.hasPermission
import com.android.feature.attendance.ui.components.permission.openAppSettings
import java.util.concurrent.Executors

@Composable
fun AttendanceScanContent(
    uiState: AttendanceScanUiState,
    onQrCodeDetected: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var hasCameraPermission by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            val permanentlyDenied = activity?.let {
                it.getPermissionState(Manifest.permission.CAMERA) == PermissionState.PERMANENTLY_DENIED
            } ?: false
            if (permanentlyDenied) showSettingsDialog = true else showRationale = true
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            QrCameraPreview(
                torchOn = uiState.torchOn,
                isPaused = uiState.isProcessing,
                onQrCodeDetected = onQrCodeDetected,
                modifier = Modifier.fillMaxSize()
            )

            ScanFrameOverlay(modifier = Modifier.fillMaxSize())

            Text(
                text = "Arahkan kamera ke QR presensi pelajaran",
                color = Color.White,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
            )

            if (uiState.isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            if (hasCameraPermission) {
                IconButton(onClick = onToggleTorch) {
                    Icon(
                        imageVector = if (uiState.torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Lampu senter",
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diperlukan",
            message = "Aplikasi membutuhkan akses kamera untuk memindai QR presensi pelajaran.",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = {
                showRationale = false
                onBackClick()
            }
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diblokir",
            message = "Izin kamera telah diblokir secara permanen. Buka Pengaturan untuk mengaktifkannya.",
            confirmText = "Buka Pengaturan",
            onConfirm = {
                showSettingsDialog = false
                context.openAppSettings()
            },
            onDismiss = {
                showSettingsDialog = false
                onBackClick()
            }
        )
    }
}

@Composable
private fun QrCameraPreview(
    torchOn: Boolean,
    isPaused: Boolean,
    onQrCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<Camera?>(null) }

    val isPausedState = rememberUpdatedState(isPaused)
    val onQrCodeDetectedState = rememberUpdatedState(onQrCodeDetected)

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    LaunchedEffect(camera, torchOn) {
        camera?.cameraControl?.enableTorch(torchOn)
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor, QrCodeAnalyzer { rawValue ->
                            if (!isPausedState.value) onQrCodeDetectedState.value(rawValue)
                        })
                    }

                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )
}

@Composable
private fun ScanFrameOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(260.dp)
                .border(width = 3.dp, color = Color.White, shape = RoundedCornerShape(16.dp))
        )
    }
}
