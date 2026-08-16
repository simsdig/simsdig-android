package com.android.feature.profile.ui.edit

import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldIcon
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserType
import com.android.feature.profile.airPutih
import com.android.feature.profile.currentUser
import com.android.feature.profile.generalUser
import com.android.feature.profile.kaltim
import com.android.feature.profile.samarinda
import com.android.feature.profile.samarindaUlu
import com.android.feature.profile.staffProfile
import com.android.feature.profile.studentProfile
import com.android.feature.profile.teacherProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The derived values on the edit form: the open field, and whether the address has moved. */
class EditProfileUiStateTest {

    private val address = UserAddress(
        province = kaltim,
        regency = samarinda,
        district = samarindaUlu,
        village = airPutih,
    )

    private fun field(id: String, value: String = "") =
        EditProfileField(id = id, label = id, value = value, icon = FieldIcon.PERSON)

    // ---- activeField ----

    @Test
    fun `the open field is the one the id points at`() {
        val state = EditProfileUiState(
            profileFields = listOf(field("hobby", "Membaca"), field("dream", "Pilot")),
            activeFieldId = "dream",
        )

        assertEquals("Pilot", state.activeField?.value)
    }

    @Test
    fun `nothing is open when no id is set, or when it names a field that is gone`() {
        val fields = listOf(field("hobby"))

        assertNull(EditProfileUiState(profileFields = fields).activeField)
        assertNull(EditProfileUiState(profileFields = fields, activeFieldId = "hobby_lama").activeField)
    }

    // ---- persistedAddress ----

    @Test
    fun `the persisted address is read from whichever profile the account carries`() {
        assertEquals(
            address,
            EditProfileUiState(currentUser = currentUser(profile = studentProfile(address = address))).persistedAddress,
        )
        assertEquals(
            address,
            EditProfileUiState(
                currentUser = currentUser(profile = teacherProfile(address = address), type = UserType.TEACHER),
            ).persistedAddress,
        )
        assertEquals(
            address,
            EditProfileUiState(
                currentUser = currentUser(profile = staffProfile(address = address), type = UserType.STAFF),
            ).persistedAddress,
        )
    }

    @Test
    fun `an account with no role profile has no address, and neither does an empty screen`() {
        assertNull(EditProfileUiState(currentUser = generalUser()).persistedAddress)
        assertNull(EditProfileUiState().persistedAddress)
    }

    // ---- isAddressDirty ----

    /**
     * The address is the one part of the form no field is typed into, so `hasPendingChanges` never
     * hears about it — comparing it against what was loaded is the only way a picked kabupaten
     * enables the save button.
     */
    @Test
    fun `an address that matches what was loaded is not a change`() {
        val state = EditProfileUiState(
            currentUser = currentUser(profile = studentProfile(address = address)),
            selectedAddress = address,
        )

        assertFalse(state.isAddressDirty)
        assertFalse(state.hasAnyPendingChanges)
    }

    @Test
    fun `a different value at any level is a change`() {
        val loaded = currentUser(profile = studentProfile(address = address))

        assertTrue(
            EditProfileUiState(
                currentUser = loaded,
                selectedAddress = address.copy(village = null),
            ).isAddressDirty
        )
        assertTrue(
            EditProfileUiState(
                currentUser = loaded,
                selectedAddress = address.copy(province = samarinda),
            ).isAddressDirty
        )
    }

    @Test
    fun `an account that never had an address and still has none is not dirty`() {
        val state = EditProfileUiState(currentUser = currentUser(profile = studentProfile(address = null)))

        assertFalse(state.isAddressDirty)
        assertFalse(state.hasAnyPendingChanges)
    }

    /** Only the four cascade levels count: street, RT/RW and the postal code are typed fields. */
    @Test
    fun `the typed parts of the address are not what makes it dirty`() {
        val state = EditProfileUiState(
            currentUser = currentUser(profile = studentProfile(address = address)),
            selectedAddress = address.copy(street = "Jl. Baru", postalCode = "75123"),
        )

        assertFalse(state.isAddressDirty)
    }

    // ---- hasAnyPendingChanges ----

    @Test
    fun `either half is enough to enable the save`() {
        val loaded = currentUser(profile = studentProfile(address = address))

        assertTrue(
            EditProfileUiState(
                currentUser = loaded,
                selectedAddress = address,
                hasPendingChanges = true,
            ).hasAnyPendingChanges
        )
        assertTrue(
            EditProfileUiState(
                currentUser = loaded,
                selectedAddress = address.copy(district = null),
            ).hasAnyPendingChanges
        )
    }
}
