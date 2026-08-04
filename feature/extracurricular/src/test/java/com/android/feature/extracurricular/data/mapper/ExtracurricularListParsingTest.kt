package com.android.feature.extracurricular.data.mapper

import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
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

    private fun parse(json: String) =
        ExtracurricularMappers.toDomainList(gson.fromJson(json, ExtracurricularListResponse::class.java))
}
