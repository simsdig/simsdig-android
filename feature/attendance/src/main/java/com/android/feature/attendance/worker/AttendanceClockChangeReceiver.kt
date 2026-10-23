package com.android.feature.attendance.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.feature.attendance.data.local.AttendanceOfflineQueueStore
import com.android.feature.attendance.domain.usecase.ClockIntegrity
import com.android.feature.attendance.util.DeviceClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class AttendanceClockChangeReceiver : BroadcastReceiver(), KoinComponent {

    private val queueStore: AttendanceOfflineQueueStore by inject()
    private val deviceClock: DeviceClock by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_TIME_CHANGED) return

        // Clock changes arrive for every account, so mark all queued punches, not only the signed-in one.
        val now = deviceClock.read()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                queueStore.markClockChanged { entry ->
                    entry.tapReading?.let { tap -> ClockIntegrity.hasMoved(tap, now) } ?: false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not mark queued punches after a clock change", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "AttendanceClockChange"
    }
}
