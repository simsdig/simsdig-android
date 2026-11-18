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
 * Calls [onLeave] on ON_STOP and [onReturn] on ON_START, and [onPause] and [onResume] on theirs. Only meaningful on a screen that is the sole
 * foreground destination of an attempt (AND-51). A stop during activity recreation is not a leave
 * (SG-30): Android 16 ignores the portrait lock on large screens, and dark mode recreates too.
 */
@Composable
fun AppLeaveObserver(
    onLeave: () -> Unit,
    onReturn: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
) {
    val currentOnLeave by rememberUpdatedState(onLeave)
    val currentOnReturn by rememberUpdatedState(onReturn)
    val currentOnPause by rememberUpdatedState(onPause)
    val currentOnResume by rememberUpdatedState(onResume)
    val activity = LocalActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> if (activity?.isChangingConfigurations != true) currentOnLeave()
                Lifecycle.Event.ON_START -> currentOnReturn()
                Lifecycle.Event.ON_PAUSE -> if (activity?.isChangingConfigurations != true) currentOnPause()
                Lifecycle.Event.ON_RESUME -> currentOnResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
