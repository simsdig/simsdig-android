package com.android.core.common

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Raised when the session is over and the app must return to the picker. The one-slot buffer makes [emit] work:
 * it is raised from an OkHttp thread that cannot suspend, and an unbuffered flow would drop it on `tryEmit`.
 */
object SessionExpiredEvent {
    private val _sessionExpired = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    fun emit() {
        _sessionExpired.tryEmit(Unit)
    }
}
