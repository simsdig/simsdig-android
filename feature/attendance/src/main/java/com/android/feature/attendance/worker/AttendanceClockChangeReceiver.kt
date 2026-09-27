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

/**
 * Marks queued punches suspicious the moment the phone clock is set (KB SG-A-12 rule 86).
 *
 * The replay checks the clocks too, but only then: someone who sets the clock back, taps offline and
 * sets it right again before the network returns leaves nothing for the replay to see. The system
 * announces every change of the wall clock with `TIME_SET`, which is exempt from the manifest
 * broadcast limits, so the change is caught while it is happening and the flag sticks.
 *
 * A time-zone change is not a clock change — the instant stays the same — so only `TIME_SET` is
 * listened for. Each entry is still judged by [ClockIntegrity.hasMoved], so an automatic network
 * correction of a few seconds does not flag anything.
 */
class AttendanceClockChangeReceiver : BroadcastReceiver(), KoinComponent {

    private val queueStore: AttendanceOfflineQueueStore by inject()
    private val deviceClock: DeviceClock by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_TIME_CHANGED) return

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
