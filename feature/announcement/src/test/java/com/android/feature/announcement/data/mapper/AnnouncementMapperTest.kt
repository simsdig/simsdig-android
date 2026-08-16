package com.android.feature.announcement.data.mapper

import com.android.feature.announcement.data.remote.dto.AnnouncementDetailResponse
import com.android.feature.announcement.data.remote.dto.AnnouncementFeedResponse
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `GET api/posts/feed` and `GET api/posts/feed/{slug}`, mapped from the payload Core actually
 * sends (`toFeedPostListItem` / `toFeedPostDetail` in the content service).
 *
 * The one field worth its own assertions is `slug`. The card the reader taps is addressed by slug,
 * not by id, so a slug that arrives empty does not render badly — it renders perfectly and opens
 * nothing. Every other field degrades into a blank line; this one degrades into a dead card.
 */
class AnnouncementMapperTest {

    private val gson = Gson()

    // ---- feed ----

    @Test
    fun `a feed row carries every field the card and the detail route need`() {
        val announcement = feed(
            """
            {
              "success": true,
              "result": [{
                "id": "post-1",
                "slug": "libur-idul-adha-2026",
                "title": "Libur Idul Adha",
                "excerpt": "Sekolah libur pada 27-29 Agustus",
                "coverImageUrl": "https://cdn01-sgp.janjianaja.net/core/post/libur.webp",
                "pinned": true,
                "publishedAt": "2026-08-16T07:00:00.000Z",
                "category": { "id": "cat-1", "slug": "pengumuman", "name": "Pengumuman" },
                "tags": [
                  { "id": "tag-1", "slug": "libur", "name": "Libur" },
                  { "id": "tag-2", "slug": "akademik", "name": "Akademik" }
                ],
                "visibility": "INTERNAL"
              }]
            }
            """
        ).single()

        assertEquals("post-1", announcement.id)
        assertEquals("libur-idul-adha-2026", announcement.slug)
        assertEquals("Libur Idul Adha", announcement.title)
        assertEquals("Sekolah libur pada 27-29 Agustus", announcement.excerpt)
        assertEquals("https://cdn01-sgp.janjianaja.net/core/post/libur.webp", announcement.coverImageUrl)
        assertTrue(announcement.pinned)
        assertEquals("2026-08-16T07:00:00.000Z", announcement.publishedAt)
        assertEquals("Pengumuman", announcement.category?.name)
        assertEquals("pengumuman", announcement.category?.slug)
        assertEquals(listOf("Libur", "Akademik"), announcement.tags.map { it.name })
    }

    /**
     * `visibility` is on every feed row and the app has no use for it. Gson drops unmapped keys, so
     * a field Core adds later is not a parse failure — worth pinning, because the alternative would
     * be a feed that empties itself the day the server grows a column.
     */
    @Test
    fun `a field the app does not read is ignored rather than fatal`() {
        assertEquals(listOf("post-1"), feed(MINIMAL_ROW).map { it.id })
    }

    /**
     * Core declares `excerpt` and `coverImageUrl` nullable, and a row is written by hand in a CMS,
     * so anything else may be missing too. Nothing here may throw and nothing may reach Compose as
     * a null — except the cover, which the card is built to render without.
     */
    @Test
    fun `a row of nothing but nulls still becomes a card`() {
        val announcement = feed(
            """
            {
              "success": true,
              "result": [{
                "id": null, "slug": null, "title": null, "excerpt": null, "coverImageUrl": null,
                "pinned": null, "publishedAt": null, "category": null, "tags": null
              }]
            }
            """
        ).single()

        assertEquals("", announcement.id)
        assertEquals("", announcement.slug)
        assertEquals("", announcement.title)
        assertEquals("", announcement.excerpt)
        assertNull(announcement.coverImageUrl)
        assertEquals(false, announcement.pinned)
        assertEquals("", announcement.publishedAt)
        assertNull(announcement.category)
        assertEquals(emptyList<Any>(), announcement.tags)
    }

    @Test
    fun `a row whose keys are absent altogether is read the same way as a row of nulls`() {
        val announcement = feed("""{ "success": true, "result": [{}] }""").single()

        assertEquals("", announcement.slug)
        assertEquals("", announcement.title)
        assertEquals(false, announcement.pinned)
        assertEquals(emptyList<Any>(), announcement.tags)
    }

    /** A category or tag is a chip on the card; a half-written one must render blank, not "null". */
    @Test
    fun `a category or tag missing its own fields still maps to something printable`() {
        val announcement = feed(
            """
            {
              "success": true,
              "result": [{
                "id": "post-1", "slug": "a",
                "category": { "id": null, "slug": null, "name": null },
                "tags": [{ "id": null, "slug": null, "name": null }]
              }]
            }
            """
        ).single()

        assertEquals("", announcement.category!!.name)
        assertEquals("", announcement.category!!.slug)
        assertEquals("", announcement.category!!.id)
        assertEquals("", announcement.tags.single().name)
        assertEquals("", announcement.tags.single().slug)
        assertEquals("", announcement.tags.single().id)
    }

