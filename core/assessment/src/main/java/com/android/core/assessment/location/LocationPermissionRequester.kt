package com.android.core.assessment.location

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

/**
 * Fired on screen load, not by the start button, so a refusal never lands on a start that is already navigating
 * away. The dialogs say who sees the position: [noun] is "Ujian" or "Kuis", [supervisor] "pengawas" or "guru".
 */
@Composable
fun rememberLocationPermissionRequester(
    noun: String,
    supervisor: String,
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
            message = "$noun ini wajib mengirim lokasi agar $supervisor bisa memantau posisimu selama " +
                "mengerjakan. Tanpa izin lokasi, ${noun.lowercase()} tidak bisa dimulai.",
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
            message = "Izin lokasi diblokir, jadi ${noun.lowercase()} yang wajib lokasi tidak bisa dimulai. Buka " +
                "Pengaturan, pilih Izin, lalu izinkan Lokasi.",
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
            if (context.hasLocationPermission()) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        }
    }
}
