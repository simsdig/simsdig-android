package com.android.feature.achievement.data.mapper

import com.android.feature.achievement.data.remote.dto.AchievementMemberDto
import com.android.feature.achievement.data.remote.dto.AchievementMemberUserDto
import com.android.feature.achievement.data.remote.dto.AchievementResponse
import com.android.feature.achievement.data.remote.dto.AchievementsResponse
import com.android.feature.achievement.data.remote.dto.ResultAchievement
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidateDto
import com.android.feature.achievement.data.remote.dto.TeamMemberCandidatesResponse
import com.android.feature.achievement.domain.model.CreateAchievement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Both directions of the achievement wire format, minus the edit body — that one has its own file,
 * [AchievementUpdateMapperTest], because its three-state certificate field earns the space.
 *
 * The interesting half is what the mapper *drops*. A participant list is the achievement's claim
 * about who won it, so a row with no `user` payload or a blank name is left out rather than rendered
 * as an anonymous participant: the detail screen counts what survives this, and a nameless entry
 * would inflate that count while making a weaker claim than no entry at all.
 */
class AchievementMapperTest {

    // ---- toRequest: filing a new achievement ----

    @Test
    fun `every field of a submission reaches the request`() {
        val request = AchievementMapper.toRequest(
            CreateAchievement(
                participantType = "GROUP",
                memberIds = listOf("user-self", "user-2"),
                type = "SAINS",
                level = "NASIONAL",
                name = "Juara 1 OSN",
                date = "2026-05-10T00:00:00.000Z",
                organizer = "Puspresnas",
                rank = 1,
                photoKey = "uploads/foto.jpg",
                photoUrl = "https://cdn.test/foto.jpg",
                attachmentKey = "uploads/sertifikat.pdf",
                attachmentUrl = "https://cdn.test/sertifikat.pdf"
            )
        )

        assertEquals("GROUP", request.participantType)
        assertEquals(listOf("user-self", "user-2"), request.members)
        assertEquals("SAINS", request.type)
        assertEquals("NASIONAL", request.level)
        assertEquals("Juara 1 OSN", request.name)
        assertEquals("2026-05-10T00:00:00.000Z", request.date)
        assertEquals("Puspresnas", request.organizer)
        assertEquals(1, request.rank)
        // Both halves of each pair travel: the key is what Core promotes, the staged url is what it
        // reads the object back from before the promotion (CR-485).
        assertEquals("uploads/foto.jpg", request.photoKey)
        assertEquals("https://cdn.test/foto.jpg", request.photoUrl)
        assertEquals("uploads/sertifikat.pdf", request.attachmentKey)
        assertEquals("https://cdn.test/sertifikat.pdf", request.attachmentUrl)
    }

    /**
     * 0 is a rank, not a blank — "this award carries no placement". It has to arrive as the integer
     * 0 rather than being dropped as falsy, or the server refuses a required field.
     */
    @Test
    fun `a no-placement award sends rank zero rather than nothing`() {
        val request = AchievementMapper.toRequest(submission(rank = 0))

        assertEquals(0, request.rank)
    }

    @Test
    fun `an achievement with no files sends neither key nor url`() {
        val request = AchievementMapper.toRequest(submission())

        assertNull(request.photoKey)
        assertNull(request.photoUrl)
        assertNull(request.attachmentKey)
        assertNull(request.attachmentUrl)
    }

    @Test
    fun `a school award sends an empty member list, not a missing one`() {
        val request = AchievementMapper.toRequest(
            submission(participantType = "SCHOOL", memberIds = emptyList())
        )

        assertEquals(emptyList<String>(), request.members)
    }

    // ---- toDomainList / toDomain ----

    @Test
    fun `a list response is mapped row for row`() {
        val achievements = AchievementMapper.toDomainList(
            AchievementsResponse(success = true, result = listOf(dto("ach-1"), dto("ach-2")))
        )

        assertEquals(listOf("ach-1", "ach-2"), achievements.map { it.id })
        assertEquals("Juara 1 OSN", achievements.first().name)
        assertEquals("PROVINSI", achievements.first().level)
        assertEquals("PENDING", achievements.first().status)
    }

    /** An account with no prestasi yet is an empty screen, not a failure to read one. */
    @Test
    fun `a list response with no result is an empty list`() {
        assertEquals(
            emptyList<Any>(),
            AchievementMapper.toDomainList(AchievementsResponse(success = true, result = null))
        )
    }

