package com.android.core.assessment.integrity

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * Calls [onLeave] on ON_STOP and [onReturn] on ON_START of the hosting lifecycle. Only meaningful on
 * a screen that is the sole foreground destination while an attempt is being sat, so an ON_STOP
 * there means the student actually left the app (AND-51) rather than navigated in-graph.
 *
 * Except when the activity is only being recreated (SG-30), for example by dark mode or by a
 * rotation on a large screen, where Android 16 ignores the portrait lock. The same attempt is back
 * at once in the new activity, so that stop is not reported. `isChangingConfigurations` is already
 * true when it arrives. A recreation that lands in split screen or a floating window is still
 * reported once the new activity starts: another app is now on screen beside the attempt.
 */
@Composable
fun AppLeaveObserver(onLeave: () -> Unit, onReturn: () -> Unit) {
    val currentOnLeave by rememberUpdatedState(onLeave)
    val currentOnReturn by rememberUpdatedState(onReturn)
    val activity = LocalActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Saved with the old activity's state, which happens after its ON_STOP, and read by the new one.
    val recreated = rememberSaveable { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP ->
                    if (activity?.isChangingConfigurations == true) recreated.value = true else currentOnLeave()

                Lifecycle.Event.ON_START -> {
                    if (recreated.value) {
                        recreated.value = false
                        if (activity?.isInMultiWindowMode == true) currentOnLeave()
                    }
                    currentOnReturn()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
