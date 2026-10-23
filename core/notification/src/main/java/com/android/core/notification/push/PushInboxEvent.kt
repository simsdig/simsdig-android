package com.android.core.notification.push

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object PushInboxEvent {

    private val _arrivals = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val arrivals: SharedFlow<Unit> = _arrivals.asSharedFlow()

    fun emit() {
        _arrivals.tryEmit(Unit)
    }
}
