package com.android.core.assessment.integrity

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
 */
@Composable
fun AppLeaveObserver(onLeave: () -> Unit, onReturn: () -> Unit) {
    val currentOnLeave by rememberUpdatedState(onLeave)
    val currentOnReturn by rememberUpdatedState(onReturn)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> currentOnLeave()
                Lifecycle.Event.ON_START -> currentOnReturn()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
