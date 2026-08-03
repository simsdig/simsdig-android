package com.android.feature.qrscan.ui.components.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Feature-local copy of the permission helpers (same as `:feature:attendance`'s), so the module
 * keeps depending on `:core:*` only.
 */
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
