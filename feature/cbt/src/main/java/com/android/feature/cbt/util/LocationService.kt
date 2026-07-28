package com.android.feature.cbt.util

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Raw device fix for exam location reporting (AND-53) — unlike `feature/attendance`'s
 *  `LocationData`, this carries no mock/accuracy verdict: a wrong or fake position here just
 *  shows the committee a wrong dot on their monitoring view, it never gates anything. */
data class ExamLocation(val latitude: Double, val longitude: Double)

/** Duplicated from `feature/attendance/util/LocationService` (this codebase's per-feature
 *  duplication convention — `:feature:cbt` may only depend on `:core:*`), trimmed to just the
 *  fix itself: no mock-detection or accuracy gate, since a periodic live-position report has
 *  nothing to enforce, unlike attendance's clock-in integrity check. */
class LocationService(context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): ExamLocation? = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val cancellationToken = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationToken.cancel() }

            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationToken.token,
            ).addOnSuccessListener { location ->
                continuation.resume(location?.let { ExamLocation(it.latitude, it.longitude) })
            }.addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
    }
}
