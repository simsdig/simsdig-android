package com.android.domain.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Event bus untuk notifikasi update profil
 * Digunakan untuk komunikasi antar screen ketika ada perubahan profil
 */
object ProfileUpdateEvent {
    private val _profileUpdated = MutableSharedFlow<Unit>(replay = 0)
    val profileUpdated: SharedFlow<Unit> = _profileUpdated.asSharedFlow()

    /**
     * Kirim event bahwa profile telah diupdate
     * Akan memicu refresh di semua screen yang mendengarkan event ini
     */
    fun notifyProfileUpdated() {
        _profileUpdated.tryEmit(Unit)
    }
}

