package com.android.core.notification.push

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Fires when a push lands while the app is in the foreground, so the bell can re-read the inbox
 * instead of showing a badge that is one event stale until the next launch.
 *
 * A [MutableSharedFlow] with no replay rather than a Channel, unlike [PushNavigationEvent]: this is
 * a "something changed" hint for whoever happens to be watching, and an arrival nobody is listening
 * for is not worth holding — the next open reloads from the server anyway.
 */
object PushInboxEvent {

    private val _arrivals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val arrivals: SharedFlow<Unit> = _arrivals.asSharedFlow()

    fun emit() {
        _arrivals.tryEmit(Unit)
    }
}
