package com.android.core.common.access

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityViolationTest {

    @Test
    fun `submitting violation reports derives access to Pelanggaran`() {
        val ability = Ability.from(listOf("submit:violation"))

        assertTrue(ability.can(AccessCatalog.accessViolation))
        assertTrue(ability.can(Access("submit", "violation")))
        assertFalse(ability.can(AccessCatalog.manageViolation))
    }

    @Test
    fun `managing violations derives access and satisfies submit through the wildcard`() {
        val ability = Ability.from(listOf("manage:violation"))

        assertTrue(ability.can(AccessCatalog.accessViolation))
        assertTrue(ability.can(Access("submit", "violation")))
        assertTrue(ability.can(AccessCatalog.manageViolation))
    }

    @Test
    fun `an account with neither permission gets no violation access`() {
        val ability = Ability.from(listOf("submit:achievement", "read:attendance"))

        assertFalse(ability.can(AccessCatalog.accessViolation))
        assertFalse(ability.canExactly(AccessCatalog.accessViolation))
    }

    @Test
    fun `access is a derived rule, so it holds literally once either permission is present`() {
        assertTrue(Ability.from(listOf("submit:violation")).canExactly(AccessCatalog.accessViolation))
        assertTrue(Ability.from(listOf("manage:violation")).canExactly(AccessCatalog.accessViolation))
    }
}
