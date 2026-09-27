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

/** Which of the three Figma location dialogs is up, if any. */
enum class LocationPrompt {
    /** Figma "Location permission": not granted yet, and the system may still ask. */
    ASK,

    /** Figma "Location permission (denied)": only the settings app can grant it now. */
    DENIED,

    /** Figma "Location permission (precise off)": approximate only, which cannot tell a zone. */
    PRECISE_OFF
}

/** Handle to the location permission, for the button that asks for it again. */
class LocationPermissionState internal constructor(private val reopen: () -> Unit) {
    /** Shows the dialog that fits the permission as it stands now. */
    fun ask() = reopen()
}

/**
 * The location permission, asked for over the Presensi screen rather than in front of it.
 *
 * The screen stays drawn underneath the whole time: someone who says "Nanti" still sees the day,
 * and the button under it offers the ask again. The permission is re-read every time the screen
 * resumes, so coming back from the settings app lands on the right state without a restart.
 *
 * Precise location is asked for as its own step: an approximate fix is off by a kilometre or more,
 * which is useless against a school's zone, so it is reported as missing rather than accepted.
 */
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
    // Saveable: asking once per visit is the point, and a rotation is not a new visit.
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    // Whether the system prompt itself has answered. Kept apart from [hasAsked]: "Nanti" on this
    // screen's own dialog is not a refusal, and must not make the next tap jump to the settings app.
    var hasRequested by rememberSaveable { mutableStateOf(false) }
    // Android answers an upgrade from approximate to precise with its own prompt, but only once it
    // is asked; after one that still ends approximate, only the settings app can change it.
    var hasAskedPrecise by rememberSaveable { mutableStateOf(false) }

    fun hasFine() = context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    fun hasCoarse() = context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    fun canAskFine() = activity?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
    } ?: false

    /** The dialog the permission calls for right now, or null when it is granted. */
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
            // The first resume shows the ask; later ones only re-read, so leaving the settings app
            // without changing anything does not pop the dialog straight back up.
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
            title = "Izinkan akses lokasi",
            body = "Lokasi dipakai untuk memastikan kamu presensi dari sekolah.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Primary,
            actions = listOf(later, DialogAction("Izinkan lokasi") { launcher.launch(permissions) }),
            onDismiss = later.onClick
        )
        LocationPrompt.DENIED -> AttendanceDialog(
            title = "Izinkan akses lokasi",
            body = "Presensi butuh akses lokasi. Buka pengaturan, lalu pilih “Saat Aplikasi Digunakan”.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Warning,
            actions = listOf(
                later,
                DialogAction("Buka pengaturan") {
                    prompt = null
                    context.openAppSettings()
                }
            ),
            onDismiss = later.onClick
        )
        LocationPrompt.PRECISE_OFF -> AttendanceDialog(
            title = "Izinkan lokasi akurat",
            body = "Presensi butuh lokasi akurat untuk memastikan kamu di dalam zona sekolah.",
            icon = R.drawable.ic_ph_map_pin_simple_area,
            iconTint = Error,
            actions = listOf(
                later,
                DialogAction("Aktifkan lokasi akurat") {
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
