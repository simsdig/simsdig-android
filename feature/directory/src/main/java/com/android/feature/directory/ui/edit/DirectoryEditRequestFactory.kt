package com.android.feature.directory.ui.edit

import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.remote.dto.request.AddressRequest
import com.android.core.common.user.remote.dto.request.CurrentUserRequest
import com.android.core.common.user.remote.dto.request.FatherRequest
import com.android.core.common.user.remote.dto.request.GuardianRequest
import com.android.core.common.user.remote.dto.request.LocationItemRequest
import com.android.core.common.user.remote.dto.request.MotherRequest
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.dto.request.ProfileRequest
import com.android.core.common.user.remote.dto.request.UserRequest
import com.android.feature.directory.domain.model.DirectoryKind

/**
 * Turns the edit form's state into the `{ type, user, profile }` body
 * `PATCH /api/users/{userId}` expects, carrying **only the fields the operator touched**.
 *
 * That is the difference from the self-service assembly in `EditProfileViewModel`, which rebuilds
 * the whole profile every save: an admin editing one column of someone else's record should not
 * re-send forty others, because every key present is a key Core validates and writes.
 *
 * Three rules decide what a touched field becomes:
 * - untouched → the key is absent ([Patchable.Unset], which the shared type adapter omits);
 * - touched and cleared → literal JSON `null`, the only way to erase a column;
 * - touched and filled → the value, converted to the column's type.
 *
 * `type` is always present and always the person's own — Core discriminates the request body on it
 * (`v.variant('type', …)`), so the wrong value fails the entire parse, not one field.
 */
