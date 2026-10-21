package com.android.feature.lms.data.mapper

import com.android.feature.lms.data.remote.dto.GradebookDto
import com.android.feature.lms.data.remote.dto.TeacherCourseProgressDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the student-ref key on the teacher gradebook and progress rows.
 *
 * The live API sends it as **`member`**; the published schema calls it `student`. Reading only
 * `student` left every row with a blank id, which collapsed the Nilai tab's LazyColumn keys to a
 * single `"grade-"` and crashed the app with "Key was already used" on the second student.
 */
class GradebookMappingTest {

    private val gson = Gson()

    /** Verbatim shape of a real `GET /courses/{id}/gradebook` response. */
    private val gradebookJson = """
        {
          "items": [
            { "id": "q1", "kind": "QUIZ", "title": "Ulangan", "maxScore": 100 },
            { "id": "t1", "kind": "ASSIGNMENT", "title": "Tugas Latihan", "maxScore": 100 }
          ],
          "rows": [
            {
              "member": { "id": "u-1", "name": "Ann Schinner I", "nisn": "1000000027", "image": null },
              "scores": [ { "itemId": "q1", "score": null }, { "itemId": "t1", "score": 85 } ],
              "average": 85
            },
            {
              "member": { "id": "u-2", "name": "Catherine Stark", "nisn": "1000000014", "image": null },
              "scores": [ { "itemId": "q1", "score": null }, { "itemId": "t1", "score": null } ],
              "average": null
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `gradebook rows read their student ref off member`() {
        val gradebook = gson.fromJson(gradebookJson, GradebookDto::class.java).toDomain()

        assertEquals(listOf("u-1", "u-2"), gradebook.rows.map { it.student.id })
        assertEquals(listOf("Ann Schinner I", "Catherine Stark"), gradebook.rows.map { it.student.name })
        assertEquals(85, gradebook.rows.first().scores["t1"])
        assertEquals(null, gradebook.rows.first().scores["q1"])
        assertEquals(85.0, gradebook.rows.first().average)
        assertEquals(null, gradebook.rows[1].average)
    }

    @Test
    fun `every gradebook row gets a distinct student id`() {
        val ids = gson.fromJson(gradebookJson, GradebookDto::class.java).toDomain().rows.map { it.student.id }

        // The crash was exactly this invariant breaking: two rows, both id "".
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(emptyList<String>(), ids.filter { it.isBlank() })
    }

    @Test
    fun `an auto-zero is flagged as missing and items carry their short label`() {
        // Shape after web SG-239 (score.missing) and SG-240 (item.label).
        val json = """
            {
              "items": [
                { "id": "t1", "kind": "ASSIGNMENT", "title": "Tugas Latihan Bab 3 Persamaan Kuadrat", "maxScore": 100, "label": "Tugas 1" },
                { "id": "q1", "kind": "QUIZ", "title": "Ulangan", "maxScore": 100, "label": "Kuis 1" }
              ],
              "rows": [
                {
                  "member": { "id": "u-1", "name": "Ann Schinner I", "nisn": "1000000027", "image": null },
                  "scores": [ { "itemId": "t1", "score": 0, "missing": true }, { "itemId": "q1", "score": 0, "missing": false } ],
                  "average": 0
                }
              ]
            }
        """.trimIndent()

        val gradebook = gson.fromJson(json, GradebookDto::class.java).toDomain()
        val row = gradebook.rows.single()

        assertEquals(listOf("Tugas 1", "Kuis 1"), gradebook.items.map { it.shortTitle })
        assertEquals("Tugas Latihan Bab 3 Persamaan Kuadrat", gradebook.items.first().title)
        assertEquals(setOf("t1"), row.missing)
        assertEquals(0, row.scores["t1"])
        assertEquals(0, row.scores["q1"])
    }

    @Test
    fun `an older server without missing or label still decodes`() {
        val gradebook = gson.fromJson(gradebookJson, GradebookDto::class.java).toDomain()

        assertEquals(listOf(null, null), gradebook.items.map { it.label })
        assertEquals(listOf("Ulangan", "Tugas Latihan"), gradebook.items.map { it.shortTitle })
        assertEquals(listOf(emptySet<String>(), emptySet()), gradebook.rows.map { it.missing })
    }

    @Test
    fun `a blank label falls back to the title`() {
        val json = """{ "items": [ { "id": "t1", "kind": "ASSIGNMENT", "title": "Tugas Latihan", "label": " " } ], "rows": [] }"""

        val item = gson.fromJson(json, GradebookDto::class.java).toDomain().items.single()

        assertEquals(null, item.label)
        assertEquals("Tugas Latihan", item.shortTitle)
    }

    @Test
    fun `a padded label is trimmed so it is not shown twice`() {
        val json = """{ "items": [ { "id": "t1", "kind": "ASSIGNMENT", "title": "Tugas Latihan", "label": " Tugas 1 " } ], "rows": [] }"""

        assertEquals("Tugas 1", decode(json).items.single().label)
    }

    @Test
    fun `score and missing flag come from the same entry`() {
        val json = """
            {
              "items": [ { "id": "", "kind": "ASSIGNMENT", "title": "Tanpa id" }, { "id": "t1", "kind": "ASSIGNMENT", "title": "Tugas" } ],
              "rows": [
                {
                  "member": { "id": "u-1", "name": "Ann", "nisn": "1", "image": null },
                  "scores": [
                    { "score": 0, "missing": true },
                    { "itemId": "t1", "score": 0, "missing": true },
                    { "itemId": "t1", "score": null, "missing": false }
                  ],
                  "average": null
                }
              ]
            }
        """.trimIndent()

        val row = decode(json).rows.single()

        // A score without an itemId keys as "" in both lookups, like its item's id does.
        assertEquals(0, row.scores[""])
        assertEquals(setOf(""), row.missing)
        // A repeated itemId keeps its last entry for the score and the flag alike.
        assertEquals(null, row.scores["t1"])
    }

    private fun decode(json: String) = gson.fromJson(json, GradebookDto::class.java).toDomain()

    @Test
    fun `progress rows read their student ref off member too`() {
        val json = """
            {
              "totals": { "materials": 5, "quizzes": 2, "assignments": 1 },
              "rows": [
                {
                  "member": { "id": "u-1", "name": "Ann Schinner I", "nisn": "1000000027", "image": null },
                  "materialsCompleted": 0, "quizzesCompleted": 0, "assignmentsSubmitted": 1, "progress": 13
                }
              ]
            }
        """.trimIndent()

        val report = gson.fromJson(json, TeacherCourseProgressDto::class.java).toDomain()

        assertEquals(5, report.totals.materials)
        assertEquals("u-1", report.rows.single().student.id)
        assertEquals("Ann Schinner I", report.rows.single().student.name)
        assertEquals(13, report.rows.single().progress)
    }

    @Test
    fun `the documented student key still works if the server ever aligns with its schema`() {
        val json = """
            {
              "items": [],
              "rows": [
                { "student": { "id": "u-9", "name": "Budi", "nisn": "1", "image": null }, "scores": [], "average": null }
              ]
            }
        """.trimIndent()

        assertEquals(
            "u-9",
            gson.fromJson(json, GradebookDto::class.java).toDomain().rows.single().student.id,
        )
    }
}
