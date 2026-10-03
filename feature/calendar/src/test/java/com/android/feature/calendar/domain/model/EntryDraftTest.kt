package com.android.feature.calendar.domain.model

import com.android.feature.calendar.GURU
import com.android.feature.calendar.SISWA
import com.android.feature.calendar.TODAY
import com.android.feature.calendar.draft
import com.android.feature.calendar.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The PATCH carries only what changed, because the server merges it over what it stores and decides
 * from the fields present whether anybody's holiday moves (rule 25). Sending an untouched date or
 * target would turn a title fix on a started holiday into a change the server refuses.
 */
class EntryDraftTest {

    private val stored = entry(
        title = "Libur Semester Ganjil",
        description = "Libur akhir semester.",
        start = TODAY,
        end = TODAY.plusDays(3),
        target = EntryTarget(allGroups = false, groups = listOf(SISWA, GURU)),
    )

    private fun same() = draft(
        title = stored.title,
        description = stored.description.orEmpty(),
        start = stored.startDate,
        end = stored.endDate,
        allGroups = false,
        groupIds = setOf(SISWA.id, GURU.id),
    )

    @Test
    fun `an untouched form changes nothing`() {
        assertTrue(same().changesFrom(stored).isEmpty)
    }

    @Test
    fun `a title edit sends the title alone and moves no date`() {
        val changes = same().copy(title = "Libur Akhir Semester").changesFrom(stored)

        assertEquals(EntryChanges(title = "Libur Akhir Semester"), changes)
        assertFalse(changes.movesDates)
    }

    @Test
    fun `a cleared description travels as an empty string, which the server stores as none`() {
        val changes = same().copy(description = "  ").changesFrom(stored)

        assertEquals("", changes.description)
    }

    @Test
    fun `the same groups in another order are no change`() {
        assertNull(same().copy(groupIds = setOf(GURU.id, SISWA.id)).changesFrom(stored).target)
    }

    @Test
    fun `turning to Semua sends the target, without ids`() {
        val changes = same().copy(allGroups = true, groupIds = emptySet()).changesFrom(stored)

        assertEquals(TargetChange(allGroups = true, groupIds = emptySet()), changes.target)
        assertTrue(changes.movesDates)
    }

    @Test
    fun `a Libur turned into a Kegiatan sends the kind and no target, which the server drops`() {
        val changes = same().copy(kind = EntryKind.EVENT).changesFrom(stored)

        assertEquals(EntryKind.EVENT, changes.kind)
        assertNull(changes.target)
    }

    @Test
    fun `a Kegiatan turned into a Libur must send the target it now needs`() {
        val event = entry(kind = EntryKind.EVENT, title = "Class Meeting")

        val changes = draft(title = "Class Meeting", allGroups = true).changesFrom(event)

        assertEquals(EntryKind.HOLIDAY, changes.kind)
        assertEquals(TargetChange(allGroups = true, groupIds = emptySet()), changes.target)
    }

    @Test
    fun `a moved end date sends that date alone`() {
        val changes = same().copy(endDate = TODAY.plusDays(5)).changesFrom(stored)

        assertEquals(EntryChanges(endDate = TODAY.plusDays(5)), changes)
        assertTrue(changes.movesDates)
    }
}
