package com.android.feature.lms.data.mapper

import com.android.feature.lms.data.remote.dto.MaterialDto
import com.android.feature.lms.domain.model.AttachmentKind
import com.android.feature.lms.domain.model.MaterialType
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards how a material's payload is read off the wire (AND-80).
 *
 * The DTO used to decode neither `fileUrl` nor `linkUrl`, and every type collapsed onto one
 * "document" case — so an audio, video or meeting material reached the screen with nothing to play
 * and got fed to the PDF viewer anyway. These lock the `material` schema's own fields and the
 * per-type destination the detail screen branches on.
 */
class MaterialMappingTest {

    private val gson = Gson()

    private fun material(json: String) = gson.fromJson(json, MaterialDto::class.java).toDetail()

    @Test
    fun `every backend material type decodes to its own case`() {
        assertEquals(MaterialType.TEXT, MaterialType.fromString("TEXT"))
        assertEquals(MaterialType.PDF, MaterialType.fromString("PDF"))
        assertEquals(MaterialType.AUDIO, MaterialType.fromString("AUDIO"))
        assertEquals(MaterialType.VIDEO, MaterialType.fromString("VIDEO"))
        assertEquals(MaterialType.MEET_LINK, MaterialType.fromString("MEET_LINK"))
    }

    @Test
    fun `an unknown or missing type falls back to the inline reader`() {
        assertEquals(MaterialType.TEXT, MaterialType.fromString("SCORM_PACKAGE"))
        assertEquals(MaterialType.TEXT, MaterialType.fromString(null))
    }

    @Test
    fun `a PDF material points the body renderer at its uploaded file`() {
        val detail = material(
            """
            {
              "id": "m1",
              "type": "PDF",
              "title": "Bab 1",
              "content": null,
              "fileUrl": "core/materials/17-ab/bab-1.pdf",
              "fileName": "bab-1.pdf",
              "linkUrl": null,
              "attachments": []
            }
            """.trimIndent(),
        )

        assertEquals(MaterialType.PDF, detail.type)
        assertEquals("core/materials/17-ab/bab-1.pdf", detail.fileUrl)
        assertEquals("core/materials/17-ab/bab-1.pdf", detail.mediaReference)
    }

    @Test
    fun `a YouTube-sourced video prefers linkUrl over any file`() {
        val detail = material(
            """
            {
              "id": "m2",
              "type": "VIDEO",
              "title": "Praktikum",
              "content": "<p>Tonton dulu</p>",
              "fileUrl": "core/materials/17-ab/backup.mp4",
              "fileName": "backup.mp4",
              "linkUrl": "https://youtu.be/abc123",
              "attachments": []
            }
            """.trimIndent(),
        )

        // Link-first, matching iOS `openURL`: a VIDEO's linkUrl is the YouTube URL and wins.
        assertEquals("https://youtu.be/abc123", detail.mediaReference)
        // On a non-TEXT material the HTML content is a description, not the body.
        assertEquals("<p>Tonton dulu</p>", detail.contentHtml)
    }

    @Test
    fun `an uploaded video with no link still plays its file`() {
        val detail = material(
            """
            {
              "id": "m3",
              "type": "VIDEO",
              "title": "Rekaman",
              "fileUrl": "core/materials/17-ab/rekaman.mp4",
              "linkUrl": null,
              "attachments": []
            }
            """.trimIndent(),
        )

        assertEquals("core/materials/17-ab/rekaman.mp4", detail.mediaReference)
    }

    @Test
    fun `a meeting material points the CTA at its meeting room`() {
        val detail = material(
            """
            {
              "id": "m4",
              "type": "MEET_LINK",
              "title": "Kelas daring",
              "fileUrl": null,
              "linkUrl": "https://meet.google.com/abc-defg-hij",
              "attachments": []
            }
            """.trimIndent(),
        )

        assertEquals(MaterialType.MEET_LINK, detail.type)
        assertEquals("https://meet.google.com/abc-defg-hij", detail.mediaReference)
    }

    @Test
    fun `a withheld or empty material yields no media reference`() {
        // What a locked material (openAt still ahead) looks like: the server nulls the body out.
        val detail = material(
            """
            {
              "id": "m5",
              "type": "AUDIO",
              "title": "Belum dibuka",
              "content": null,
              "fileUrl": null,
              "fileName": null,
              "linkUrl": null,
              "attachments": []
            }
            """.trimIndent(),
        )

        assertEquals("", detail.mediaReference)
    }

