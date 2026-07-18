package com.android.feature.attendance.util

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.location.LocationCompat
import com.android.core.common.Resource
import com.android.feature.attendance.domain.model.LocationData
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
                            timestamp = location.time,
                            isMock = LocationCompat.isMock(location)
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
            result.isMock -> Resource.Error(MOCK_LOCATION_ERROR_MESSAGE, result)
            !result.isAccuracySufficient -> Resource.Error(
                "Akurasi lokasi kurang memadai (${result.accuracy.toInt()}m). " +
                        "Pastikan Anda berada di area terbuka dan GPS aktif, lalu coba lagi.",
                result
            )
            else -> Resource.Success(result)
        }
    }

    companion object {
        const val MOCK_LOCATION_ERROR_MESSAGE =
            "Fake GPS terdeteksi. Nonaktifkan aplikasi lokasi palsu lalu coba lagi."
        private const val TIMEOUT_MS = 15_000L
    }
}
