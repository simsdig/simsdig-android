package com.android.feature.directory.domain

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A one-bit broadcast: *someone's record changed*.
 *
 * The three lists and the detail screen each hold their own fetched page, and a save happens on a
 * third screen that neither of them observes. Rather than thread a result through the back stack —
 * which only reaches the screen directly below — the edit form pings this, and every directory
 * screen that is alive refetches.
 *
 * Held as a Koin singleton so the ViewModels share one instance. Deliberately carries no payload:
 * a refetch is cheap next to reasoning about which cached row to patch, and it keeps the list's
 * filters and paging in charge of what it shows.
 */
class DirectoryChangeSignal {

    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    fun notifyChanged() {
        _changes.tryEmit(Unit)
    }
}
