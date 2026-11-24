package com.android.feature.announcement.domain.model

import com.android.feature.announcement.announcementDetail
import org.junit.Assert.assertEquals
import org.junit.Test

/** The gallery keys its photos by URL, and the web lets the same photo be attached twice. */
class AnnouncementDetailPhotosTest {

    private val spanduk = "https://cdn01-sgp.janjianaja.net/core/post/spanduk.webp"
    private val denah = "https://cdn01-sgp.janjianaja.net/core/post/denah.webp"

    @Test
    fun `a photo attached twice is one photo in the gallery`() {
        val detail = announcementDetail(
            attachments = listOf(
                PostAttachment(type = "PHOTO", url = spanduk),
                PostAttachment(type = "PHOTO", url = spanduk),
                PostAttachment(type = "PHOTO", url = denah),
            ),
        )

        assertEquals(listOf(spanduk, denah), detail.photos.map { it.url })
        assertEquals("the attachments stay as the server sent them", 3, detail.attachments.size)
    }

    @Test
    fun `only photos with an address reach the gallery, whatever the case of their type`() {
        val detail = announcementDetail(
            attachments = listOf(
                PostAttachment(type = "photo", url = denah),
                PostAttachment(type = "PHOTO", url = ""),
                PostAttachment(type = "DOCUMENT", url = "https://cdn01-sgp.janjianaja.net/core/post/surat.pdf"),
            ),
        )

        assertEquals(listOf(denah), detail.photos.map { it.url })
    }
}
