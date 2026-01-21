package com.android.domain.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object ProfileUpdateEvent {
    private val _profileUpdated = MutableSharedFlow<Unit>(replay = 0)
    val profileUpdated: SharedFlow<Unit> = _profileUpdated.asSharedFlow()

    fun notifyProfileUpdated() {
        _profileUpdated.tryEmit(Unit)
    }
}

