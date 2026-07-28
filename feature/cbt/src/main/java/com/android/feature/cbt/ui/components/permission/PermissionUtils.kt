package com.android.feature.cbt.ui.components.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

enum class PermissionState {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED
}

fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

fun Activity.getPermissionState(permission: String): PermissionState = when {
    hasPermission(permission) -> PermissionState.GRANTED
    ActivityCompat.shouldShowRequestPermissionRationale(this, permission) -> PermissionState.DENIED
    else -> PermissionState.PERMANENTLY_DENIED
}

fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}

/** Whether the device's location toggle (GPS/network provider) is on — independent of whether
 *  this app holds the runtime permission. A `requireLocation` exam needs both: permission granted
 *  AND this true, since a fix can't be obtained with location services off even if permission is
 *  granted (AND-53). */
fun Context.isLocationEnabled(): Boolean {
    val locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return LocationManagerCompat.isLocationEnabled(locationManager)
}

/** Opens the device's location toggle screen (not this app's own settings page) so the student
 *  can turn GPS/location services back on (AND-53). */
fun Context.openLocationSettings() {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}
