package com.android.core.assessment.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.SystemClock
import androidx.core.location.LocationCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class AssessmentLocation(val latitude: Double, val longitude: Double, val isMock: Boolean = false)

class LocationService(private val context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    suspend fun getCurrentLocation(timeoutMs: Long = TIMEOUT_MS): AssessmentLocation? =
        if (context.hasLocationPermission()) currentFix(Priority.PRIORITY_HIGH_ACCURACY, timeoutMs) else null

    /**
     * The position a location-required start must carry (SG-502). Any current position satisfies Core, so a
     * recent one the phone already holds goes first, then a GPS fix, then the network one for a classroom
     * where GPS does not come in. An old last-known position is never sent: it may be somewhere else.
     * The reports of a running quiz take it the same way (SG-733). With [refreshMock], a fake position is read
     * again, because a cached one outlives the app that made it (SG-751).
     */
    suspend fun getStartLocation(refreshMock: Boolean = false): AssessmentLocation? {
        if (!context.hasLocationPermission()) return null
        val location = recentLastKnownFix()
            ?: currentFix(Priority.PRIORITY_HIGH_ACCURACY, START_PRECISE_TIMEOUT_MS)
            ?: currentFix(Priority.PRIORITY_BALANCED_POWER_ACCURACY, START_COARSE_TIMEOUT_MS)
        if (!refreshMock || location?.isMock != true) return location
        // With no fresh fix the fake one still counts as fake.
        return currentFix(Priority.PRIORITY_HIGH_ACCURACY, START_PRECISE_TIMEOUT_MS, acceptCached = false)
            ?: currentFix(Priority.PRIORITY_BALANCED_POWER_ACCURACY, START_COARSE_TIMEOUT_MS, acceptCached = false)
            ?: location
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentFix(
        priority: Int,
        timeoutMs: Long,
        acceptCached: Boolean = true,
    ): AssessmentLocation? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
            val cancellationToken = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationToken.cancel() }

            val request = CurrentLocationRequest.Builder()
                .setPriority(priority)
                .apply { if (!acceptCached) setMaxUpdateAgeMillis(0) }
                .build()

            fusedLocationClient.getCurrentLocation(request, cancellationToken.token)
                .addOnSuccessListener { location -> continuation.resume(location?.toAssessmentLocation()) }
                .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun recentLastKnownFix(): AssessmentLocation? = withTimeoutOrNull(LAST_KNOWN_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    continuation.resume(location?.takeIf { it.ageMs() <= MAX_LAST_KNOWN_AGE_MS }?.toAssessmentLocation())
                }
                .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        }
    }

    private fun Location.ageMs(): Long =
        (SystemClock.elapsedRealtimeNanos() - LocationCompat.getElapsedRealtimeNanos(this)) / 1_000_000

    private fun Location.toAssessmentLocation() = AssessmentLocation(latitude, longitude, isMock = LocationCompat.isMock(this))

    companion object {
        private const val TIMEOUT_MS = 15_000L
        private const val START_PRECISE_TIMEOUT_MS = 8_000L
        private const val START_COARSE_TIMEOUT_MS = 5_000L
        private const val LAST_KNOWN_TIMEOUT_MS = 2_000L
        private const val MAX_LAST_KNOWN_AGE_MS = 2 * 60_000L
    }
}
