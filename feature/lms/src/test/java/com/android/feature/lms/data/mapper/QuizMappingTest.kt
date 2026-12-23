package com.android.feature.lms.data.mapper

import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.QuestionType
import com.android.feature.lms.data.remote.dto.QuizAttemptDetailDto
import com.android.feature.lms.data.remote.dto.QuizAttemptDto
import com.android.feature.lms.data.remote.dto.QuizDto
import com.android.feature.lms.domain.model.QuizAttemptStatus
import com.android.feature.lms.domain.model.QuizStatus
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards how a quiz and one of its attempts are read off the wire (AND-81).
 *
 * The attempt's answers arrive as a flat array keyed by `quizQuestionId`, while every screen looks
 * an answer up by its question — so the mapper re-keys them and splits the response, the review flag
 * and the grading into three maps. Getting that wrong shows a student a blank answer sheet for an
 * attempt the server did return answers for.
 */
class QuizMappingTest {

    private val gson = Gson()

    @Test
    fun `quiz reads its student-only attempt fields`() {
        val json = """
            {
              "id": "q1",
              "courseId": "c1",
              "topicId": "t1",
              "title": "Kuis Bab 1",
              "description": "<p>Kerjakan dengan teliti</p>",
              "status": "PUBLISHED",
              "openAt": null,
              "dueAt": "2026-08-10T16:00:00.000Z",
              "isLocked": false,
              "durationMinutes": 30,
              "maxAttempts": 3,
              "showResults": true,
              "showPoints": true,
              "passingScore": 70,
              "order": 2,
              "questionCount": 4,
              "totalPoints": 40,
              "myAttemptCount": 1,
              "myLastAttempt": { "id": "att1", "status": "IN_PROGRESS", "totalScore": null }
            }
        """.trimIndent()

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertEquals(QuizStatus.PUBLISHED, quiz.status)
        assertEquals(3, quiz.maxAttempts)
        assertEquals(1, quiz.myAttemptCount)
        assertEquals("att1", quiz.myLastAttempt?.id)
        assertEquals(QuizAttemptStatus.IN_PROGRESS, quiz.myLastAttempt?.status)
        assertNull(quiz.myLastAttempt?.totalScore)
    }

    /** A staff caller gets null for both — that must stay null, not silently become 0. */
    @Test
    fun `quiz keeps a staff caller's null attempt count null`() {
        val json = """{"id":"q1","title":"Kuis","status":"PUBLISHED","myAttemptCount":null,"myLastAttempt":null}"""

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertNull(quiz.myAttemptCount)
        assertNull(quiz.myLastAttempt)
        // maxAttempts is absent here; the server's own default is 1, never "unlimited".
        assertEquals(1, quiz.maxAttempts)
    }

