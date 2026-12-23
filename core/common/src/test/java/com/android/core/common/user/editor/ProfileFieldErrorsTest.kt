package com.android.core.common.user.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The path of a refused value, as Core sends it, against the input it has to open. */
class ProfileFieldErrorsTest {

    @Test
    fun `an entry of a list belongs to the input that holds the list`() {
        assertEquals("specialNeeds", profileFieldIdForServerPath("profile.specialNeeds.0"))
        assertEquals("specialNeeds", profileFieldIdForServerPath("profile.specialNeeds.12"))
        assertEquals("father_specialNeeds", profileFieldIdForServerPath("profile.father.specialNeeds.0"))
        assertEquals("guardian_specialNeeds", profileFieldIdForServerPath("profile.guardian.specialNeeds.3"))
    }

    @Test
    fun `a path without an entry keeps its input`() {
        assertEquals("specialNeeds", profileFieldIdForServerPath("profile.specialNeeds"))
        assertEquals("hobby", profileFieldIdForServerPath("profile.hobby"))
        assertEquals("nickname", profileFieldIdForServerPath("user.nickname"))
        assertEquals("mother_nik", profileFieldIdForServerPath("profile.mother.nik"))
        assertEquals("address_postal_code", profileFieldIdForServerPath("profile.address.postalCode"))
        assertEquals("address_street", profileFieldIdForServerPath("profile.address.street"))
        assertEquals("npwp", profileFieldIdForServerPath("profile.taxNumber"))
    }

    @Test
    fun `a path that names no input has none`() {
        listOf("", "profile.", "0").forEach { assertNull(it, profileFieldIdForServerPath(it)) }
    }
}
