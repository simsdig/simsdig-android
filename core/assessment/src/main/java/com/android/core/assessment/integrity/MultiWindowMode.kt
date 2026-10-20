package com.android.core.assessment.integrity

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.app.OnMultiWindowModeChangedProvider
import androidx.core.util.Consumer

/**
 * Whether the hosting activity shares the screen with another app right now: split screen, a
 * floating window or a desktop window (SG-272). Another app beside the attempt never stops it, so
 * [AppLeaveObserver] sees nothing, and fullscreen does not apply there.
 *
 * Follows the activity's own multi-window callback, because entering or leaving split screen does
 * not always recreate the activity. When it does, the new activity is read afresh.
 */
@Composable
fun rememberInMultiWindowMode(): Boolean {
    val activity = LocalActivity.current
    var inMultiWindow by remember(activity) { mutableStateOf(activity?.isInMultiWindowMode == true) }
    DisposableEffect(activity) {
        val provider = activity as? OnMultiWindowModeChangedProvider
        val listener = Consumer<MultiWindowModeChangedInfo> { inMultiWindow = it.isInMultiWindowMode }
        provider?.addOnMultiWindowModeChangedListener(listener)
        // A change between the first read and this registration would otherwise be missed.
        inMultiWindow = activity?.isInMultiWindowMode == true
        onDispose { provider?.removeOnMultiWindowModeChangedListener(listener) }
    }
    return inMultiWindow
}