    @Test
    fun `attempt detail re-keys answers, flags and grading by question id`() {
        val json = """
            {
              "id": "att1",
              "quizId": "q1",
              "attemptNumber": 2,
              "status": "GRADED",
              "startedAt": "2026-08-02T02:00:00.000Z",
              "submittedAt": "2026-08-02T02:20:00.000Z",
              "totalScore": 75,
              "quiz": {
                "id": "q1",
                "title": "Kuis Bab 1",
                "durationMinutes": 30,
                "dueAt": "2026-08-10T16:00:00.000Z",
                "showResults": true,
                "showPoints": true,
                "passingScore": 70,
                "totalPoints": 20
              },
              "questions": [
                {
                  "id": "qq1",
                  "order": 1,
                  "type": "MULTIPLE_CHOICE",
                  "text": "<p>Ibu kota Indonesia?</p>",
                  "content": { "options": [{"id":"a","text":"Jakarta"},{"id":"b","text":"Bandung"}] },
                  "answerKey": null,
                  "points": 10
                },
                {
                  "id": "qq2",
                  "order": 2,
                  "type": "ESSAY",
                  "text": "<p>Jelaskan fotosintesis.</p>",
                  "content": {},
                  "answerKey": null,
                  "points": 10
                }
              ],
              "answers": [
                {
                  "id": "ans1",
                  "quizQuestionId": "qq1",
                  "response": { "selected": "a" },
                  "isFlagged": false,
                  "isCorrect": true,
                  "earnedPoints": 10,
                  "feedback": null
                },
                {
                  "id": "ans2",
                  "quizQuestionId": "qq2",
                  "response": { "text": "Proses..." },
                  "isFlagged": true,
                  "isCorrect": null,
                  "earnedPoints": 5,
                  "feedback": "Kurang lengkap"
                }
              ]
            }
        """.trimIndent()

        val attempt = gson.fromJson(json, QuizAttemptDetailDto::class.java).toDomainOrNull()!!

        assertEquals(QuizAttemptStatus.GRADED, attempt.status)
        assertEquals(2, attempt.attemptNumber)
        assertEquals(75, attempt.totalScore)
        assertEquals(20, attempt.quiz.totalPoints)
        assertEquals(listOf(QuestionType.MULTIPLE_CHOICE, QuestionType.ESSAY), attempt.questions.map { it.type })

        // Keyed by question id, not by the answer's own id.
        assertEquals(AnswerResponse.SingleChoice("a"), attempt.answers["qq1"])
        assertEquals(AnswerResponse.Essay("Proses...", storedHtml = "Proses..."), attempt.answers["qq2"])

        assertFalse("qq1" in attempt.flagged)
        assertTrue("qq2" in attempt.flagged)

        assertEquals(true, attempt.grading["qq1"]?.isCorrect)
        assertEquals(10, attempt.grading["qq1"]?.earnedPoints)
        // An essay awaiting/holding a manual score has no isCorrect — only points and feedback.
        assertNull(attempt.grading["qq2"]?.isCorrect)
        assertEquals("Kurang lengkap", attempt.grading["qq2"]?.feedback)
    }

    /** While the quiz withholds results the server nulls all three grading fields — no empty card. */
    @Test
    fun `attempt detail with withheld grading exposes no grading entry`() {
        val json = """
            {
              "id": "att1",
              "quizId": "q1",
              "status": "SUBMITTED",
              "quiz": {"id":"q1","title":"Kuis","showResults":false,"showPoints":false,"totalPoints":10},
              "questions": [
                {"id":"qq1","order":1,"type":"TRUE_FALSE","text":"<p>Bumi datar.</p>","content":{},"points":null}
              ],
              "answers": [
                {"id":"ans1","quizQuestionId":"qq1","response":{"value":false},"isFlagged":false,
                 "isCorrect":null,"earnedPoints":null,"feedback":null}
              ]
            }
        """.trimIndent()

        val attempt = gson.fromJson(json, QuizAttemptDetailDto::class.java).toDomainOrNull()!!

        assertEquals(AnswerResponse.TrueFalseAnswer(false), attempt.answers["qq1"])
        assertTrue(attempt.grading.isEmpty())
        assertNull(attempt.questions.first().points)
    }

    /** No parent-quiz slice means no deadline and no reveal flags — nothing the taking screen can run on. */
    @Test
    fun `attempt detail without its quiz slice is dropped`() {
        val json = """{"id":"att1","quizId":"q1","status":"IN_PROGRESS","questions":[],"answers":[]}"""

        assertNull(gson.fromJson(json, QuizAttemptDetailDto::class.java).toDomainOrNull())
    }

    // ---- strict quizzes (SG-245 / SG-253) ----

