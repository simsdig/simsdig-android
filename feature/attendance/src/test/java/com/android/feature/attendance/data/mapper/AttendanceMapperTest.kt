package com.android.feature.attendance.data.mapper

import com.android.feature.attendance.data.remote.dto.ClockRequestDto
import com.android.feature.attendance.domain.model.ClockRequest
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttendanceMapperTest {

    private val gson = GsonBuilder()
        .serializeNulls()
        .create()

    @Test
    fun `toRequest serializes location as lat and lng keys`() {
        val clockRequest = ClockRequest(
            method = "GPS",
            lat = -6.200000,
            lng = 106.816666,
            memo = null,
            photoUrl = null,
            status = null
        )

        val dto = AttendanceMapper.toRequest(clockRequest)
        val json = gson.toJsonTree(dto).asJsonObject

        assertEquals(-6.200000, json.get("lat").asDouble, 0.000001)
        assertEquals(106.816666, json.get("lng").asDouble, 0.000001)
        assertNull(json.get("latitude"))
        assertNull(json.get("longitude"))
    }

    @Test
    fun `toRequest maps method, memo and status correctly`() {
        val clockRequest = ClockRequest(
            method = "GPS",
            lat = -6.2,
            lng = 106.8,
            memo = "test memo",
            photoUrl = "https://example.com/photo.jpg",
            status = null
        )

        val dto = AttendanceMapper.toRequest(clockRequest)

        assertEquals("GPS", dto.method)
        assertEquals(-6.2, dto.latitude!!, 0.000001)
        assertEquals(106.8, dto.longitude!!, 0.000001)
        assertEquals("test memo", dto.memo)
        assertEquals("https://example.com/photo.jpg", dto.image)
        assertNull(dto.status)
    }

    @Test
    fun `toRequest serializes null location as null lat and lng`() {
        val clockRequest = ClockRequest(
            method = "GPS",
            lat = null,
            lng = null,
            memo = null,
            photoUrl = null,
            status = null
        )

        val dto: ClockRequestDto = AttendanceMapper.toRequest(clockRequest)
        val json = gson.toJsonTree(dto).asJsonObject

        assert(json.get("lat").isJsonNull)
        assert(json.get("lng").isJsonNull)
    }
}
