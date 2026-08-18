package com.android.feature.lms.ui.coursedetail

import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.domain.model.Quiz
import com.android.feature.lms.domain.model.QuizStatus
import com.android.feature.lms.domain.model.Topic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Ringkasan stat row and the Pembelajaran feed are two views of one list, so they are derived
 * from one place. What is guarded here is that a DRAFT quiz — the teacher's unfinished work — reaches
 * neither, and that "not loaded yet" stays distinguishable from "none", the mix-up that made the
 * Kuis column read 1 while Pembelajaran showed nothing.
 */
class CourseDetailUiStateTest {

    private fun quiz(id: String, status: QuizStatus, topicId: String? = "t1", order: Int = 0) = Quiz(
        id = id,
        courseId = "c1",
        topicId = topicId,
        title = "Kuis $id",
        descriptionHtml = null,
        status = status,
        openAt = null,
        dueAt = null,
        isLocked = false,
        durationMinutes = null,
        maxAttempts = 1,
        showResults = true,
        showPoints = true,
        passingScore = null,
        order = order,
        questionCount = 0,
        totalPoints = 0,
        myAttemptCount = null,
        myLastAttempt = null,
    )

    private fun material(id: String, topicId: String? = "t1", order: Int = 0) = Material(
        id = id,
        title = "Materi $id",
        type = MaterialType.TEXT,
        topicId = topicId,
        order = order,
        isCompleted = false,
    )

    private val topic = Topic(id = "t1", title = "Bab 1", order = 0)

    private fun stateWith(quizzes: List<Quiz>, loaded: Boolean = true) = CourseDetailUiState(
        topics = TabData(items = listOf(topic), loaded = true),
        materials = TabData(items = listOf(material("m1")), loaded = true),
        assignments = TabData(loaded = true),
        quizzes = TabData(items = quizzes, loaded = loaded),
    )

    @Test
    fun `draft quiz is counted nowhere and rendered nowhere`() {
        val state = stateWith(listOf(quiz("q1", QuizStatus.DRAFT)))

        assertEquals(0, state.quizzesCount)
        assertEquals(
            emptyList<String>(),
            state.classworkSections.flatMap { it.items }.filterIsInstance<ClassworkItem.QuizWork>().map { it.quiz.id },
        )
    }

    @Test
    fun `published quiz is counted once and sits in its topic`() {
        val state = stateWith(listOf(quiz("q1", QuizStatus.PUBLISHED, order = 1)))

        assertEquals(1, state.quizzesCount)
        val section = state.classworkSections.single { it.id == "t1" }
        assertEquals(listOf("m1", "q1"), section.items.map { it.id.substringAfter('-') })
    }

    /** CLOSED is over, not hidden: a student still opens it to read the result of their attempt. */
    @Test
    fun `closed quiz stays visible`() {
        val state = stateWith(listOf(quiz("q1", QuizStatus.CLOSED)))

        assertEquals(1, state.quizzesCount)
        assertEquals(1, state.classworkSections.single { it.id == "t1" }.items.count { it.id == "q-q1" })
    }

    /** Null, not 0 — the column must read "–" while loading instead of claiming the course has none. */
    @Test
    fun `count is null until the quiz list has arrived`() {
        assertNull(stateWith(emptyList(), loaded = false).quizzesCount)
        assertEquals(0, stateWith(emptyList(), loaded = true).quizzesCount)
    }

    @Test
    fun `a mixed list counts only what the student can open`() {
        val state = stateWith(
            listOf(
                quiz("q1", QuizStatus.PUBLISHED, order = 1),
                quiz("q2", QuizStatus.DRAFT, order = 2),
                quiz("q3", QuizStatus.PUBLISHED, topicId = null, order = 3),
            ),
        )

        assertEquals(2, state.quizzesCount)
        assertEquals(
            listOf("q1", "q3"),
            state.classworkSections.flatMap { it.items }.filterIsInstance<ClassworkItem.QuizWork>().map { it.quiz.id }.sorted(),
        )
    }
}
