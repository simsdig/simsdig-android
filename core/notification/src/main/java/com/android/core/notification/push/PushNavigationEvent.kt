package com.android.core.notification.push

import com.android.core.notification.domain.model.PushMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Carries a tapped notification from the Activity that received the Intent to the nav graph that
 * knows the routes, mirroring [com.android.core.common.SessionExpiredEvent].
 *
 * A [Channel] rather than a SharedFlow because a cold start delivers the tap long before the
 * NavHost exists: a channel holds the message until someone collects it, and hands it over exactly
 * once, so a configuration change does not re-navigate.
 */
object PushNavigationEvent {

    private val _taps = Channel<PushMessage>(Channel.BUFFERED)

    val taps: Flow<PushMessage> = _taps.receiveAsFlow()

    fun emit(message: PushMessage) {
        _taps.trySend(message)
    }
}
