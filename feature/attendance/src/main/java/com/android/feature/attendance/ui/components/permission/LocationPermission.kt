package com.android.feature.attendance.ui.components.permission

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Warning
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.AttendanceDialog
import com.android.feature.attendance.ui.components.DialogAction

enum class LocationPrompt {
    ASK,

    DENIED,

    PRECISE_OFF
}

class LocationPermissionState internal constructor(private val reopen: () -> Unit) {
    fun ask() = reopen()
}

@Composable
fun rememberLocationPermission(
    onGranted: () -> Unit,
    onMissing: () -> Unit
): LocationPermissionState {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val granted by rememberUpdatedState(onGranted)
    val missing by rememberUpdatedState(onMissing)

    var prompt by remember { mutableStateOf<LocationPrompt?>(null) }
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    // Kept apart from [hasAsked]: "Nanti" on our own dialog is not a refusal and must not send the next tap to settings.
    var hasRequested by rememberSaveable { mutableStateOf(false) }
    var hasAskedPrecise by rememberSaveable { mutableStateOf(false) }

    fun hasFine() = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    fun hasCoarse() = context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    fun canAskFine() = activity?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
    } ?: false

    fun promptNow(): LocationPrompt? = when {
        hasFine() -> null
        hasCoarse() -> LocationPrompt.PRECISE_OFF
        !hasRequested || canAskFine() -> LocationPrompt.ASK
        else -> LocationPrompt.DENIED
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasAsked = true
        hasRequested = true
        when {
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true -> {
                prompt = null
                granted()
            }
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true || hasCoarse() -> {
                prompt = LocationPrompt.PRECISE_OFF
                missing()
            }
            else -> {
                // Refused without "don't ask again": the dialog goes, the button offers it back.
                prompt = if (canAskFine()) null else LocationPrompt.DENIED
                missing()
            }
        }
    }

    fun check(showDialog: Boolean) {
        val now = promptNow()
        if (now == null) {
            prompt = null
            granted()
        } else {
            missing()
            if (showDialog) prompt = now
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) check(showDialog = !hasAsked)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val later = DialogAction("Nanti") {
        hasAsked = true
        prompt = null
        missing()
    }
    when (prompt) {
        LocationPrompt.ASK -> AttendanceDialog(
            title = "Izinkan Akses Lokasi",
            body = "Lokasi dipakai untuk memastikan kamu presensi dari sekolah.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Primary,
            actions = listOf(later, DialogAction("Izinkan Lokasi") { launcher.launch(permissions) }),
            onDismiss = later.onClick
        )
        LocationPrompt.DENIED -> AttendanceDialog(
            title = "Izinkan Akses Lokasi",
            body = "Presensi butuh akses lokasi. Buka pengaturan, lalu pilih “Saat Aplikasi Digunakan”.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Warning,
            actions = listOf(
                later,
                DialogAction("Buka Pengaturan") {
                    prompt = null
                    context.openAppSettings()
                }
            ),
            onDismiss = later.onClick
        )
        LocationPrompt.PRECISE_OFF -> AttendanceDialog(
            title = "Izinkan Lokasi Akurat",
            body = "Presensi butuh lokasi akurat untuk memastikan kamu di dalam zona sekolah.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Error,
            actions = listOf(
                later,
                DialogAction("Aktifkan Lokasi Akurat") {
                    if (!hasAskedPrecise) {
                        hasAskedPrecise = true
                        launcher.launch(permissions)
                    } else {
                        prompt = null
                        context.openAppSettings()
                    }
                }
            ),
            onDismiss = later.onClick
        )
        null -> {}
    }

    return remember { LocationPermissionState { prompt = promptNow() ?: return@LocationPermissionState } }
}
