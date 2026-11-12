package com.android.core.common.assessment

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentSessionTest {

    @After
    fun tearDown() {
        AssessmentSession.setActive(false)
    }

    @Test
    fun `no assessment is active until a lockdown says so`() {
        assertFalse(AssessmentSession.isActive)
        assertFalse(AssessmentSession.active.value)
    }

    @Test
    fun `the flag follows the lockdown on and off`() {
        AssessmentSession.setActive(true)
        assertTrue(AssessmentSession.isActive)

        AssessmentSession.setActive(false)
        assertFalse(AssessmentSession.isActive)
    }
}
