package com.android.core.notification.push

import com.android.core.notification.domain.model.PushMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** A [Channel] rather than a SharedFlow: a cold start delivers the tap before the NavHost exists, and a channel holds it and hands it over once. */
object PushNavigationEvent {

    private val _taps = Channel<PushMessage>(Channel.BUFFERED)

    val taps: Flow<PushMessage> = _taps.receiveAsFlow()

    fun emit(message: PushMessage) {
        _taps.trySend(message)
    }
}
