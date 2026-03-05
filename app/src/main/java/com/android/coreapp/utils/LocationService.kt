package com.android.coreapp.utils

import android.annotation.SuppressLint
import android.content.Context
import com.android.domain.common.Resource
import com.android.domain.model.attendance.LocationData
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class LocationService(context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Resource<LocationData> {
        val result = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val cancellationToken = CancellationTokenSource()

                continuation.invokeOnCancellation {
                    cancellationToken.cancel()
                }

                fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationToken.token
                ).addOnSuccessListener { location ->
                    if (location != null) {
                        val locationData = LocationData(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracy = location.accuracy,
                            timestamp = location.time
                        )
                        continuation.resume(locationData)
                    } else {
                        continuation.resume(null)
                    }
                }.addOnFailureListener {
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        }

        return when {
            result == null -> Resource.Error("Tidak dapat mengambil lokasi. Pastikan GPS aktif dan coba lagi.")
            !result.isAccuracySufficient -> Resource.Error(
                "Akurasi lokasi kurang memadai (${result.accuracy.toInt()}m). " +
                        "Pastikan Anda berada di area terbuka dan GPS aktif, lalu coba lagi.",
                result
            )
            else -> Resource.Success(result)
        }
    }

    companion object {
        private const val TIMEOUT_MS = 15_000L
    }
}
