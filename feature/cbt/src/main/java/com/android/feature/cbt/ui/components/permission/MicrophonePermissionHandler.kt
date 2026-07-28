package com.android.feature.cbt.ui.components.permission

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

/** Requests `RECORD_AUDIO` for exam microphone proctoring (AND-52) — same shape as
 *  [rememberCameraPermissionRequester]. Requested lazily, the first time the committee actually
 *  unmutes the student (see `ExamAudioCapture`), rather than up front for every exam: most
 *  students will never trigger it. A denial just leaves audio capture disabled; it never blocks
 *  the exam itself. */
@Composable
fun rememberMicrophonePermissionRequester(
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
                it.getPermissionState(Manifest.permission.RECORD_AUDIO) == PermissionState.PERMANENTLY_DENIED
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
            title = "Izin Mikrofon Diperlukan",
            message = "Panitia ujian baru saja mengaktifkan mikrofonmu untuk pengawasan (proctoring). " +
                "Kamu tetap bisa melanjutkan ujian tanpa mikrofon jika menolak izin ini.",
            confirmText = "Izinkan",
            onConfirm = {
                showRationale = false
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = {
                showRationale = false
                onPermissionDenied()
            }
        )
    }

    if (showSettingsDialog) {
        PermissionRationaleDialog(
            title = "Izin Mikrofon Diblokir",
            message = "Izin mikrofon telah diblokir secara permanen. Kamu tetap bisa melanjutkan ujian " +
                "tanpa mikrofon. Untuk mengaktifkannya, buka Pengaturan.",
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
            if (context.hasPermission(Manifest.permission.RECORD_AUDIO)) {
                onPermissionGranted()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}
