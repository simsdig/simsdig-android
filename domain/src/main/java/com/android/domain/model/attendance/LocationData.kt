package com.android.domain.model.attendance

data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val timestamp: Long
) {
    val isAccuracySufficient: Boolean get() = accuracy <= MAX_ACCURACY_METERS

    companion object {
        const val MAX_ACCURACY_METERS = 50f
    }
}
