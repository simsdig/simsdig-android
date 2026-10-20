package com.android.core.assessment.integrity

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
 * true when it arrives.
 *
 * That holds when the recreation lands in split screen or a floating window too, or moves between
 * them, as maximizing a desktop window does: the questions are hidden there until the attempt has
 * the screen to itself again (SG-272, [com.android.core.assessment.ui.SplitScreenGuard]).
 */
@Composable
fun AppLeaveObserver(onLeave: () -> Unit, onReturn: () -> Unit) {
    val currentOnLeave by rememberUpdatedState(onLeave)
    val currentOnReturn by rememberUpdatedState(onReturn)
    val activity = LocalActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> if (activity?.isChangingConfigurations != true) currentOnLeave()
                Lifecycle.Event.ON_START -> currentOnReturn()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
