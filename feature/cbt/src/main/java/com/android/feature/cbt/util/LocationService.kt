package com.android.feature.cbt.util

import android.annotation.SuppressLint
import android.content.Context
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

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(timeoutMs: Long = TIMEOUT_MS): ExamLocation? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
            val cancellationToken = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationToken.cancel() }

            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationToken.token,
            ).addOnSuccessListener { location ->
                continuation.resume(
                    location?.let {
                        ExamLocation(it.latitude, it.longitude, isMock = LocationCompat.isMock(it))
                    },
                )
            }.addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    companion object {
        private const val TIMEOUT_MS = 15_000L

        const val START_TIMEOUT_MS = 3_000L
    }
}
