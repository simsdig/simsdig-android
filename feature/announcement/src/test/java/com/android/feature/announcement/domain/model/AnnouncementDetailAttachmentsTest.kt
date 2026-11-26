package com.android.feature.announcement.domain.model

import com.android.feature.announcement.announcementDetail
import org.junit.Assert.assertEquals
import org.junit.Test

/** What reaches the Lampiran section: photos in the gallery, documents in the list below it. */
class AnnouncementDetailAttachmentsTest {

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

    @Test
    fun `documents are listed apart from the photos, each address once`() {
        val surat = "https://cdn01-sgp.janjianaja.net/core/post/surat.pdf"
        val tatib = "https://cdn01-sgp.janjianaja.net/core/post/tata-tertib.docx"
        val detail = announcementDetail(
            attachments = listOf(
                PostAttachment(type = "PHOTO", url = denah),
                PostAttachment(type = "DOCUMENT", url = surat),
                PostAttachment(type = "document", url = tatib),
                PostAttachment(type = "DOCUMENT", url = surat),
                PostAttachment(type = "DOCUMENT", url = " "),
            ),
        )

        assertEquals(listOf(denah), detail.photos.map { it.url })
        assertEquals(listOf(surat, tatib), detail.documents.map { it.url })
    }

    @Test
    fun `an attachment of an unknown type reaches neither list`() {
        val detail = announcementDetail(
            attachments = listOf(PostAttachment(type = "VIDEO", url = "https://cdn01-sgp.janjianaja.net/core/post/klip.mp4")),
        )

        assertEquals(emptyList<PostAttachment>(), detail.photos)
        assertEquals(emptyList<PostAttachment>(), detail.documents)
    }
}
