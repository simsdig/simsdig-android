package com.android.feature.attendance.ui.components.permission

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
fun CameraPermissionHandler(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit = {},
    onPermanentlyDenied: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onPermissionGranted()
        } else {
            val permanentlyDenied = activity?.let {
                it.getPermissionState(Manifest.permission.CAMERA) == PermissionState.PERMANENTLY_DENIED
            } ?: false

            if (permanentlyDenied) {
                showSettingsDialog = true
                onPermanentlyDenied()
            } else {
                showRationale = true
                onPermissionDenied()
            }
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diperlukan",
            message = "Aplikasi membutuhkan akses kamera untuk mengambil foto selfie saat presensi. Anda tetap bisa melakukan presensi tanpa foto jika menolak izin ini.",
            confirmText = "Izinkan",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = {
                showRationale = false
                onPermissionDenied()
            }
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diblokir",
            message = "Izin kamera telah diblokir secara permanen. Anda tetap bisa melakukan presensi tanpa foto. Untuk mengaktifkan kamera, buka Pengaturan.",
            confirmText = "Buka Pengaturan",
            onConfirm = {
                showSettingsDialog = false
                context.openAppSettings()
            },
            onDismiss = {
                showSettingsDialog = false
                onPermanentlyDenied()
            }
        )
    }
}

@Composable
fun rememberCameraPermissionRequester(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit = {},
    onPermanentlyDenied: () -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    val activity = context as? Activity

    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onPermissionGranted()
        } else {
            val permanentlyDenied = activity?.let {
                it.getPermissionState(Manifest.permission.CAMERA) == PermissionState.PERMANENTLY_DENIED
            } ?: false

            if (permanentlyDenied) {
                showSettingsDialog = true
                onPermanentlyDenied()
            } else {
                showRationale = true
                onPermissionDenied()
            }
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diperlukan",
            message = "Aplikasi membutuhkan akses kamera untuk mengambil foto selfie saat Presensi. Anda tetap bisa melakukan presensi tanpa foto jika menolak izin ini.",
            confirmText = "Izinkan",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = {
                showRationale = false
                onPermissionDenied()
            }
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Kamera Diblokir",
            message = "Izin kamera telah diblokir secara permanen. Anda tetap bisa melakukan presensi tanpa foto. Untuk mengaktifkan kamera, buka Pengaturan.",
            confirmText = "Buka Pengaturan",
            onConfirm = {
                showSettingsDialog = false
                context.openAppSettings()
            },
            onDismiss = {
                showSettingsDialog = false
                onPermanentlyDenied()
            }
        )
    }

    return remember {
        {
            if (context.hasPermission(Manifest.permission.CAMERA)) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
}
