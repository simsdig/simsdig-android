package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.LocationData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoneDetectorTest {

    private fun square(vararg corners: Pair<Double, Double>) =
        corners.map { (lat, lng) -> GeofencePoint(lat = lat, lng = lng) }

    private fun location(lat: Double, lng: Double) =
        LocationData(latitude = lat, longitude = lng, accuracy = 5f, timestamp = 0L)

    @Test
    fun `point inside a single polygon zone is inside`() {
        val zone = AttendanceZone(
            id = "zone-1",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )

        assertTrue(ZoneDetector.isInsideAnyZone(location(0.5, 0.5), listOf(zone)))
    }

    @Test
    fun `point outside every zone is not inside`() {
        val zone = AttendanceZone(
            id = "zone-1",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )

        assertFalse(ZoneDetector.isInsideAnyZone(location(5.0, 5.0), listOf(zone)))
    }

    @Test
    fun `point inside the second of several zones counts as inside (multi-campus)`() {
        val kampusA = AttendanceZone(
            id = "zone-a",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )
        val kampusB = AttendanceZone(
            id = "zone-b",
            name = "Kampus B",
            points = square(10.0 to 10.0, 10.0 to 11.0, 11.0 to 11.0, 11.0 to 10.0)
        )

        assertTrue(ZoneDetector.isInsideAnyZone(location(10.5, 10.5), listOf(kampusA, kampusB)))
    }

    @Test
    fun `a degenerate zone with fewer than 3 points never matches`() {
        val line = AttendanceZone(id = "zone-1", name = "Line", points = square(0.0 to 0.0, 0.0 to 1.0))

        assertFalse(ZoneDetector.isInsideAnyZone(location(0.0, 0.5), listOf(line)))
    }

    @Test
    fun `empty zone list is never inside`() {
        assertFalse(ZoneDetector.isInsideAnyZone(location(0.5, 0.5), emptyList()))
    }
}
