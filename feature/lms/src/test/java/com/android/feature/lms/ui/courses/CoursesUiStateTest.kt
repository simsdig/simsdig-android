package com.android.feature.lms.ui.courses

import com.android.feature.lms.domain.model.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoursesUiStateTest {

    private fun course(
        id: String,
        name: String,
        subject: String = "",
        className: String = "",
        teacher: String = "",
    ) = Course(
        id = id,
        name = name,
        subject = subject,
        className = className,
        teacherName = teacher,
        materialCount = 0,
        assignmentCount = 0,
    )

    private val sample = listOf(
        course("1", "Matematika Wajib", "Matematika", "XII IPA 1", "Pak Budi"),
        course("2", "Biologi", "Biologi", "XII IPA 1", "Bu Sari"),
        course("3", "Fisika", "Fisika", "XII IPA 2", "Pak Andi"),
    )

    @Test
    fun `query matches teacher name`() {
        val state = CoursesUiState(courses = sample, query = "budi")
        assertEquals(listOf("1"), state.filteredCourses.map { it.id })
    }

    @Test
    fun `query is case insensitive`() {
        val state = CoursesUiState(courses = sample, query = "FISIKA")
        assertEquals(listOf("3"), state.filteredCourses.map { it.id })
    }

    @Test
    fun `subject filter narrows to that subject`() {
        val state = CoursesUiState(courses = sample, subjectFilter = "Biologi")
        assertEquals(listOf("2"), state.filteredCourses.map { it.id })
    }

    @Test
    fun `blank query returns all courses`() {
        val state = CoursesUiState(courses = sample, query = "   ")
        assertEquals(3, state.filteredCourses.size)
    }

    @Test
    fun `no match sets isNoResult`() {
        val state = CoursesUiState(courses = sample, query = "zzz")
        assertTrue(state.filteredCourses.isEmpty())
        assertTrue(state.isNoResult)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `subjects are distinct and sorted`() {
        val state = CoursesUiState(courses = sample)
        assertEquals(listOf("Biologi", "Fisika", "Matematika"), state.subjects)
    }

    @Test
    fun `empty courses is empty and not no-result`() {
        val state = CoursesUiState(courses = emptyList())
        assertTrue(state.isEmpty)
        assertFalse(state.isNoResult)
    }
}
