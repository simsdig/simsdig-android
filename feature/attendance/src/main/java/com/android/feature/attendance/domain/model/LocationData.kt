package com.android.feature.attendance.domain.model

data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val timestamp: Long,
    val isMock: Boolean = false
) {
    val isAccuracySufficient: Boolean get() = accuracy <= MAX_ACCURACY_METERS

    companion object {
        const val MAX_ACCURACY_METERS = 50f
    }
}
