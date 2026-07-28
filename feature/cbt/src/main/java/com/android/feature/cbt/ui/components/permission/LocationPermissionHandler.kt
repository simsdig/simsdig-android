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
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController

/** Requests `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION` for exam location reporting (AND-53)
 *  — duplicated verbatim from `feature/attendance`'s handler of the same name (this codebase's
 *  own per-feature duplication convention; `:feature:cbt` may only depend on `:core:*`, not on
 *  `:feature:attendance`). Unlike `rememberCameraPermissionRequester`/
 *  `rememberMicrophonePermissionRequester` in this same package, this is a hard gate: [content] is
 *  never composed until location is granted, and a denial navigates back out of the runner via
 *  [navController] instead of degrading gracefully. */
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
            message = "Ujian ini membutuhkan akses lokasi agar panitia dapat memantau posisimu " +
                "selama mengerjakan ujian.",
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
            message = "Izin lokasi telah diblokir secara permanen. Silakan buka Pengaturan dan " +
                "aktifkan izin lokasi untuk mengerjakan ujian ini.",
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

/** Requests `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION` before starting or resuming an exam
 *  whose `ExamDetail.requireLocation` is true (AND-53) — same shape as
 *  `rememberCameraPermissionRequester` (a trigger function instead of content-wrapping, since only
 *  the start/resume action needs to wait, not the whole detail/passcode screen), but unlike that
 *  one this isn't a soft degrade: the caller is expected to block start/resume entirely on denial
 *  rather than proceed without a location, mirroring the server's own "join is blocked" guard. */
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
            title = "Izin Lokasi Diperlukan",
            message = "Ujian ini mewajibkan akses lokasi sebelum kamu bisa memulai atau melanjutkan " +
                "ujian. Izinkan akses lokasi untuk melanjutkan.",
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
            message = "Izin lokasi telah diblokir secara permanen. Buka Pengaturan dan aktifkan izin " +
                "lokasi untuk mengerjakan ujian ini.",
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