    @Test
    fun `every stored field survives the trip to the domain`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(success = true, result = dto("ach-1").copy(rejectionNote = "Sertifikat buram"))
        )!!

        assertEquals("ach-1", achievement.id)
        assertEquals("INDIVIDUAL", achievement.participantType)
        assertEquals("user-self", achievement.submittedById)
        assertEquals("2026-05-10T00:00:00.000Z", achievement.date)
        assertEquals(1, achievement.rank)
        assertEquals("uploads/foto.jpg", achievement.photoKey)
        assertEquals("uploads/sertifikat.pdf", achievement.attachmentKey)
        assertEquals("Sertifikat buram", achievement.rejectionNote)
    }

    /**
     * Null rather than a blank `Achievement`: this is exactly what the repository turns into
     * `PARSE_ERROR`, and a half-empty record on screen would look like a real one.
     */
    @Test
    fun `a detail response with no result maps to nothing at all`() {
        assertNull(AchievementMapper.toDomain(AchievementResponse(success = true, result = null)))
    }

    // ---- the participant list ----

    @Test
    fun `a participant is identified by their user id, not by the join row's`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(
                success = true,
                result = dto("ach-1").copy(
                    members = listOf(
                        AchievementMemberDto(
                            id = "member-row-1",
                            user = AchievementMemberUserDto(id = "user-2", name = "Rani", image = "https://cdn.test/rani.png")
                        )
                    )
                )
            )
        )!!

        val member = achievement.members.single()
        assertEquals("user-2", member.id)
        assertEquals("Rani", member.name)
        assertEquals("https://cdn.test/rani.png", member.imageUrl)
    }

    @Test
    fun `a member row carrying no user payload is dropped rather than rendered nameless`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(
                success = true,
                result = dto("ach-1").copy(
                    members = listOf(
                        AchievementMemberDto(id = "member-row-1", user = null),
                        AchievementMemberDto(
                            id = "member-row-2",
                            user = AchievementMemberUserDto(id = "user-2", name = "Rani")
                        )
                    )
                )
            )
        )!!

        assertEquals(listOf("Rani"), achievement.members.map { it.name })
    }

    @Test
    fun `a member whose name is blank is dropped the same way`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(
                success = true,
                result = dto("ach-1").copy(
                    members = listOf(
                        AchievementMemberDto(id = "m1", user = AchievementMemberUserDto(id = "user-3", name = "   ")),
                        AchievementMemberDto(id = "m2", user = AchievementMemberUserDto(id = "user-4", name = null)),
                        AchievementMemberDto(id = "m3", user = AchievementMemberUserDto(id = "user-2", name = "Rani"))
                    )
                )
            )
        )!!

        assertEquals(1, achievement.members.size)
        assertEquals("Rani", achievement.members.single().name)
    }

    @Test
    fun `a null entry inside the members array does not take the read down with it`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(success = true, result = dto("ach-1").copy(members = listOf(null)))
        )!!

        assertEquals(emptyList<Any>(), achievement.members)
    }

    @Test
    fun `a school award arrives with no members and stays that way`() {
        val achievement = AchievementMapper.toDomain(
            AchievementResponse(
                success = true,
                result = dto("ach-1").copy(participantType = "SCHOOL", members = null)
            )
        )!!

        assertEquals("SCHOOL", achievement.participantType)
        assertEquals(emptyList<Any>(), achievement.members)
    }

    // ---- toTeamMemberCandidates ----

    @Test
    fun `the picker's candidates are mapped by id and name`() {
        val candidates = AchievementMapper.toTeamMemberCandidates(
            TeamMemberCandidatesResponse(
                success = true,
                result = listOf(
                    TeamMemberCandidateDto(id = "user-2", name = "Rani", image = "https://cdn.test/rani.png"),
                    TeamMemberCandidateDto(id = "user-3", name = "Bagas")
                )
            )
        )

        assertEquals(listOf("user-2", "user-3"), candidates.map { it.id })
        assertEquals(listOf("Rani", "Bagas"), candidates.map { it.name })
        assertEquals("https://cdn.test/rani.png", candidates.first().image)
    }

    /**
     * A candidate the form cannot address or cannot label is no candidate at all: picking a nameless
     * row would put an unidentifiable teammate on someone's achievement.
     */
    @Test
    fun `a candidate with no id or no usable name is left out of the picker`() {
        val candidates = AchievementMapper.toTeamMemberCandidates(
            TeamMemberCandidatesResponse(
                success = true,
                result = listOf(
                    TeamMemberCandidateDto(id = null, name = "Tanpa Id"),
                    TeamMemberCandidateDto(id = "user-3", name = null),
                    TeamMemberCandidateDto(id = "user-4", name = "  "),
                    null,
                    TeamMemberCandidateDto(id = "user-2", name = "Rani")
                )
            )
        )

        assertEquals(listOf("user-2"), candidates.map { it.id })
    }

    @Test
    fun `a candidates response with no result is an empty picker`() {
        assertTrue(
            AchievementMapper.toTeamMemberCandidates(
                TeamMemberCandidatesResponse(success = true, result = null)
            ).isEmpty()
        )
    }

    // ---- helpers ----

    private fun submission(
        participantType: String = "INDIVIDUAL",
        memberIds: List<String> = listOf("user-self"),
        rank: Int = 1
    ) = CreateAchievement(
        participantType = participantType,
        memberIds = memberIds,
        type = "SAINS",
        level = "PROVINSI",
        name = "Juara 1 OSN",
        date = "2026-05-10T00:00:00.000Z",
        organizer = "Dinas Pendidikan Provinsi",
        rank = rank
    )

    private fun dto(id: String) = ResultAchievement(
        id = id,
        name = "Juara 1 OSN",
        participantType = "INDIVIDUAL",
        submittedById = "user-self",
        members = listOf(
            AchievementMemberDto(
                id = "member-row-1",
                user = AchievementMemberUserDto(id = "user-self", name = "Fauzan")
            )
        ),
        type = "SAINS",
        level = "PROVINSI",
        date = "2026-05-10T00:00:00.000Z",
        organizer = "Dinas Pendidikan Provinsi",
        rank = 1,
        photoUrl = "https://cdn.test/foto.jpg",
        photoKey = "uploads/foto.jpg",
        attachmentUrl = "https://cdn.test/sertifikat.pdf",
        attachmentKey = "uploads/sertifikat.pdf",
        status = "PENDING"
    )
}
