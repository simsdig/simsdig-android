package com.android.core.common.user.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A code this version has no name for must be seen and must come off, never be dropped without a word (SG-773). */
class ProfileMultiSelectTest {

    private val names = ProfileOptions.specialNeeds

    private fun field(value: String) = EditProfileField(
        id = "specialNeeds",
        label = "Kebutuhan Khusus",
        value = value,
        icon = FieldIcon.PERSON,
        fieldType = FieldType.MULTI_SELECT,
        options = names.map { it.label },
        optionValues = names.map { it.value },
    )

    @Test
    fun `with known needs only, the rows are the fixed list`() {
        assertEquals(names, field("").multiSelectRows(""))
        assertEquals(names, field("AUTISM").multiSelectRows("AUTISM,INDIGO"))
    }

    @Test
    fun `a stored code without a name is a ticked row of its own, above the fixed list`() {
        val rows = field("AUTISM,NEW_NEED").multiSelectRows("AUTISM,NEW_NEED")

        assertEquals(listOf(ProfileOption("NEW_NEED", "NEW_NEED")) + names, rows)
        assertTrue(multiSelectHas("AUTISM,NEW_NEED", "NEW_NEED"))
    }

    @Test
    fun `a code without a name can be taken off, and its row stays to put it back`() {
        val field = field("AUTISM,NEW_NEED")

        val without = multiSelectToggled(field.value, "NEW_NEED")

        assertEquals("AUTISM", without)
        assertFalse(multiSelectHas(without, "NEW_NEED"))
        assertEquals("NEW_NEED", field.multiSelectRows(without).first().value)
        assertEquals("AUTISM,NEW_NEED", multiSelectToggled(without, "NEW_NEED"))
    }

    @Test
    fun `changing another need keeps the code without a name`() {
        assertEquals("NEW_NEED,INDIGO", multiSelectToggled(multiSelectToggled("AUTISM,NEW_NEED", "INDIGO"), "AUTISM"))
    }

    @Test
    fun `taking the last one off leaves nothing`() {
        assertEquals("", multiSelectToggled("NEW_NEED", "NEW_NEED"))
        assertEquals("AUTISM", multiSelectToggled("", "AUTISM"))
    }

    @Test
    fun `the text on the profile names every need, also the one without a name`() {
        assertEquals("Autis, NEW_NEED", field("AUTISM,NEW_NEED").multiSelectText())
        assertEquals("NEW_NEED", field("NEW_NEED").multiSelectText())
        assertEquals("Hiperaktif, Down Syndrome", field("HYPERACTIVE,DOWN_SYNDROME").multiSelectText())
    }
}
