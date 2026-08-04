package com.android.feature.extracurricular.data.mapper

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The club list is served by two routes with two different projections, and the app reads both:
 * `api/extracurriculars/browse` for a student, and `api/extracurriculars` for an advisor, who is
 * refused by the first one. The browse route hands back a resolved `imageUrl`; the advisor route
 * hands back the record itself, where the same value is a raw storage key called `image` (and the
 * advisor's photo is `advisor.image`, not `advisor.photoUrl`).
 *
 * Every DTO field here is nullable, so reading only one spelling does not fail — it renders a
 * catalogue of clubs with no pictures and advisors with no faces, which is what makes this worth
 * pinning rather than leaving to the next person to notice.
 */
class ExtracurricularListParsingTest {

    private val gson = Gson()

    @Test
    fun `the browse projection keeps resolving as before`() {
        val clubs = parse(
            """
            {
              "success": true,
              "result": [{
                "id": "club-1",
                "slug": "basket",
                "title": "Basket",
                "shortDescription": "Klub basket sekolah",
                "imageUrl": "https://cdn01-sgp.janjianaja.net/core/extracurricular/basket.webp",
                "advisor": { "name": "Pak Budi", "photoUrl": "https://cdn01-sgp.janjianaja.net/core/profile/budi.webp" },
                "schedules": [{ "dayOfWeek": 1, "startTime": "15:00", "endTime": "17:00", "location": "GOR" }]
              }]
            }
            """
        )

        val club = clubs.single()
        assertEquals("https://cdn01-sgp.janjianaja.net/core/extracurricular/basket.webp", club.imageUrl)
        assertEquals("Pak Budi", club.advisorName)
        assertEquals("https://cdn01-sgp.janjianaja.net/core/profile/budi.webp", club.advisorPhotoUrl)
    }

    @Test
    fun `the advisor route's raw record is read too, key spelling and all`() {
        val clubs = parse(
            """
            {
              "success": true,
              "result": [{
                "id": "club-1",
                "slug": "basket",
                "title": "Basket",
                "shortDescription": "Klub basket sekolah",
                "image": "core/extracurricular/1234-abcd/basket.webp",
                "status": "PUBLISHED",
                "advisor": { "id": "user-9", "name": "Pak Budi", "image": "core/profile/1234-abcd/budi.webp" },
                "schedules": [{
                  "id": "sched-1", "extracurricularId": "club-1", "order": 0,
                  "dayOfWeek": 1, "startTime": "15:00", "endTime": "17:00", "location": "GOR"
                }]
              }]
            }
            """
        )

        val club = clubs.single()
        // A storage key is not a URL — the mapper is what turns it into one, so this is the whole
        // point of accepting the second spelling.
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/extracurricular/1234-abcd/basket.webp",
            club.imageUrl
        )
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/profile/1234-abcd/budi.webp",
            club.advisorPhotoUrl
        )
        // The schedule columns ride along on the raw row under the names the DTO already reads.
        assertEquals("Senin", club.schedules.single().dayLabel)
        assertEquals("15:00", club.schedules.single().startTime)
        assertEquals("GOR", club.schedules.single().location)
    }

    @Test
    fun `an unpublished club is marked as one, and only the advisor's list can say so`() {
        val advisorList = parse(
            """
            {
              "success": true,
              "result": [
                { "id": "club-1", "slug": "basket", "title": "Basket", "shortDescription": "", "status": "DRAFT" },
                { "id": "club-2", "slug": "futsal", "title": "Futsal", "shortDescription": "", "status": "PUBLISHED" }
              ]
            }
            """
        )

        assertEquals(listOf(true, false), advisorList.map { it.isDraft })

        // The catalogue is filtered to PUBLISHED before it is sent, so a missing status there is
        // not an unpublished club — it is a route that had no reason to mention it.
        val catalogue = parse(
            """{ "success": true, "result": [{ "id": "club-3", "slug": "voli", "title": "Voli", "shortDescription": "" }] }"""
        )
        assertEquals(listOf(false), catalogue.map { it.isDraft })
    }

    @Test
    fun `the advisor's detail record resolves its images and keeps the review queue apart`() {
        val detail = parseDetail(ADVISOR_RECORD)

        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/extracurricular/1234-abcd/basket.webp",
            detail.imageUrl
        )
        assertEquals("https://cdn01-sgp.janjianaja.net/core/profile/1234-abcd/budi.webp", detail.advisorPhotoUrl)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/extracurricular/1234-abcd/latihan.webp",
            detail.programs.single().imageUrl
        )
        // Nothing is dropped — the management screen is built out of the rows a student's page
        // never sees — but only the approved ones are members of the club.
        assertEquals(listOf("Siti", "Andi", "Rina"), detail.members.map { it.name })
        assertEquals(listOf("Siti"), detail.approvedMembers.map { it.name })
        assertEquals(MemberStatus.PENDING, detail.members[1].status)
        assertEquals("Kuota penuh", detail.members[2].rejectionNote)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/profile/1234-abcd/siti.webp",
            detail.approvedMembers.single().photoUrl
        )
    }

    @Test
    fun `a member who applied through the app is named by their account, not the override columns`() {
        val detail = parseDetail(ADVISOR_RECORD)
        val applicant = detail.members[1]

        // `name`/`photo` are null for a student who joined: the row points at their account and
        // reading only the override columns would have dropped them from the queue entirely.
        assertEquals("Andi", applicant.name)
        assertEquals("https://cdn01-sgp.janjianaja.net/core/profile/1234-abcd/andi.webp", applicant.photoUrl)
        assertEquals("user-2", applicant.userId)
        // The row's own id — without it there is nothing to address an approval to.
        assertEquals("member-2", applicant.id)
    }

    @Test
    fun `the account behind a row outranks the override columns, as it does on the server`() {
        // `addMember` lets a row carry a userId AND a free-text name. `toPublicMember` resolves
        // that with `user?.name ?? row.name`, so the app has to break the tie the same way or the
        // same person reads differently here and on the web.
        val detail = parseDetail(
            """
            {
              "success": true,
              "result": {
                "id": "club-1", "slug": "basket", "title": "Basket", "shortDescription": "",
                "contentHtml": "", "advisorId": "user-9", "advisor": { "id": "user-9", "name": "Pak Budi" },
                "members": [{
                  "id": "member-1", "userId": "user-2",
                  "user": { "id": "user-2", "name": "Andi Pratama", "image": "core/profile/a/andi.webp" },
                  "name": "Andi (ketikan pembina)", "photo": "core/profile/a/typed.webp",
                  "role": "MEMBER", "status": "APPROVED"
                }]
              }
            }
            """
        )

        val member = detail.members.single()
        assertEquals("Andi Pratama", member.name)
        assertEquals("https://cdn01-sgp.janjianaja.net/core/profile/a/andi.webp", member.photoUrl)
    }

    @Test
    fun `the advisor's record says whose club it is, and carries the keys an edit sends back`() {
        val detail = parseDetail(ADVISOR_RECORD)

        assertEquals("user-9", detail.advisorId)
        // A key, not a URL: this is what a PATCH puts back, and sending the resolved URL instead
        // would have the server prefix its CDN host onto an address that already has one.
        assertEquals("core/extracurricular/1234-abcd/latihan.webp", detail.programs.single().imageKey)
    }

    @Test
    fun `a browse detail keeps every member it was given and offers nothing to edit`() {
        val detail = parseDetail(
            """
            {
              "success": true,
              "result": {
                "id": "club-1", "slug": "basket", "title": "Basket", "shortDescription": "",
                "contentHtml": "<p>Tentang klub</p>",
                "imageUrl": "https://cdn01-sgp.janjianaja.net/core/extracurricular/basket.webp",
                "advisor": { "name": "Pak Budi", "photoUrl": null },
                "programs": [{ "title": "Latihan rutin", "description": null, "imageUrl": "https://cdn01-sgp.janjianaja.net/core/extracurricular/latihan.webp" }],
                "members": [
                  { "name": "Siti", "role": "HEAD", "roleLabel": "Ketua", "photoUrl": null },
                  { "name": "Andi", "role": "MEMBER", "roleLabel": null, "photoUrl": null }
                ]
              }
            }
            """
        )

        // The route already filtered them, so an absent status must not be read as "not approved".
        assertEquals(listOf("Siti", "Andi"), detail.approvedMembers.map { it.name })
        // Nothing here identifies the owner or round-trips, which is exactly why this projection
        // cannot open the management screen.
        assertNull(detail.advisorId)
        assertNull(detail.members.first().id)
        assertNull(detail.programs.single().imageKey)
    }

    private fun parse(json: String) =
        ExtracurricularMappers.toDomainList(gson.fromJson(json, ExtracurricularListResponse::class.java))

    private fun parseDetail(json: String) =
        ExtracurricularMappers.toDomain(gson.fromJson(json, ExtracurricularDetailResponse::class.java).result!!)

    private companion object {
        /** `GET api/extracurriculars/{id}` as the pembina receives it. */
        const val ADVISOR_RECORD = """
            {
              "success": true,
              "result": {
                "id": "club-1",
                "slug": "basket",
                "title": "Basket",
                "shortDescription": "Klub basket sekolah",
                "contentHtml": "<p>Tentang klub</p>",
                "image": "core/extracurricular/1234-abcd/basket.webp",
                "advisorId": "user-9",
                "status": "PUBLISHED",
                "advisor": { "id": "user-9", "name": "Pak Budi", "image": "core/profile/1234-abcd/budi.webp" },
                "programs": [{ "title": "Latihan rutin", "description": null, "image": "core/extracurricular/1234-abcd/latihan.webp" }],
                "schedules": [{ "dayOfWeek": 1, "startTime": "15:00", "endTime": "17:00", "location": "GOR" }],
                "members": [
                  {
                    "id": "member-1", "userId": null, "user": null,
                    "name": "Siti", "role": "HEAD", "roleLabel": "Ketua",
                    "photo": "core/profile/1234-abcd/siti.webp", "status": "APPROVED", "rejectionNote": null
                  },
                  {
                    "id": "member-2", "userId": "user-2",
                    "user": { "id": "user-2", "name": "Andi", "image": "core/profile/1234-abcd/andi.webp" },
                    "name": null, "role": "MEMBER", "roleLabel": null,
                    "photo": null, "status": "PENDING", "rejectionNote": null
                  },
                  {
                    "id": "member-3", "userId": "user-3",
                    "user": { "id": "user-3", "name": "Rina", "image": null },
                    "name": null, "role": "MEMBER", "roleLabel": null,
                    "photo": null, "status": "REJECTED", "rejectionNote": "Kuota penuh"
                  }
                ]
              }
            }
        """
    }
}