    /** The student's view of a "Ketat" quiz: the code itself is withheld, the requirement is not. */
    @Test
    fun `quiz reads the strict-mode switches`() {
        val json = """
            {
              "id": "q1",
              "title": "Kuis Ketat",
              "status": "PUBLISHED",
              "maxAttempts": 1,
              "passcode": null,
              "requiresPasscode": true,
              "enforceIntegrity": true,
              "appSwitchLimit": 3,
              "isStrict": true,
              "myAttemptCount": 1,
              "myLastAttempt": { "id": "att1", "status": "LOCKED", "totalScore": null }
            }
        """.trimIndent()

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertTrue(quiz.requiresPasscode)
        assertTrue(quiz.enforceIntegrity)
        assertEquals(3, quiz.appSwitchLimit)
        assertTrue(quiz.isStrict)
        assertEquals(QuizAttemptStatus.LOCKED, quiz.myLastAttempt?.status)
        assertNull(quiz.myLastAttempt?.totalScore)
    }

    /** A server from before strict mode sends none of the switches: the quiz is loose. */
    @Test
    fun `quiz without the strict fields reads as loose`() {
        val json = """{"id":"q1","title":"Kuis","status":"PUBLISHED"}"""

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertFalse(quiz.requiresPasscode)
        assertFalse(quiz.enforceIntegrity)
        assertEquals(0, quiz.appSwitchLimit)
        assertFalse(quiz.isStrict)
    }

    /** Core sends the switch on the quiz and on the quiz slice of an attempt (SG-724); an older one on neither. */
    @Test
    fun `the one-device switch is read from the quiz and from the attempt, and is off when absent`() {
        val bound = """{"id":"q1","title":"Kuis","status":"PUBLISHED","singleDevice":true,"isStrict":false}"""
        val unbound = """{"id":"q1","title":"Kuis","status":"PUBLISHED"}"""
        fun quizOf(json: String) = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!
        fun attemptOf(quiz: String) = gson
            .fromJson("""{"id":"att1","quizId":"q1","status":"IN_PROGRESS","quiz":$quiz}""", QuizAttemptDetailDto::class.java)
            .toDomainOrNull()!!

        assertTrue(quizOf(bound).singleDevice)
        assertFalse("it does not make a quiz strict", quizOf(bound).isStrict)
        assertTrue(attemptOf(bound).quiz.singleDevice)
        assertFalse(quizOf(unbound).singleDevice)
        assertFalse(attemptOf(unbound).quiz.singleDevice)
    }

    @Test
    fun `the location switch is read from the quiz and from the attempt, and is off when absent`() {
        val asking = """{"id":"q1","title":"Kuis","status":"PUBLISHED","requireLocation":true,"isStrict":false}"""
        val silent = """{"id":"q1","title":"Kuis","status":"PUBLISHED"}"""
        fun quizOf(json: String) = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!
        fun attemptOf(quiz: String) = gson
            .fromJson("""{"id":"att1","quizId":"q1","status":"IN_PROGRESS","quiz":$quiz}""", QuizAttemptDetailDto::class.java)
            .toDomainOrNull()!!

        assertTrue(quizOf(asking).requireLocation)
        assertFalse("it does not make a quiz strict", quizOf(asking).isStrict)
        assertTrue(attemptOf(asking).quiz.requireLocation)
        assertFalse(quizOf(silent).requireLocation)
        assertFalse(attemptOf(silent).quiz.requireLocation)
    }

    @Test
    fun `the browser switch is read from the quiz, and is on when absent`() {
        fun quizOf(switch: String) = gson
            .fromJson("""{"id":"q1","title":"Kuis","status":"PUBLISHED"$switch}""", QuizDto::class.java)
            .toDomainOrNull()!!
        val off = quizOf(""","allowBrowser":false,"isStrict":false""")

        assertFalse(off.allowBrowser)
        assertFalse("it does not make a quiz strict", off.isStrict)
        assertTrue(quizOf(""","allowBrowser":true""").allowBrowser)
        assertTrue(quizOf("").allowBrowser)
        assertTrue(quizOf(""","allowBrowser":null""").allowBrowser)
    }

