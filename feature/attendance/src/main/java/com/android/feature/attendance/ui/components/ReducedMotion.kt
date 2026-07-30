package com.android.feature.attendance.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the user has turned animations off system-wide (Developer options → Animator duration
 * scale, or the accessibility "remove animations" toggle, both of which land on the same setting).
 *
 * Every looping animation on this screen — the day arc's sweep and its marker pulse — checks this
 * and renders its resting state instead. Read once per composition and remembered: the setting can't
 * change without the process seeing a configuration change anyway.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }
}
