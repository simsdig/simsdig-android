package com.android.core.common.time

import android.os.SystemClock
import java.time.Instant
import kotlin.math.abs

class ServerClock(
    private val elapsedRealtime: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClock: () -> Long = { System.currentTimeMillis() },
) {

    private class Anchor(val serverMillis: Long, val elapsedMillis: Long)

    @Volatile
    private var anchor: Anchor? = null

    fun onServerTime(serverMillis: Long) {
        val current = anchor
        if (current != null && abs(serverMillis - millisFrom(current)) < RESYNC_THRESHOLD_MS) return
        anchor = Anchor(serverMillis, elapsedRealtime())
    }

    fun now(): Instant = Instant.ofEpochMilli(anchor?.let(::millisFrom) ?: wallClock())

    private fun millisFrom(anchor: Anchor): Long = anchor.serverMillis + (elapsedRealtime() - anchor.elapsedMillis)

    private companion object {
        const val RESYNC_THRESHOLD_MS = 2_000L
    }
}
