package com.android.feature.attendance.domain.usecase

import com.android.feature.attendance.domain.model.AttendanceSlot
import com.android.feature.attendance.domain.model.AttendanceZone
import com.android.feature.attendance.domain.model.GeofencePoint
import com.android.feature.attendance.domain.model.PhotoPolicy
import com.android.feature.attendance.domain.model.SlotKind
import com.android.feature.attendance.domain.model.SlotState
import com.android.feature.attendance.domain.model.SlotWindow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The client's copy of the server's geofence test. Its whole job is to agree with the server — a
 * client that decides "inside" differently offers a punch the server then refuses, which is how the
 * card came to say "Di dalam area sekolah" over a check-in that returned CR-170019.
 */
class ZoneDetectorTest {

    private fun square(vararg corners: Pair<Double, Double>) =
        corners.map { (lat, lng) -> GeofencePoint(lat = lat, lng = lng) }

    @Test
    fun `point inside a single polygon zone is inside`() {
        val zone = AttendanceZone(
            id = "zone-1",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )

        assertTrue(ZoneDetector.isInsideAnyZone(latitude = 0.5, longitude = 0.5, zones = listOf(zone)))
    }

    @Test
    fun `point outside every zone is not inside`() {
        val zone = AttendanceZone(
            id = "zone-1",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )

        assertFalse(ZoneDetector.isInsideAnyZone(latitude = 5.0, longitude = 5.0, zones = listOf(zone)))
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

        assertTrue(ZoneDetector.isInsideAnyZone(latitude = 10.5, longitude = 10.5, zones = listOf(kampusA, kampusB)))
    }

    @Test
    fun `a degenerate zone with fewer than 3 points never matches`() {
        val line = AttendanceZone(id = "zone-1", name = "Line", points = square(0.0 to 0.0, 0.0 to 1.0))

        assertFalse(ZoneDetector.isInsideAnyZone(latitude = 0.0, longitude = 0.5, zones = listOf(line)))
    }

    @Test
    fun `empty zone list is never inside`() {
        assertFalse(ZoneDetector.isInsideAnyZone(latitude = 0.5, longitude = 0.5, zones = emptyList()))
    }

    @Test
    fun `a point just outside the edge is outside, however accurate the fix was`() {
        val zone = AttendanceZone(
            id = "zone-1",
            name = "Kampus A",
            points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
        )
        // ~30m north of the northern edge (1 degree of latitude =~ 111,320m). This used to count as
        // inside, because the fence was widened by the fix's own reported accuracy — so the card said
        // "Di dalam area sekolah" and offered a plain "Masuk" for coordinates the server then refused
        // with CR-170019. The tolerance could never have helped: the punch carries these same
        // coordinates, and the server re-runs this same test on them strictly.
        assertFalse(ZoneDetector.isInsideAnyZone(latitude = 1.00027, longitude = 0.5, zones = listOf(zone)))
    }

    // ---- whether the fence applies at all ------------------------------------

    @Test
    fun `a slot that requires no geofence is not enforced`() {
        assertFalse(ZoneDetector.isGeofenceEnforced(slot(requiresGeofence = false), listOf(zone())))
    }

    @Test
    fun `a school with no zones drawn is not enforced either`() {
        // The server accepts a punch from anywhere when it has no zone to match against, so
        // demanding a status here would record an ordinary present day as Izin.
        assertFalse(ZoneDetector.isGeofenceEnforced(slot(requiresGeofence = true), emptyList()))
    }

    @Test
    fun `a geofenced slot with zones drawn is enforced`() {
        assertTrue(ZoneDetector.isGeofenceEnforced(slot(requiresGeofence = true), listOf(zone())))
    }

    @Test
    fun `no slot at all is not enforced`() {
        assertFalse(ZoneDetector.isGeofenceEnforced(null, listOf(zone())))
    }

    private fun zone() = AttendanceZone(
        id = "zone-1",
        name = "Kampus A",
        points = square(0.0 to 0.0, 0.0 to 1.0, 1.0 to 1.0, 1.0 to 0.0)
    )

    private fun slot(requiresGeofence: Boolean) = AttendanceSlot(
        slotId = "slot-1",
        code = "DAILY",
        label = "Presensi Harian",
        kind = SlotKind.DAILY,
        requiresCheckOut = true,
        requiresGeofence = requiresGeofence,
        photoPolicy = PhotoPolicy.OPTIONAL,
        window = SlotWindow(
            checkInOpenAt = "06:30",
            startAt = "07:00",
            checkInCloseAt = "07:30",
            checkOutOpenAt = "15:00",
            endAt = "15:00",
            checkOutCloseAt = "16:30"
        ),
        state = SlotState.CHECK_IN,
        outcome = null,
        checkInAt = null,
        checkOutAt = null
    )
}