    @Test
    fun `a LINK attachment carries its target in linkUrl and never previews in-app`() {
        val detail = material(
            """
            {
              "id": "m6",
              "type": "TEXT",
              "title": "Bacaan",
              "attachments": [
                {
                  "id": "att1",
                  "kind": "LINK",
                  "fileUrl": null,
                  "fileName": "Artikel Kompas",
                  "fileSize": null,
                  "mimeType": null,
                  "linkUrl": "https://kompas.com/artikel"
                }
              ]
            }
            """.trimIndent(),
        )

        val attachment = detail.attachments.single()
        assertEquals(AttachmentKind.LINK, attachment.kind)
        assertEquals("https://kompas.com/artikel", attachment.url)
        assertFalse(attachment.isPdf)
    }

    @Test
    fun `a non-PDF file attachment is not offered to the in-app viewer`() {
        val detail = material(
            """
            {
              "id": "m7",
              "type": "TEXT",
              "title": "Bacaan",
              "attachments": [
                {
                  "id": "att2",
                  "kind": "FILE",
                  "fileUrl": "core/materials/17-ab/slide.pptx",
                  "fileName": "slide.pptx",
                  "fileSize": 2048,
                  "mimeType": "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                  "linkUrl": null
                },
                {
                  "id": "att3",
                  "kind": "FILE",
                  "fileUrl": "core/materials/17-ab/ringkasan.pdf",
                  "fileName": "ringkasan.pdf",
                  "fileSize": 1024,
                  "mimeType": "application/pdf",
                  "linkUrl": null
                }
              ]
            }
            """.trimIndent(),
        )

        val (slide, summary) = detail.attachments
        assertEquals("core/materials/17-ab/slide.pptx", slide.url)
        assertFalse(slide.isPdf)
        assertTrue(summary.isPdf)
    }

    @Test
    fun `a file attachment with no name falls back to the name in its URL`() {
        val detail = material(
            """
            {
              "id": "m8",
              "type": "TEXT",
              "title": "Bacaan",
              "attachments": [
                {
                  "id": "att4",
                  "kind": "FILE",
                  "fileUrl": "core/materials/17-ab/lampiran.pdf?X-Amz-Signature=abc",
                  "fileName": null,
                  "mimeType": null,
                  "linkUrl": null
                }
              ]
            }
            """.trimIndent(),
        )

        val attachment = detail.attachments.single()
        assertEquals("lampiran.pdf", attachment.displayName)
        // No mime type on the wire, so the name is what marks it previewable.
        assertTrue(attachment.isPdf)
    }

    /**
     * A picture opens in the same dialog a PDF does, instead of being handed to a gallery app, and
     * it is recognised by mime type or by name — older attachment rows carry no mime type at all.
     */
    @Test
    fun `an image attachment previews in-app whether or not it carries a mime type`() {
        val detail = material(
            """
            {
              "id": "m9",
              "type": "TEXT",
              "title": "Bacaan",
              "attachments": [
                {
                  "id": "att5",
                  "kind": "FILE",
                  "fileUrl": "core/materials/17-ab/diagram.png",
                  "fileName": "diagram.png",
                  "mimeType": "image/png",
                  "linkUrl": null
                },
                {
                  "id": "att6",
                  "kind": "FILE",
                  "fileUrl": "core/submissions/17-ab/jawaban.JPG?X-Amz-Signature=abc",
                  "fileName": null,
                  "mimeType": null,
                  "linkUrl": null
                },
                {
                  "id": "att7",
                  "kind": "FILE",
                  "fileUrl": "core/materials/17-ab/rekaman.mp3",
                  "fileName": "rekaman.mp3",
                  "mimeType": "audio/mpeg",
                  "linkUrl": null
                }
              ]
            }
            """.trimIndent(),
        )

        val (diagram, photo, recording) = detail.attachments
        assertTrue(diagram.isImage)
        assertTrue(diagram.isPreviewable)
        // Name-only, upper-case extension, and a signature on the URL that must not hide it.
        assertTrue(photo.isImage)
        assertTrue(photo.isPreviewable)
        // Audio has no in-app renderer here, so it still goes out to another app.
        assertFalse(recording.isImage)
        assertFalse(recording.isPreviewable)
    }

    @Test
    fun `a link is never previewed in-app, however image-like its target looks`() {
        val detail = material(
            """
            {
              "id": "m10",
              "type": "TEXT",
              "title": "Bacaan",
              "attachments": [
                {
                  "id": "att8",
                  "kind": "LINK",
                  "fileUrl": null,
                  "fileName": null,
                  "mimeType": null,
                  "linkUrl": "https://contoh.id/poster.png"
                }
              ]
            }
            """.trimIndent(),
        )

        val attachment = detail.attachments.single()
        assertFalse(attachment.isImage)
        assertFalse(attachment.isPreviewable)
    }
}
