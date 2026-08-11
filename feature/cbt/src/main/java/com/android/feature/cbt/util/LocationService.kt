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

/** Device fix for exam location reporting (AND-53). [isMock] carries the simulated-position
 *  verdict the integrity layer acts on (AND-59); unlike `feature/attendance`'s `LocationData`
 *  there is still no accuracy gate — a coarse fix is a fine dot on the committee's monitoring
 *  view, whereas a fabricated one is a violation. */
data class ExamLocation(val latitude: Double, val longitude: Double, val isMock: Boolean = false)

/** Duplicated from `feature/attendance/util/LocationService` (this codebase's per-feature
 *  duplication convention — `:feature:cbt` may only depend on `:core:*`), trimmed to the fix plus
 *  its mock verdict: no accuracy gate, since a periodic live-position report has nothing to
 *  enforce there, unlike attendance's clock-in integrity check. */
class LocationService(context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    /**
     * A fix, or null when none arrives inside [timeoutMs] (or permission was never granted — the
     * client resolves to null rather than throwing).
     *
     * The default suits the periodic report, which is on its own five-minute tick and loses nothing
     * by waiting. The start path passes [START_TIMEOUT_MS] instead: since CR-706 no surface refuses
     * a start for a missing fix, so the coordinate is opportunistic there, and making a student in a
     * room with poor reception watch a spinner for fifteen seconds would reintroduce the delay the
     * removed gate used to impose — for a sample the runner re-reports on mount anyway.
     */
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
                        // LocationCompat, not Location.isMock(): that platform method only exists
                        // from API 31 and this module's minSdk is 29 — the compat call delegates to
                        // it on 31+ and falls back to isFromMockProvider() below that.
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

        /** How long a start may wait on an opportunistic fix before going ahead without one. */
        const val START_TIMEOUT_MS = 3_000L
    }
}
