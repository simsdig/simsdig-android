package com.android.feature.lms.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SubjectIdentityTest {

    @Test
    fun `same input yields the same accent`() {
        assertEquals(
            subjectIdentity("Matematika Wajib", "Matematika").accent,
            subjectIdentity("Matematika Wajib", "Matematika").accent,
        )
    }

    @Test
    fun `courses of the same subject share an accent`() {
        assertEquals(
            subjectIdentity("Matematika Wajib", "Matematika").accent,
            subjectIdentity("Matematika Peminatan", "Matematika").accent,
        )
    }

    @Test
    fun `different subjects get different accents`() {
        assertNotEquals(
            subjectIdentity("Fisika", "Fisika").accent,
            subjectIdentity("Matematika", "Matematika").accent,
        )
    }

    @Test
    fun `unknown subject falls back deterministically`() {
        assertEquals(
            subjectIdentity("Kelas Misteri", "").accent,
            subjectIdentity("Kelas Misteri", "").accent,
        )
    }

    @Test
    fun `container is a translucent tint of the accent`() {
        val identity = subjectIdentity("Kimia", "Kimia")
        assertEquals(identity.accent.value, identity.container.copy(alpha = 1f).value)
    }
}
