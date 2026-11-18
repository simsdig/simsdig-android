package com.android.feature.cbt.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import androidx.core.location.LocationCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class ExamLocation(val latitude: Double, val longitude: Double, val isMock: Boolean = false)

class LocationService(context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    suspend fun getCurrentLocation(timeoutMs: Long = TIMEOUT_MS): ExamLocation? =
        currentFix(Priority.PRIORITY_HIGH_ACCURACY, timeoutMs)

    /**
     * The position a location-required start must carry (SG-502). Any current position satisfies Core, so a
     * recent one the phone already holds goes first, then a GPS fix, then the network one for a classroom
     * where GPS does not come in. An old last-known position is never sent: it may be somewhere else.
     */
    suspend fun getStartLocation(): ExamLocation? =
        recentLastKnownFix()
            ?: currentFix(Priority.PRIORITY_HIGH_ACCURACY, START_PRECISE_TIMEOUT_MS)
            ?: currentFix(Priority.PRIORITY_BALANCED_POWER_ACCURACY, START_COARSE_TIMEOUT_MS)

    @SuppressLint("MissingPermission")
    private suspend fun currentFix(priority: Int, timeoutMs: Long): ExamLocation? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
            val cancellationToken = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationToken.cancel() }

            fusedLocationClient.getCurrentLocation(priority, cancellationToken.token)
                .addOnSuccessListener { location -> continuation.resume(location?.toExamLocation()) }
                .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun recentLastKnownFix(): ExamLocation? = withTimeoutOrNull(LAST_KNOWN_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    continuation.resume(location?.takeIf { it.ageMs() <= MAX_LAST_KNOWN_AGE_MS }?.toExamLocation())
                }
                .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        }
    }

    private fun Location.ageMs(): Long =
        (SystemClock.elapsedRealtimeNanos() - LocationCompat.getElapsedRealtimeNanos(this)) / 1_000_000

    private fun Location.toExamLocation() = ExamLocation(latitude, longitude, isMock = LocationCompat.isMock(this))

    companion object {
        private const val TIMEOUT_MS = 15_000L
        private const val START_PRECISE_TIMEOUT_MS = 8_000L
        private const val START_COARSE_TIMEOUT_MS = 5_000L
        private const val LAST_KNOWN_TIMEOUT_MS = 2_000L
        private const val MAX_LAST_KNOWN_AGE_MS = 2 * 60_000L
    }
}
