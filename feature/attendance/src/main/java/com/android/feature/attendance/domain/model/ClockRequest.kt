package com.android.feature.attendance.domain.model

data class ClockRequest(
    val method: String = AttendanceMethod.GPS.name,
    val lat: Double? = null,
    val lng: Double? = null,
    val memo: String? = null,
    val photoUrl: String? = null,
    val status: AttendanceStatus? = null // For outside-zone clock-in: Izin or Dinas
)
