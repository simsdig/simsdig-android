package com.android.core.common.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class SchoolTimeZoneTest {

    private var school: String? = SCHOOL_A
    private val schoolTimeZone = SchoolTimeZone(school = { school })

    @Test
    fun `before any zone arrives it is Makassar, as Core's own fallback`() {
        assertEquals(ZoneId.of("Asia/Makassar"), schoolTimeZone.zone())
    }

    @Test
    fun `the zone the school sent is the one read`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")

        assertEquals(ZoneId.of("Asia/Jakarta"), schoolTimeZone.zone())
    }

    @Test
    fun `a later zone replaces the earlier one`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")
        schoolTimeZone.onSchoolZone("Asia/Jayapura")

        assertEquals(ZoneId.of("Asia/Jayapura"), schoolTimeZone.zone())
    }

    @Test
    fun `a missing, blank or unknown zone keeps what was heard before`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")

        schoolTimeZone.onSchoolZone(null)
        schoolTimeZone.onSchoolZone(" ")
        schoolTimeZone.onSchoolZone("Bukan/Zona")

        assertEquals(ZoneId.of("Asia/Jakarta"), schoolTimeZone.zone())
    }

    @Test
    fun `another school does not inherit the previous school's zone`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")

        school = SCHOOL_B

        assertEquals(SchoolTimeZone.FALLBACK, schoolTimeZone.zone())
    }

    @Test
    fun `going back to the school the zone came from reads it again`() {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")
        school = SCHOOL_B
        school = SCHOOL_A

        assertEquals(ZoneId.of("Asia/Jakarta"), schoolTimeZone.zone())
    }

    private companion object {
        const val SCHOOL_A = "https://sman1.example.sch.id/"
        const val SCHOOL_B = "https://sman2.example.sch.id/"
    }
}
