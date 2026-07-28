package com.android.coreapp.ui.components.permission

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/** Requests POST_NOTIFICATIONS once on first launch (Android 13+). It's declared in the manifest
 *  but nothing in the app ever requested it at runtime, so it stayed denied by default forever —
 *  which, besides blocking any real notification, has also been observed to silently suppress
 *  [android.os.Vibrator] calls on at least one MIUI device (see GlobalToast's deferred-vibrate
 *  handling). One-shot only, no rationale dialog or Settings redirect: nothing else in the app
 *  hard-depends on this being granted. */
@Composable
fun NotificationPermissionRequester() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !context.hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
