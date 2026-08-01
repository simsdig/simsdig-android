package com.android.feature.extracurricular.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the user has turned animations off system-wide (Developer options → Animator duration
 * scale, or the accessibility "remove animations" toggle — both land on the same setting).
 *
 * The list's staggered card entrance checks this and renders the settled state instead.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
