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
 *  hard-depends on this being granted.
 *
 *  Since AND-97 a denial also costs the user their push notifications — but only the *display* of
 *  them. The device token is still registered, the notification is still written on the backend,
 *  and login is not gated on the answer, so a refusal changes nothing else about the app. Asked
 *  here rather than from a post-login banner because this request predates push and is also what
 *  keeps the vibrate path alive on the login screens. */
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