    @Test
    fun `pinned is read from the payload, not guessed`() {
        val pinnedFlags = feed(
            """
            {
              "success": true,
              "result": [
                { "id": "post-1", "slug": "a", "pinned": true },
                { "id": "post-2", "slug": "b", "pinned": false },
                { "id": "post-3", "slug": "c" }
              ]
            }
            """
        ).map { it.pinned }

        assertEquals(listOf(true, false, false), pinnedFlags)
    }

    @Test
    fun `a feed with no result is an empty list, not a crash`() {
        assertEquals(emptyList<Any>(), feed("""{ "success": true, "result": null }"""))
        assertEquals(emptyList<Any>(), feed("""{ "success": true }"""))
        assertEquals(emptyList<Any>(), feed("""{ "success": true, "result": [] }"""))
    }

    // ---- detail ----

    @Test
    fun `a detail carries its body and attachments on top of the card fields`() {
        val detail = detail(
            """
            {
              "success": true,
              "result": {
                "id": "post-1",
                "slug": "libur-idul-adha-2026",
                "title": "Libur Idul Adha",
                "excerpt": "Sekolah libur pada 27-29 Agustus",
                "coverImageUrl": "https://cdn01-sgp.janjianaja.net/core/post/libur.webp",
                "pinned": true,
                "publishedAt": "2026-08-16T07:00:00.000Z",
                "category": { "id": "cat-1", "slug": "pengumuman", "name": "Pengumuman" },
                "tags": [{ "id": "tag-1", "slug": "libur", "name": "Libur" }],
                "contentHtml": "<p>Kegiatan belajar mengajar diliburkan.</p>",
                "attachments": [
                  { "type": "PHOTO", "url": "https://cdn01-sgp.janjianaja.net/core/post/spanduk.webp" },
                  { "type": "DOCUMENT", "url": "https://cdn01-sgp.janjianaja.net/core/post/surat.pdf" }
                ],
                "visibility": "INTERNAL"
              }
            }
            """
        )!!

        assertEquals("libur-idul-adha-2026", detail.slug)
        assertEquals("<p>Kegiatan belajar mengajar diliburkan.</p>", detail.contentHtml)
        assertEquals(listOf("PHOTO", "DOCUMENT"), detail.attachments.map { it.type })
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/post/surat.pdf",
            detail.attachments.last().url,
        )
    }

    /** An attachment with no address is nothing to open, so it is dropped rather than shown blank. */
    @Test
    fun `an attachment without a url is left out, and its type alone is not enough to keep it`() {
        val detail = detail(
            """
            {
              "success": true,
              "result": {
                "id": "post-1", "slug": "a", "contentHtml": "<p>x</p>",
                "attachments": [
                  { "type": "PHOTO", "url": null },
                  { "type": null, "url": "https://cdn01-sgp.janjianaja.net/core/post/tanpa-tipe.pdf" },
                  { "type": "DOCUMENT", "url": "https://cdn01-sgp.janjianaja.net/core/post/surat.pdf" }
                ]
              }
            }
            """
        )!!

        assertEquals(2, detail.attachments.size)
        assertEquals("", detail.attachments.first().type)
        assertEquals(
            "https://cdn01-sgp.janjianaja.net/core/post/tanpa-tipe.pdf",
            detail.attachments.first().url,
        )
    }

    @Test
    fun `a detail of nothing but nulls still opens`() {
        val detail = detail(
            """
            {
              "success": true,
              "result": {
                "id": null, "slug": null, "title": null, "excerpt": null, "coverImageUrl": null,
                "pinned": null, "publishedAt": null, "category": null, "tags": null,
                "contentHtml": null, "attachments": null
              }
            }
            """
        )!!

        assertEquals("", detail.slug)
        assertEquals("", detail.title)
        assertEquals("", detail.contentHtml)
        assertNull(detail.coverImageUrl)
        assertEquals(emptyList<Any>(), detail.attachments)
        assertEquals(emptyList<Any>(), detail.tags)
    }

    /**
     * A 200 whose `result` is missing is the one case the mapper answers with null rather than an
     * empty shell: the repository turns that into a stated failure, where an empty
     * [com.android.feature.announcement.domain.model.AnnouncementDetail] would render as a blank
     * article the reader cannot tell from a real one.
     */
    @Test
    fun `a detail with no result is null so the repository can report it`() {
        assertNull(detail("""{ "success": true, "result": null }"""))
        assertNull(detail("""{ "success": true }"""))
    }

    // ---- helpers ----

    private fun feed(json: String) =
        AnnouncementMapper.toDomainList(gson.fromJson(json, AnnouncementFeedResponse::class.java))

    private fun detail(json: String) =
        AnnouncementMapper.toDomain(gson.fromJson(json, AnnouncementDetailResponse::class.java))

    private companion object {
        const val MINIMAL_ROW = """
            {
              "success": true,
              "result": [{
                "id": "post-1", "slug": "libur-idul-adha-2026", "title": "Libur Idul Adha",
                "excerpt": null, "coverImageUrl": null, "pinned": false,
                "publishedAt": "2026-08-16T07:00:00.000Z",
                "category": { "id": "cat-1", "slug": "pengumuman", "name": "Pengumuman" },
                "tags": [], "visibility": "PUBLIC"
              }]
            }
        """
    }
}
