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

/**
 * Asks once for `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION` and then composes [content]
 * regardless of the answer — the runner's own wrapper for exam location reporting (AND-53).
 *
 * It used to be a hard gate: [content] stayed uncomposed until location was granted and a denial
 * navigated back out of the exam. CR-706 states the rule the server, the web client and iOS are all
 * held to — `requireLocation` makes a client *ask* for a fix and send it when it has one, and **no
 * surface refuses for its absence** — so the gate refused only the honest student in a room with bad
 * reception. What survives is the ask, because a permission never requested can never be granted.
 *
 * Deliberately silent on refusal: no rationale, no settings dialog. This runs on the exam-taking
 * screen, where a modal over live questions is the same disruption the AND-51 warning dialog was
 * replaced for, and where nothing now depends on the answer. The student-facing affordance lives on
 * the exam detail screen instead, before any of this starts.
 */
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
            // Saved across configuration changes, so a rotation or a process-death restore mid-exam
            // does not put the system prompt back over the questions.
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

/** Asks for `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION` on the exam detail and passcode screens
 *  when the exam's `ExamDetail.requireLocation` is set — same trigger-function shape as
 *  `rememberCameraPermissionRequester`, and, since CR-706, the same soft-degrade semantics: nothing
 *  is blocked on the answer. It is fired when the screen loads rather than by the start button, so
 *  the rationale and settings dialogs below have a moment to be read, and so a refusal can never
 *  land on top of a start that is already navigating away. */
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
