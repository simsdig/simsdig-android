package com.android.coreapp.ui.components.permission

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.android.coreapp.ui.navigation.Screen

@Composable
fun LocationPermissionHandler(
    onPermissionResult: (granted: Boolean) -> Unit,
    navController: NavController,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var hasLocationPermission by remember {
        mutableStateOf(context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION))
    }
    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = fineGranted || coarseGranted

        if (hasLocationPermission) {
            onPermissionResult(true)
        } else {
            val permanentlyDenied = activity?.let {
                it.getPermissionState(Manifest.permission.ACCESS_FINE_LOCATION) == PermissionState.PERMANENTLY_DENIED
            } ?: false

            if (permanentlyDenied) {
                showSettingsDialog = true
            } else {
                showRationale = true
            }
            onPermissionResult(false)
        }
    }

    LaunchedEffect(Unit) {
        if (hasLocationPermission) {
            onPermissionResult(true)
        } else if (!permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    if (showRationale) {
        PermissionRationaleDialog(
            title = "Izin Lokasi Diperlukan",
            message = "Aplikasi membutuhkan akses lokasi untuk mencatat kehadiran Anda. Lokasi digunakan untuk memverifikasi bahwa Anda berada di area yang benar saat melakukan presensi.",
            confirmText = "Izinkan",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onDismiss = {
                showRationale = false
                navController.popBackStack()
            }
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Lokasi Diblokir",
            message = "Izin lokasi telah diblokir secara permanen. Silakan buka Pengaturan dan aktifkan izin lokasi untuk menggunakan fitur presensi.",
            confirmText = "Buka Pengaturan",
            onConfirm = {
                showSettingsDialog = false
                context.openAppSettings()
            },
            onDismiss = {
                showSettingsDialog = false
                navController.popBackStack()
            }
        )
    }

    if (hasLocationPermission) {
        content()
    }
}
