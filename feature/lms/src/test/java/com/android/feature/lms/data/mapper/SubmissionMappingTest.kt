package com.android.feature.lms.data.mapper

import com.android.feature.lms.data.remote.dto.AssignmentDetailDto
import com.android.feature.lms.data.remote.dto.AssignmentDto
import com.android.feature.lms.data.remote.dto.AssignmentSubmissionDto
import com.android.feature.lms.domain.model.AttachmentKind
import com.android.feature.lms.domain.model.SubmissionStatus
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Guards how the student's own submission is read off the wire (AND-62).
 *
 * The `assignment` schema — inherited by `assignment-detail` — exposes it as `mySubmission`, not
 * `submission`. Reading the wrong key left `submissionId` permanently null, so every turn-in
 * re-created a submission and the detail screen could never show a submitted state.
 */
class SubmissionMappingTest {

    private val gson = Gson()

    @Test
    fun `assignment detail reads the submission off mySubmission`() {
        val json = """
            {
              "id": "a1",
              "title": "Tugas Aljabar",
              "description": "<p>Kerjakan nomor 1-5</p>",
              "dueAt": "2026-08-01T16:00:00.000Z",
              "maxPoints": 100,
              "attachments": [],
              "mySubmission": {
                "id": "s1",
                "status": "SUBMITTED",
                "score": null,
                "submittedAt": "2026-07-30T09:12:00.000Z"
              }
            }
        """.trimIndent()

        val detail = gson.fromJson(json, AssignmentDetailDto::class.java).toDomain()

        assertEquals("s1", detail.submission?.id)
        assertEquals(SubmissionStatus.SUBMITTED, detail.submission?.status)
        assertEquals("2026-07-30T09:12:00.000Z", detail.submission?.submittedAt)
        assertNull(detail.submission?.grade)
        // The summary shape carries neither of these — they come from GET /assignments/{id}/submissions.
        assertEquals(emptyList<Any>(), detail.submission?.attachments)
        assertNull(detail.submission?.feedback)
    }

    @Test
    fun `assignment detail with no submission yet maps to null`() {
        val json = """{"id":"a1","title":"Tugas","attachments":[],"mySubmission":null}"""

        assertNull(gson.fromJson(json, AssignmentDetailDto::class.java).toDomain().submission)
    }

    @Test
    fun `list item status comes from mySubmission, not the assignment lifecycle`() {
        // `status` here is the assignment's own PUBLISHED/CLOSED lifecycle. Reading it as a
        // submission status made every tugas render as "Belum dikumpulkan".
        val json = """
            {
              "id": "a1",
              "title": "Tugas",
              "status": "PUBLISHED",
              "order": 0,
              "mySubmission": { "id": "s1", "status": "GRADED", "score": 88, "submittedAt": null }
            }
        """.trimIndent()

        assertEquals(
            SubmissionStatus.GRADED,
            gson.fromJson(json, AssignmentDto::class.java).toDomain().status,
        )
    }

    /** A return leaves the hand-in time in place, and the list's "Terlambat" label reads it. */
    @Test
    fun `list item carries the hand-in time off mySubmission`() {
        val json = """
            {
              "id": "a1",
              "title": "Tugas",
              "status": "PUBLISHED",
              "order": 0,
              "dueAt": "2026-07-30T16:00:00.000Z",
              "mySubmission": { "id": "s1", "status": "RETURNED", "score": null, "submittedAt": "2026-07-29T09:12:00.000Z" }
            }
        """.trimIndent()

        val item = gson.fromJson(json, AssignmentDto::class.java).toDomain()

        assertEquals(SubmissionStatus.RETURNED, item.status)
        assertEquals("2026-07-29T09:12:00.000Z", item.submittedAt)
        assertEquals("handed in before the deadline, so the return reopened it on time", false, item.isOverdue)
    }

    @Test
    fun `list item with no submission falls back to not submitted`() {
        val json = """{"id":"a1","title":"Tugas","status":"PUBLISHED","order":0,"mySubmission":null}"""

        val item = gson.fromJson(json, AssignmentDto::class.java).toDomain()

        assertEquals(SubmissionStatus.NOT_SUBMITTED, item.status)
        assertNull(item.submittedAt)
    }

