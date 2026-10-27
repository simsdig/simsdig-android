package com.android.feature.attendance.worker

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * A queued tap only counts if it reaches the server before its day ends (KB SG-A-12 rule 86), which can be
 * an hour after the tap. WorkManager's own backoff grows to five hours, so the delay is capped here instead.
 */
class AttendanceOfflineScheduler(private val context: Context) {

    companion object {
        private const val UNIQUE_WORK_NAME = "attendance_offline_punch_replay"
        private const val FIRST_BACKOFF_SECONDS = 30L

        /** Attempts after which the next exponential delay (30 s doubled) would pass [MAX_RETRY_DELAY_MILLIS]. */
        internal const val MAX_BACKOFF_ATTEMPTS = 5
        internal val MAX_RETRY_DELAY_MILLIS = TimeUnit.MINUTES.toMillis(15)
    }

    /**
     * Sends the queue as soon as the network allows. An attempt waiting out its backoff is replaced so it
     * runs now; a running one keeps going and this one follows it, since it may have read the queue already.
     */
    suspend fun scheduleReplay(delayMillis: Long = 0L) {
        val workManager = WorkManager.getInstance(context)
        val isRunning = runCatching { workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_WORK_NAME).first() }
            .getOrDefault(emptyList())
            .any { it.state == WorkInfo.State.RUNNING }

        val request = OneTimeWorkRequestBuilder<AttendancePunchWorker>()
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

        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            if (isRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
