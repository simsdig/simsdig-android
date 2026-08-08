package com.android.core.common.error

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rollout window is the whole point of this class: for as long as some servers answer `CR-` and
 * some answer `E-`, a build has to recognise its own errors under either prefix (AND-94).
 */
class ApiErrorCodeTest {

    @Test
    fun `the same error matches under either prefix`() {
        assertTrue(ApiErrorCode.matches("E-520006", "E-520006"))
        assertTrue(ApiErrorCode.matches("CR-520006", "E-520006"))
    }

    @Test
    fun `a different serial never matches`() {
        assertFalse(ApiErrorCode.matches("E-520007", "E-520006"))
        assertFalse(ApiErrorCode.matches("CR-520007", "E-520006"))
    }

    @Test
    fun `a missing or blank code matches nothing`() {
        assertFalse(ApiErrorCode.matches(null, "E-520006"))
        assertFalse(ApiErrorCode.matches("   ", "E-520006"))
        assertNull(ApiErrorCode.serial(null))
        assertNull(ApiErrorCode.serial(""))
    }

    @Test
    fun `the prefix is stripped and surrounding whitespace ignored`() {
        assertEquals("520006", ApiErrorCode.serial(" E-520006 "))
        assertEquals("520006", ApiErrorCode.serial("CR-520006"))
        assertEquals("520006", ApiErrorCode.serial("520006"))
    }

    @Test
    fun `a code that carries no known prefix is left alone`() {
        assertEquals("VALIDATION_FAILED", ApiErrorCode.serial("VALIDATION_FAILED"))
        assertFalse(ApiErrorCode.matches("VALIDATION_FAILED", "E-520006"))
    }
}
