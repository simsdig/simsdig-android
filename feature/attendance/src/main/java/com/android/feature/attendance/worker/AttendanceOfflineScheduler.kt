package com.android.feature.attendance.worker

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * A queued tap only counts if it reaches the server before its day ends (KB SG-A-12 rule 86), which can be
 * an hour after the tap. WorkManager's own backoff grows to five hours, so the delay is capped here instead.
 */
class AttendanceOfflineScheduler(private val context: Context) {

    companion object {
        private const val TAG = "AttendanceOfflineScheduler"
        private const val UNIQUE_WORK_NAME = "attendance_offline_punch_replay"
        private const val FIRST_BACKOFF_SECONDS = 30L

        /** Attempts after which the next exponential delay (30 s doubled) would pass [MAX_RETRY_DELAY_MILLIS]. */
        internal const val MAX_BACKOFF_ATTEMPTS = 5
        internal val MAX_RETRY_DELAY_MILLIS = TimeUnit.MINUTES.toMillis(15)
    }

    /**
     * Sends the queue as soon as the network allows. An attempt waiting out its backoff is replaced so it runs
     * now. A running one is left alone: the worker reads the queue again before it finishes, so it takes the new tap.
     */
    suspend fun scheduleReplay() {
        val workManager = WorkManager.getInstance(context)
        val isRunning = try {
            workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_WORK_NAME).first().any { it.state == WorkInfo.State.RUNNING }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Replay state unavailable, replacing", e)
            false
        }
        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            if (isRunning) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE,
            replayRequest(delayMillis = 0L)
        )
    }

    /** Called by the running worker in place of a retry whose backoff would pass [MAX_RETRY_DELAY_MILLIS]. */
    fun scheduleCappedRetry() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            replayRequest(delayMillis = MAX_RETRY_DELAY_MILLIS)
        )
    }

    private fun replayRequest(delayMillis: Long): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<AttendancePunchWorker>()
            .setConstraints(
                Constraints.Builder()
                    // Validated, so a captive portal or a Wi-Fi without internet does not burn the attempts.
                    .setRequiredNetworkRequest(
                        NetworkRequest.Builder()
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                            .build(),
                        NetworkType.CONNECTED
                    )
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, FIRST_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
}
