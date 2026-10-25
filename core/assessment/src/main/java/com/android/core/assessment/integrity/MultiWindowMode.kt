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
 * Whether another app shares the screen (SG-272). Follows the multi-window callback, because entering
 * or leaving split screen does not always recreate the activity.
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