    @Test
    fun `full submission carries feedback, score and file attachments`() {
        val json = """
            {
              "id": "s1",
              "assignmentId": "a1",
              "status": "RETURNED",
              "textContent": null,
              "submittedAt": "2026-07-30T09:12:00.000Z",
              "score": 70,
              "feedback": "Nomor 3 belum benar, perbaiki ya.",
              "gradedAt": "2026-07-30T11:00:00.000Z",
              "attachments": [
                {
                  "id": "att1",
                  "kind": "FILE",
                  "fileUrl": "https://school.test/api/files/temp/abc.pdf",
                  "fileName": "jawaban.pdf",
                  "fileSize": 1024,
                  "mimeType": "application/pdf",
                  "linkUrl": null
                }
              ]
            }
        """.trimIndent()

        val submission = gson.fromJson(json, AssignmentSubmissionDto::class.java).toDomain()

        assertEquals(SubmissionStatus.RETURNED, submission.status)
        assertEquals(70.0, submission.grade)
        assertEquals("Nomor 3 belum benar, perbaiki ya.", submission.feedback)
        assertEquals(1, submission.attachments.size)
        assertEquals("jawaban.pdf", submission.attachments.first().name)
        assertEquals("https://school.test/api/files/temp/abc.pdf", submission.attachments.first().url)
        // `kind: FILE` is the only type signal these attachments carry, and it decides that the
        // target sits in `fileUrl` — and that a PDF may go to the in-app viewer.
        assertEquals(AttachmentKind.FILE, submission.attachments.first().kind)
        assertEquals(true, submission.attachments.first().isPdf)
    }

    // The SG-250 `assignment-submission` shape: `member` null, the group and its credited members.
    @Test
    fun `a group submission carries its group and who handed it in`() {
        val json = """
            {
              "id": "s1",
              "assignmentId": "a1",
              "status": "SUBMITTED",
              "textContent": "<p>Laporan kelompok</p>",
              "submittedAt": "2026-10-20T09:12:00.000Z",
              "score": null,
              "feedback": null,
              "gradedAt": null,
              "member": null,
              "group": {
                "id": "g1",
                "name": "Kelompok 1",
                "members": [
                  { "id": "u1", "name": "Ani", "nisn": "0012345678", "image": null },
                  { "id": "u2", "name": "Budi", "nisn": null, "image": "" }
                ]
              },
              "submittedBy": { "id": "u1", "name": "Ani" },
              "attachments": []
            }
        """.trimIndent()

        val submission = gson.fromJson(json, AssignmentSubmissionDto::class.java).toDomain()

        assertEquals("g1", submission.group?.id)
        assertEquals("Kelompok 1", submission.group?.name)
        assertEquals(listOf("u1", "u2"), submission.group?.members?.map { it.id })
        assertEquals("a blank image has no URL to load", "", submission.group?.members?.last()?.imageUrl)
        assertEquals("Ani", submission.submittedByName)
    }

    @Test
    fun `an individual submission and a backend from before groups both read as no group`() {
        val withNulls = """{"id":"s1","status":"DRAFT","member":null,"group":null,"submittedBy":null,"attachments":[]}"""
        val withoutKeys = """{"id":"s1","status":"DRAFT","attachments":[]}"""

        listOf(withNulls, withoutKeys).forEach { json ->
            val submission = gson.fromJson(json, AssignmentSubmissionDto::class.java).toDomain()
            assertNull(submission.group)
            assertNull(submission.submittedByName)
        }
    }

    @Test
    fun `assignment detail reads its group set`() {
        val group = """{"id":"a1","title":"Tugas","attachments":[],"mySubmission":null,"groupSet":{"id":"gs1","name":"Kelompok Proyek"}}"""
        val individual = """{"id":"a1","title":"Tugas","attachments":[],"mySubmission":null,"groupSet":null}"""
        val legacy = """{"id":"a1","title":"Tugas","attachments":[],"mySubmission":null}"""

        assertEquals("Kelompok Proyek", gson.fromJson(group, AssignmentDetailDto::class.java).toDomain().groupSetName)
        assertEquals(false, gson.fromJson(individual, AssignmentDetailDto::class.java).toDomain().isGroupAssignment)
        assertEquals(false, gson.fromJson(legacy, AssignmentDetailDto::class.java).toDomain().isGroupAssignment)
    }

    @Test
    fun `only DRAFT, RETURNED and not-started submissions still accept work`() {
        assertEquals(true, SubmissionStatus.NOT_SUBMITTED.isEditable)
        assertEquals(true, SubmissionStatus.DRAFT.isEditable)
        assertEquals(true, SubmissionStatus.RETURNED.isEditable)
        assertEquals(false, SubmissionStatus.SUBMITTED.isEditable)
        assertEquals(false, SubmissionStatus.LATE.isEditable)
        assertEquals(false, SubmissionStatus.GRADED.isEditable)
    }
}
