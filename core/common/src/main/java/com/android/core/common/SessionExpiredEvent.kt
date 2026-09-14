package com.android.core.common

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Raised when the session is over and the app has to go back to the picker: a refresh the server
 * refused ([com.android.core.network.TokenAuthenticator]) or a deactivated account
 * ([com.android.core.network.ApiErrorInterceptor]). The navigation graph collects it for as long as
 * it is composed.
 *
 * The one-slot buffer is what makes [emit] work at all. A shared flow with no buffer can only
 * `tryEmit` when nobody is collecting — with a collector attached it would have to suspend, so
 * `tryEmit` answers false and the event is dropped on the floor. That is the state this is always
 * raised in, from an OkHttp thread that cannot suspend. Dropping the oldest keeps a burst of 401s
 * from queueing five trips to the same screen.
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
