package com.android.feature.achievement.ui.detail

import com.android.feature.achievement.achievement
import com.android.feature.achievement.domain.model.AchievementLevel
import com.android.feature.achievement.domain.model.AchievementMember
import com.android.feature.achievement.domain.model.AchievementType
import com.android.feature.achievement.domain.model.ParticipantType
import com.android.feature.achievement.ui.AchievementUiMapper
import com.android.feature.achievement.ui.components.AchievementStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whether the detail screen renders a participant section at all.
 *
 * A school award has no winner to name (CR-732), so the section is left out entirely rather than
 * shown empty or filled with a placeholder — and the same holds for a participant type this build
 * cannot name, since a build that does not know what the type means cannot claim what its member
 * list means either. The `&&` is load-bearing in both directions, which is why a `SCHOOL` row that
 * arrives *with* names on it is tested rather than assumed impossible: the server has changed what
 * it sends here once already.
 */
class AchievementDetailDataTest {

    @Test
    fun `an individual award with a name shows its participant`() {
        assertTrue(data(ParticipantType.INDIVIDUAL, listOf("Fauzan")).showsParticipants)
    }

    @Test
    fun `a team award shows its participants`() {
        assertTrue(data(ParticipantType.TEAM, listOf("Fauzan", "Rani")).showsParticipants)
    }

    @Test
    fun `a school award hides the section even when names arrive with it`() {
        assertFalse(data(ParticipantType.SCHOOL, listOf("Fauzan", "Rani")).showsParticipants)
    }

    @Test
    fun `a participant type this build cannot name hides it too, names or not`() {
        assertFalse(data(ParticipantType.UNKNOWN, listOf("Fauzan")).showsParticipants)
        assertFalse(data(ParticipantType.UNKNOWN, emptyList()).showsParticipants)
    }

    @Test
    fun `an empty participant list is nothing to render`() {
        assertFalse(data(ParticipantType.INDIVIDUAL, emptyList()).showsParticipants)
        assertFalse(data(ParticipantType.TEAM, emptyList()).showsParticipants)
    }

    /** The same rule, reached the way the screen reaches it — through the mapper, from a stored row. */
    @Test
    fun `a stored school row with participants on it still renders no section`() {
        val detail = AchievementUiMapper.toDetailUiModel(
            achievement(
                participantType = "SCHOOL",
                members = listOf(AchievementMember(id = "user-2", name = "Rani"))
            )
        )

        assertFalse(detail.showsParticipants)
        assertTrue("the names are carried, they are simply not rendered", detail.memberNames.isNotEmpty())
    }

    @Test
    fun `a stored group row does render one`() {
        val detail = AchievementUiMapper.toDetailUiModel(
            achievement(
                participantType = "GROUP",
                members = listOf(
                    AchievementMember(id = "user-self", name = "Fauzan"),
                    AchievementMember(id = "user-2", name = "Rani")
                )
            )
        )

        assertTrue(detail.showsParticipants)
    }

    private fun data(participantType: ParticipantType, memberNames: List<String>) = AchievementDetailData(
        id = "ach-1",
        name = "Juara 1 OSN",
        type = AchievementType.SAINS,
        level = AchievementLevel.PROVINSI,
        participantType = participantType,
        date = "10 Mei 2026",
        organizer = "Dinas Pendidikan Provinsi",
        rankLabel = "Juara 1",
        isRankNone = false,
        memberNames = memberNames,
        photoUrl = null,
        attachmentUrl = null,
        status = AchievementStatus.PENDING,
        rejectionNote = null
    )
}
