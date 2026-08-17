package com.android.feature.achievement.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `participantType` gained `SCHOOL` after this app shipped (CR-732), and the old decode answered
 * every value it did not know with `INDIVIDUAL` — so a school award would have claimed exactly one
 * winner. Both halves of the fix are pinned here: the value is named, and anything still unnamed
 * decodes to something honest rather than to a plausible wrong answer (AND-104).
 */
class ParticipantTypeTest {

    @Test
    fun `the three server values decode to themselves`() {
        assertEquals(ParticipantType.INDIVIDUAL, ParticipantType.fromApiKey("INDIVIDUAL"))
        assertEquals(ParticipantType.TEAM, ParticipantType.fromApiKey("GROUP"))
        assertEquals(ParticipantType.SCHOOL, ParticipantType.fromApiKey("SCHOOL"))
    }

    @Test
    fun `a value added after this build decodes to UNKNOWN, not to INDIVIDUAL`() {
        assertEquals(ParticipantType.UNKNOWN, ParticipantType.fromApiKey("ALUMNI"))
        assertEquals(ParticipantType.UNKNOWN, ParticipantType.fromApiKey(null))
        assertEquals(ParticipantType.UNKNOWN, ParticipantType.fromApiKey(""))
    }

    @Test
    fun `only individual and group carry a participant list`() {
        assertTrue(ParticipantType.INDIVIDUAL.hasParticipants)
        assertTrue(ParticipantType.TEAM.hasParticipants)
        // A school award has no participants at all, so a screen must not render the section.
        assertFalse(ParticipantType.SCHOOL.hasParticipants)
        assertFalse(ParticipantType.UNKNOWN.hasParticipants)
    }

    @Test
    fun `UNKNOWN is never offered in a form`() {
        assertFalse(ParticipantType.UNKNOWN in ParticipantType.selectable)
        assertEquals(
            listOf(ParticipantType.INDIVIDUAL, ParticipantType.TEAM, ParticipantType.SCHOOL),
            ParticipantType.selectable,
        )
    }
}
