package com.android.feature.attendance.util

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.android.feature.attendance.domain.usecase.ClockReading

/** Takes a [ClockReading] off the device — the Android half of [com.android.feature.attendance.domain.usecase.ClockIntegrity]. */
class DeviceClock(private val context: Context) {

    fun read(): ClockReading = ClockReading(
        wallMillis = System.currentTimeMillis(),
        elapsedMillis = SystemClock.elapsedRealtime(),
        bootCount = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
        }.getOrNull()
    )
}