class DirectoryEditRequestFactory(
    private val kind: DirectoryKind,
    private val fields: List<EditProfileField>,
    /** The values as first built from the loaded record; anything differing from these is a write. */
    private val baseline: Map<String, String>,
    private val address: UserAddress?,
    private val addressDirty: Boolean,
    private val nationality: LocationItem?,
    /**
     * The ISO code the record was loaded with. Compared against instead of the `nationality`
     * field's text because that field shows a country *name*, which changes on its own the moment
     * the country list finishes loading and resolves the code — a rebuild, not an edit.
     */
    private val nationalityBaselineCode: String?,
    private val addressCountry: LocationItem?,
    /** Null when the record has no wali block at all (guru/tendik); see [guardianRequest]. */
    private val guardianEnabled: Boolean?,
    private val guardianEnabledBaseline: Boolean?,
) {

    fun build(): CurrentUserRequest = CurrentUserRequest(
        type = Patchable.Value(kind.name),
        user = userRequest(),
        profile = profileRequest(),
    )

    /** Whether anything at all changed — the screen keeps its Simpan button off until it did. */
    fun hasChanges(): Boolean =
        addressDirty ||
            guardianEnabled != guardianEnabledBaseline ||
            nationalityPatchable() != Patchable.Unset ||
            dirtyIds().isNotEmpty()

    /**
     * The ids whose *displayed text* is derived rather than typed, and so is not evidence of an
     * edit. Both are decided on codes elsewhere; see [nationalityPatchable] and [addressDirty].
     */
    fun isDerivedField(id: String): Boolean = id in DERIVED_FIELD_IDS

    // ---- user ----

    private fun userRequest(): UserRequest? {
        val name = touched("name")
        val email = touched("email")
        val emailVerified = touched("emailVerified")
        val secondaryEmail = touched("secondaryEmail")
        if (name == null && email == null && emailVerified == null && secondaryEmail == null) return null
        return UserRequest(
            // `name` and `email` are plain non-null columns server-side: blanking them is not a
            // clear, it is a rejection, so an empty edit is simply not sent.
            name = name?.takeIf { it.isNotBlank() },
            email = email?.takeIf { it.isNotBlank() },
            emailVerified = emailVerified?.toBooleanStrictOrNull(),
            secondaryEmail = secondaryEmail.toStringPatchable(),
        )
    }

    // ---- profile ----

    private fun profileRequest(): ProfileRequest? {
        val request = ProfileRequest(
            nickname = patchableString("nickname"),
            nisn = patchableString("nisn"),
            nipd = patchableString("nipd"),
            nik = patchableString("nik"),
            nip = patchableString("nip"),
            nuptk = patchableString("nuptk"),
            skhun = patchableString("skhun"),
            birthCertificateNumber = patchableString("birthCertificateNumber"),
            familyCardNumber = patchableString("familyCardNumber"),
            taxNumber = patchableString("npwp"),
            taxName = patchableString("taxName"),
            birthPlace = patchableString("birthPlace"),
            birthDate = patchableString("birthDate"),
            gender = patchableString("gender"),
            religion = patchableString("religion"),
            bloodType = patchableString("bloodType"),
            phone = patchablePhone("phone"),
            landline = patchablePhone("landline"),
            hobby = patchableString("hobby"),
            dream = patchableString("dream"),
            languageAtHome = patchableString("languageAtHome"),
            residenceType = patchableString("residenceType"),
            transportationMode = patchableString("transportationMode"),
            familyStatus = patchableString("familyStatus"),
            registrationType = patchableString("registrationType"),
            entryDate = patchableString("entryDate"),
            elementarySchool = patchableString("elementarySchool"),
            juniorHighSchool = patchableString("juniorHighSchool"),
            seniorHighSchool = patchableString("seniorHighSchool"),
            employmentStatus = patchableString("employmentStatus"),
            rank = patchableString("rank"),
            maritalStatus = patchableString("maritalStatus"),
            spouseName = patchableString("spouseName"),
            spouseNip = patchableString("spouseNip"),
            spouseOccupation = patchableString("spouseOccupation"),
            pipEligibilityReason = patchableString("pipEligibilityReason"),
            pipRejectionReason = patchableString("pipRejectionReason"),

            height = patchableInt("height"),
            weight = patchableInt("weight"),
            headCircumference = patchableInt("headCircumference"),
            distance = patchableInt("distance"),
            travelTime = patchableInt("travelTime"),
            birthOrder = patchableInt("birthOrder"),
            siblings = patchableInt("siblings"),
            // Core keeps both columns and the two must not disagree; the form shows one input.
            numberOfSiblings = patchableInt("siblings"),
            stepSiblings = patchableInt("stepSiblings"),
            adoptedSiblings = patchableInt("adoptedSiblings"),

            hasFormalPaud = patchableBoolean("hasFormalPaud"),
            hasNonFormalPaud = patchableBoolean("hasNonFormalPaud"),
            kpsPkh = patchableBoolean("kpsPkh"),
            kip = patchableBoolean("kip"),
            pip = patchableBoolean("pip"),

            specialNeeds = patchableList("specialNeeds"),
            nationality = nationalityPatchable(),

            father = fatherPatchable(),
            mother = motherPatchable(),
            guardian = guardianRequest(),
            address = addressPatchable(),
        )
        return request.takeIf { it != EMPTY_PROFILE }
    }

    /**
     * The column stores a two-letter ISO code, which only the picker knows — so this is decided on
     * codes, not on what the field is displaying. The picker can set a country but not unset one,
     * hence no clear branch.
     */
    private fun nationalityPatchable(): Patchable<String> {
        val code = nationality?.code?.takeIf { it.isNotBlank() } ?: return Patchable.Unset
        if (code.equals(nationalityBaselineCode.orEmpty(), ignoreCase = true)) return Patchable.Unset
        return Patchable.Value(code.uppercase())
    }

    /**
     * The address travels as one object, so a change to any part re-sends the whole of it — that is
     * how the column is shaped, and it is what the self-service editor does too. `location` is left
     * [Patchable.Unset] because this form has no map picker to set it from.
     */
    private fun addressPatchable(): Patchable<AddressRequest> {
        val touchedParts = ADDRESS_TEXT_IDS.any { touched(it) != null }
        if (!addressDirty && !touchedParts) return Patchable.Unset
        val country = addressCountry ?: address?.country
        return Patchable.Value(
            AddressRequest(
                street = value("address_street").toStringPatchable(),
                // Core zero-pads RT/RW to three digits; sending "7" and "007" for the same house
                // would otherwise read as a change on the next load.
                rt = value("address_rt")?.padStart(3, '0').toStringPatchable(),
                rw = value("address_rw")?.padStart(3, '0').toStringPatchable(),
                village = address?.village.toLocationPatchable(),
                district = address?.district.toLocationPatchable(),
                city = address?.regency.toLocationPatchable(),
                province = address?.province.toLocationPatchable(),
                country = country.toLocationPatchable(),
                postalCode = value("address_postal_code").toStringPatchable(),
            ),
        )
    }

    /**
     * Ayah and ibu as partials of their own: only the leaves the operator touched are sent, so
     * editing a father's phone does not restate his NIK. Core models the two as separate schemas
     * with identical shapes, hence the two near-identical functions.
     */
    private fun fatherPatchable(): Patchable<FatherRequest> {
        if (!anyParentLeafTouched("father")) return Patchable.Unset
        return Patchable.Value(
            FatherRequest(
                name = patchableString("father_name"),
                nik = patchableString("father_nik"),
                birthPlace = patchableString("father_birthPlace"),
                birthDate = patchableString("father_birthDate"),
                education = patchableString("father_education"),
                occupation = patchableString("father_occupation"),
                income = patchableString("father_income"),
                phone = patchablePhone("father_phone"),
                specialNeeds = patchableList("father_specialNeeds"),
            ),
        )
    }

    private fun motherPatchable(): Patchable<MotherRequest> {
        if (!anyParentLeafTouched("mother")) return Patchable.Unset
        return Patchable.Value(
            MotherRequest(
                name = patchableString("mother_name"),
                nik = patchableString("mother_nik"),
                birthPlace = patchableString("mother_birthPlace"),
                birthDate = patchableString("mother_birthDate"),
                education = patchableString("mother_education"),
                occupation = patchableString("mother_occupation"),
                income = patchableString("mother_income"),
                phone = patchablePhone("mother_phone"),
                specialNeeds = patchableList("mother_specialNeeds"),
            ),
        )
    }

    private fun anyParentLeafTouched(prefix: String): Boolean =
        PARENT_LEAVES.any { touched("${prefix}_$it") != null }

    /**
     * The wali block is switchable: turning it off clears the relation outright, which is a `null`
     * on the object rather than a blanking of each leaf.
     */
    private fun guardianRequest(): Patchable<GuardianRequest> {
        if (guardianEnabled == false && guardianEnabledBaseline == true) return Patchable.Null
        if (guardianEnabled != true) return Patchable.Unset
        val turnedOn = guardianEnabledBaseline != true
        if (!anyParentLeafTouched("guardian") && !turnedOn) return Patchable.Unset
        return Patchable.Value(
            GuardianRequest(
                name = patchableString("guardian_name"),
                nik = patchableString("guardian_nik"),
                birthPlace = patchableString("guardian_birthPlace"),
                birthDate = patchableString("guardian_birthDate"),
                education = patchableString("guardian_education"),
                occupation = patchableString("guardian_occupation"),
                income = patchableString("guardian_income"),
                phone = patchablePhone("guardian_phone"),
                specialNeeds = patchableList("guardian_specialNeeds"),
            ),
        )
    }

    // ---- primitives ----

    /**
     * The ids whose value differs from the loaded record — i.e. exactly what a save will send.
     * Public because that is also the right set to validate: an existing NIP that predates the
     * 18-digit rule must not block an edit to someone's phone number.
     */
    fun changedFieldIds(): List<String> =
        fields.map { it.id }.filter { !isDerivedField(it) && touched(it) != null }

    private fun dirtyIds(): List<String> = changedFieldIds()

    /** The field's current value if it differs from what was loaded, else null (= do not send). */
    private fun touched(id: String): String? {
        val field = fields.firstOrNull { it.id == id } ?: return null
        val normalised = field.value.normaliseEmpty()
        if (normalised == baseline[id]?.normaliseEmpty()) return null
        return normalised
    }

    private fun value(id: String): String? =
        fields.firstOrNull { it.id == id }?.value?.normaliseEmpty()?.takeIf { it.isNotBlank() }

    private fun patchableString(id: String): Patchable<String> = touched(id).toStringPatchable()

    private fun patchableInt(id: String): Patchable<Int> {
        val touched = touched(id) ?: return Patchable.Unset
        if (touched.isBlank()) return Patchable.Null
        return touched.toIntOrNull()?.let { Patchable.Value(it) } ?: Patchable.Unset
    }

    private fun patchableBoolean(id: String): Patchable<Boolean> {
        val touched = touched(id) ?: return Patchable.Unset
        if (touched.isBlank()) return Patchable.Null
        return touched.toBooleanStrictOrNull()?.let { Patchable.Value(it) } ?: Patchable.Unset
    }

    private fun patchableList(id: String): Patchable<List<String>> {
        val touched = touched(id) ?: return Patchable.Unset
        val values = touched.split(",").filter { it.isNotBlank() }
        return if (values.isEmpty()) Patchable.Null else Patchable.Value(values)
    }

    /**
     * The editor stores a phone as `62…` after the edit sheet normalises it; the column holds the
     * local `0…` form, matching what the self-service editor writes.
     */
    private fun patchablePhone(id: String): Patchable<String> {
        val touched = touched(id) ?: return Patchable.Unset
        if (touched.isBlank()) return Patchable.Null
        val digits = touched.filter { it.isDigit() }
        val local = if (digits.startsWith("62") && digits.length > 10) "0" + digits.substring(2) else digits
        return Patchable.Value(local)
    }

    private fun String?.toStringPatchable(): Patchable<String> = when {
        this == null -> Patchable.Unset
        isBlank() -> Patchable.Null
        else -> Patchable.Value(this)
    }

    private fun LocationItem?.toLocationPatchable(): Patchable<LocationItemRequest> =
        if (this == null) Patchable.Null else Patchable.Value(LocationItemRequest(code = code, name = name))

    /** The editor writes "-" for an empty read-only value; it is not a character anyone typed. */
    private fun String.normaliseEmpty(): String = if (this == "-") "" else this

    private companion object {
        val EMPTY_PROFILE = ProfileRequest()

        val DERIVED_FIELD_IDS = setOf("nationality", "address_country")

        val PARENT_LEAVES = listOf(
            "name", "nik", "birthPlace", "birthDate", "education",
            "occupation", "income", "phone", "specialNeeds",
        )

        /**
         * `address_country` is absent on purpose: like `nationality` it renders a name resolved
         * from a code, so [addressDirty] — which compares codes — is the honest test for it.
         */
        val ADDRESS_TEXT_IDS = listOf(
            "address_street", "address_rt", "address_rw", "address_postal_code",
        )
    }
}
