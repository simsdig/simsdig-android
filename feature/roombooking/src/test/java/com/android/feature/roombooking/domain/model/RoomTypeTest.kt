package com.android.feature.roombooking.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The badge on a room card. Unlike the two booking statuses, the fallback here is a real category —
 * `OTHER` / "Lainnya" — so a room whose type this client has never heard of is still bookable and
 * still visible, just filed under something vague.
 */
class RoomTypeTest {

    @Test
    fun `every type the server sends is recognised`() {
        assertEquals(RoomType.CLASSROOM, RoomType.fromApiKey("CLASSROOM"))
        assertEquals(RoomType.PRINCIPAL_TEACHER_ROOM, RoomType.fromApiKey("PRINCIPAL_TEACHER_ROOM"))
        assertEquals(RoomType.LABORATORY, RoomType.fromApiKey("LABORATORY"))
        assertEquals(RoomType.LIBRARY, RoomType.fromApiKey("LIBRARY"))
        assertEquals(RoomType.RESTROOM, RoomType.fromApiKey("RESTROOM"))
        assertEquals(RoomType.SUPPORTING_ROOM, RoomType.fromApiKey("SUPPORTING_ROOM"))
    }

    @Test
    fun `case and padding do not change the badge`() {
        assertEquals(RoomType.LABORATORY, RoomType.fromApiKey("laboratory"))
        assertEquals(RoomType.LIBRARY, RoomType.fromApiKey("  Library  "))
        assertEquals(RoomType.PRINCIPAL_TEACHER_ROOM, RoomType.fromApiKey("\nprincipal_teacher_room\t"))
    }

    /** A room is never dropped over its type: an unrecognised one is simply "Lainnya". */
    @Test
    fun `anything else lands on OTHER`() {
        assertEquals(RoomType.OTHER, RoomType.fromApiKey(null))
        assertEquals(RoomType.OTHER, RoomType.fromApiKey(""))
        assertEquals(RoomType.OTHER, RoomType.fromApiKey("   "))
        assertEquals(RoomType.OTHER, RoomType.fromApiKey("GREENHOUSE"))
        // A hyphen where the server uses an underscore is a different string entirely.
        assertEquals(RoomType.OTHER, RoomType.fromApiKey("SUPPORTING-ROOM"))
    }

    @Test
    fun `every type has Indonesian copy on its badge`() {
        assertEquals("Ruang Kelas", RoomType.CLASSROOM.label)
        assertEquals("Ruang Guru", RoomType.PRINCIPAL_TEACHER_ROOM.label)
        assertEquals("Laboratorium", RoomType.LABORATORY.label)
        assertEquals("Perpustakaan", RoomType.LIBRARY.label)
        assertEquals("Toilet", RoomType.RESTROOM.label)
        assertEquals("Ruang Penunjang", RoomType.SUPPORTING_ROOM.label)
        assertEquals("Lainnya", RoomType.OTHER.label)
    }

    @Test
    fun `no badge is ever left blank`() {
        RoomType.entries.forEach { type ->
            assertTrue("$type must have a label", type.label.isNotBlank())
        }
    }

    @Test
    fun `every entry parses back from its own name`() {
        RoomType.entries.forEach { type ->
            assertEquals(type, RoomType.fromApiKey(type.name))
        }
    }
}