    @Test
    fun `a locked attempt row keeps its status and its app-switch count`() {
        val json = """
            {"id":"att1","quizId":"q1","attemptNumber":1,"status":"LOCKED","startedAt":"2026-10-14T01:00:00.000Z",
             "submittedAt":"2026-10-14T01:12:00.000Z","autoScore":null,"manualScore":null,"totalScore":null,
             "gradedAt":null,"appSwitchCount":3,"member":null}
        """.trimIndent()

        val row = gson.fromJson(json, QuizAttemptDto::class.java).toDomainOrNull()!!

        assertEquals(QuizAttemptStatus.LOCKED, row.status)
        assertEquals(3, row.appSwitchCount)
        assertNull(row.totalScore)
    }

    /** A LOCKED attempt used to fail to open with a parse error; it now opens on its locked result. */
    @Test
    fun `a locked attempt detail opens, with the integrity switches of its quiz`() {
        val json = """
            {
              "id": "att1",
              "quizId": "q1",
              "attemptNumber": 1,
              "status": "LOCKED",
              "totalScore": null,
              "appSwitchCount": 3,
              "quiz": {"id":"q1","title":"Kuis Ketat","showResults":false,"showPoints":false,"totalPoints":10,
                       "enforceIntegrity":true,"appSwitchLimit":3},
              "questions": [],
              "answers": []
            }
        """.trimIndent()

        val attempt = gson.fromJson(json, QuizAttemptDetailDto::class.java).toDomainOrNull()!!

        assertEquals(QuizAttemptStatus.LOCKED, attempt.status)
        assertEquals(3, attempt.appSwitchCount)
        assertTrue(attempt.quiz.enforceIntegrity)
        assertEquals(3, attempt.quiz.appSwitchLimit)
    }

    /** The next status the server adds must not make a row vanish the way LOCKED once did. */
    @Test
    fun `an unknown status is kept as UNKNOWN on the row, the detail and the last attempt`() {
        val row = gson.fromJson("""{"id":"att1","status":"ARCHIVED"}""", QuizAttemptDto::class.java)
        val detail = gson.fromJson(
            """{"id":"att1","status":"ARCHIVED","quiz":{"id":"q1"}}""",
            QuizAttemptDetailDto::class.java,
        )
        val quiz = gson.fromJson(
            """{"id":"q1","myLastAttempt":{"id":"att1","status":"ARCHIVED"}}""",
            QuizDto::class.java,
        )

        assertEquals(QuizAttemptStatus.UNKNOWN, row.toDomainOrNull()?.status)
        assertEquals(QuizAttemptStatus.UNKNOWN, detail.toDomainOrNull()?.status)
        assertEquals(QuizAttemptStatus.UNKNOWN, quiz.toDomainOrNull()?.myLastAttempt?.status)
    }

    @Test
    fun `handed in means submitted, graded or locked, never in progress or unknown`() {
        assertEquals(
            listOf(QuizAttemptStatus.SUBMITTED, QuizAttemptStatus.GRADED, QuizAttemptStatus.LOCKED),
            QuizAttemptStatus.entries.filter { it.isHandedIn },
        )
    }

    // ---- group quizzes (SG-264) ----

    @Test
    fun `a group quiz reads its set, the caller's group and the group's used attempts`() {
        val json = """
            {
              "id": "q1",
              "title": "Kuis Kelompok",
              "status": "PUBLISHED",
              "maxAttempts": 2,
              "groupSet": { "id": "set-1", "name": "Kelompok Proyek" },
              "myGroup": {
                "id": "group-1",
                "name": "Kelompok 1",
                "members": [ { "id": "u-a", "name": "Ani", "image": "users/ani.jpg" }, { "id": "u-b", "name": "Budi", "image": null } ]
              },
              "myAttemptCount": 1,
              "usedAttemptCount": 2,
              "myLastAttempt": {
                "id": "att2",
                "status": "IN_PROGRESS",
                "totalScore": null,
                "startedBy": { "id": "u-a", "name": "Ani" }
              }
            }
        """.trimIndent()

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertTrue(quiz.isGroupQuiz)
        assertEquals("Kelompok Proyek", quiz.groupSetName)
        assertEquals("Kelompok 1", quiz.myGroup?.name)
        assertEquals(listOf("Ani", "Budi"), quiz.myGroup?.members?.map { it.name })
        assertTrue(quiz.myGroup!!.members[0].imageUrl.endsWith("users/ani.jpg"))
        assertEquals("", quiz.myGroup!!.members[1].imageUrl)
        assertEquals(2, quiz.usedAttemptCount)
        assertEquals("u-a", quiz.myLastAttempt?.startedById)
        assertEquals("Ani", quiz.myLastAttempt?.startedByName)
        assertFalse(quiz.myLastAttempt!!.isStartedBy("u-b"))
        assertTrue(quiz.myLastAttempt!!.isStartedBy("u-a"))
    }

