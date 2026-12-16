package com.android.feature.violation.ui.create

import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.ui.create.components.filterViolationTypes
import org.junit.Assert.assertEquals
import org.junit.Test

class ViolationTypeFilterTest {

    private val smoking = ViolationType("t1", "08.02 Merokok dilingkungan sekolah", 50)
    private val late = ViolationType("t2", "01.01 Siswa yang terlambat", 2)
    private val theft = ViolationType("t3", "10.04 Murid terbukti mencuri", 80)
    private val types = listOf(theft, smoking, late)

    @Test
    fun `a blank query keeps every type in the server's order`() {
        assertEquals(types, filterViolationTypes(types, "   "))
    }

    @Test
    fun `the query matches the name regardless of case`() {
        assertEquals(listOf(smoking), filterViolationTypes(types, "MEROKOK"))
    }

    @Test
    fun `the code at the start of the name can be searched`() {
        assertEquals(listOf(late), filterViolationTypes(types, "01.01"))
    }

    @Test
    fun `every word must match, in any order`() {
        assertEquals(listOf(theft), filterViolationTypes(types, "mencuri murid"))
        assertEquals(emptyList<ViolationType>(), filterViolationTypes(types, "murid terlambat"))
    }
}
