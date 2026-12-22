package com.android.feature.violation.domain

import com.android.feature.violation.data.mapper.ViolationMapper
import com.android.feature.violation.data.remote.dto.OwnViolationPointsDto
import com.android.feature.violation.domain.model.OwnViolationPoints
import com.android.feature.violation.domain.model.PointBand
import com.android.feature.violation.domain.model.PointTone
import com.android.feature.violation.ownPointsResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OwnViolationPointsTest {

    private fun points(total: Int) = OwnViolationPoints(totalPoints = total, limit = 100)

    @Test
    fun `the status band matches the web at 0, 79, 80 and 100 points`() {
        assertEquals(PointBand.SAFE, points(0).band)
        assertEquals(PointBand.SAFE, points(79).band)
        assertEquals(PointBand.NEAR_LIMIT, points(80).band)
        assertEquals(PointBand.AT_LIMIT, points(100).band)
    }

    @Test
    fun `the total is coloured on the web's finer scale`() {
        assertEquals(PointTone.CLEAN, points(0).tone)
        assertEquals(PointTone.SOME, points(49).tone)
        assertEquals(PointTone.HALF, points(50).tone)
        assertEquals(PointTone.AT_LIMIT, points(100).tone)
    }

    @Test
    fun `the bar fills to the share of the cap and no further`() {
        assertEquals(0f, points(0).progress)
        assertEquals(0.25f, points(25).progress)
        assertEquals(1f, points(130).progress)
    }

    @Test
    fun `the mapper reads Core's payload`() {
        assertEquals(points(25), ViolationMapper.toOwnPoints(ownPointsResponse().result))
    }

    @Test
    fun `a missing cap falls back to Core's lifetime cap and a missing total maps to nothing`() {
        assertEquals(points(10), ViolationMapper.toOwnPoints(OwnViolationPointsDto(totalPoints = 10, limit = null)))
        assertEquals(points(10), ViolationMapper.toOwnPoints(OwnViolationPointsDto(totalPoints = 10, limit = 0)))
        assertNull(ViolationMapper.toOwnPoints(OwnViolationPointsDto(totalPoints = null, limit = 100)))
        assertNull(ViolationMapper.toOwnPoints(null))
    }
}
