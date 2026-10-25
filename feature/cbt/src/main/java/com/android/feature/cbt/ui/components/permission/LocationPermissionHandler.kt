package com.android.feature.cbt.ui.components.permission

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
fun LocationPermissionRequest(
    onPermissionResult: (granted: Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onPermissionResult(fineGranted || coarseGranted)
    }

    LaunchedEffect(Unit) {
        val alreadyGranted = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
            context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (alreadyGranted) {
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

    content()
}

/** Fired on screen load, not by the start button, so a refusal never lands on a start that is already navigating away. */
@Composable
fun rememberLocationPermissionRequester(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit = {},
    onPermanentlyDenied: () -> Unit = {},
): () -> Unit {
    val context = LocalContext.current
    val activity = context as? Activity

    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (granted) {
            onPermissionGranted()
        } else {
            val permanentlyDenied = activity?.let {
                it.getPermissionState(Manifest.permission.ACCESS_FINE_LOCATION) == PermissionState.PERMANENTLY_DENIED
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
            title = "Izin Lokasi",
            message = "Ujian ini meminta akses lokasi agar pengawas bisa memantau posisimu selama " +
                "mengerjakan. Kamu tetap bisa memulai ujian tanpa mengizinkannya.",
            confirmText = "Izinkan",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            },
            onDismiss = { showRationale = false },
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Lokasi Diblokir",
            message = "Izin lokasi diblokir permanen, jadi posisimu tidak bisa dilaporkan ke " +
                "pengawas. Ujian tetap bisa dikerjakan; buka Pengaturan kalau kamu ingin " +
                "mengaktifkannya kembali.",
            confirmText = "Buka Pengaturan",
            onConfirm = {
                showSettingsDialog = false
                context.openAppSettings()
            },
            onDismiss = { showSettingsDialog = false },
        )
    }

    return remember {
        {
            val alreadyGranted = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
                context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (alreadyGranted) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        }
    }
}
