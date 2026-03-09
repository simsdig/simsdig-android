package com.android.domain.model.attendance

data class ClockRequest(
    val method: String = AttendanceMethod.GPS.name,
    val lat: Double? = null,
    val lng: Double? = null,
    val memo: String? = null,
    val photoUrl: String? = null
)