    /** A member in no group of the set takes the quiz alone: the quiz is still a group one. */
    @Test
    fun `a group quiz for a member in no group keeps the set and a null group`() {
        val json = """{"id":"q1","groupSet":{"id":"set-1","name":"Kelompok Proyek"},"myGroup":null,"usedAttemptCount":0}"""

        val quiz = gson.fromJson(json, QuizDto::class.java).toDomainOrNull()!!

        assertTrue(quiz.isGroupQuiz)
        assertNull(quiz.myGroup)
    }

    @Test
    fun `an individual quiz or one from a backend before SG-251 reads as individual`() {
        val quiz = gson.fromJson("""{"id":"q1","groupSet":null}""", QuizDto::class.java).toDomainOrNull()!!

        assertFalse(quiz.isGroupQuiz)
        assertNull(quiz.myGroup)
        assertNull(quiz.usedAttemptCount)
        assertNull(gson.fromJson("""{"id":"q1"}""", QuizDto::class.java).toDomainOrNull()!!.groupSetName)
    }

    @Test
    fun `a teammate's group attempt reads as not the caller's, with its starter`() {
        val json = """
            {
              "id": "att2",
              "quizId": "q1",
              "attemptNumber": 1,
              "status": "SUBMITTED",
              "startedAt": "2026-10-20T01:00:00.000Z",
              "submittedAt": "2026-10-20T01:20:00.000Z",
              "autoScore": 8,
              "manualScore": null,
              "totalScore": 80,
              "gradedAt": null,
              "member": null,
              "group": { "id": "group-1", "name": "Kelompok 1" },
              "startedBy": { "id": "u-a", "name": "Ani" },
              "creditedMembers": [
                { "id": "u-a", "name": "Ani", "nisn": null },
                { "id": "u-b", "name": "Budi", "nisn": null }
              ],
              "isOwn": false
            }
        """.trimIndent()

        val attempt = gson.fromJson(json, QuizAttemptDto::class.java).toDomainOrNull()!!

        assertFalse(attempt.isOwn)
        assertEquals("Ani", attempt.startedByName)
        assertEquals(80, attempt.totalScore)
    }

    /** Before SG-251 every listed attempt was the caller's, so a missing `isOwn` must not hide "Lanjutkan". */
    @Test
    fun `an attempt without the group fields is the caller's own individual attempt`() {
        val attempt = gson.fromJson(
            """{"id":"att1","status":"IN_PROGRESS","attemptNumber":1}""",
            QuizAttemptDto::class.java,
        ).toDomainOrNull()!!

        assertTrue(attempt.isOwn)
        assertNull(attempt.startedByName)
    }

    /** An individual attempt has no starter, so it is always the caller's whoever is signed in. */
    @Test
    fun `a last attempt without a starter is the caller's`() {
        val quiz = gson.fromJson(
            """{"id":"q1","myLastAttempt":{"id":"att1","status":"IN_PROGRESS","startedBy":null}}""",
            QuizDto::class.java,
        ).toDomainOrNull()!!

        assertNull(quiz.myLastAttempt?.startedById)
        assertTrue(quiz.myLastAttempt!!.isStartedBy("u-b"))
    }
}
