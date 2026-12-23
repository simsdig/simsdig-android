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

class DirectoryEditRequestFactory(
    private val kind: DirectoryKind,
    private val fields: List<EditProfileField>,
    private val baseline: Map<String, String>,
    private val address: UserAddress?,
    private val addressDirty: Boolean,
    private val nationality: LocationItem?,
    private val nationalityBaselineCode: String?,
    private val addressCountry: LocationItem?,
    private val guardianEnabled: Boolean?,
    private val guardianEnabledBaseline: Boolean?,
) {

    fun build(): CurrentUserRequest = CurrentUserRequest(
        type = Patchable.Value(kind.name),
        user = userRequest(),
        profile = profileRequest(),
    )

    fun hasChanges(): Boolean =
        addressDirty ||
            guardianEnabled != guardianEnabledBaseline ||
            nationalityPatchable() != Patchable.Unset ||
            dirtyIds().isNotEmpty()

    fun isDerivedField(id: String): Boolean = id in DERIVED_FIELD_IDS

    private fun userRequest(): UserRequest? {
        val name = touched("name")
        val email = touched("email")
        val emailVerified = touched("emailVerified")
        val secondaryEmail = touched("secondaryEmail")
        val nickname = touched("nickname")
        if (listOf(name, email, emailVerified, secondaryEmail, nickname).all { it == null }) return null
        return UserRequest(
            name = name?.takeIf { it.isNotBlank() },
            email = email?.takeIf { it.isNotBlank() },
            emailVerified = emailVerified?.toBooleanStrictOrNull(),
            secondaryEmail = secondaryEmail.toStringPatchable(),
            nickname = nickname.toStringPatchable(),
        )
    }

    private fun profileRequest(): ProfileRequest? {
        val request = ProfileRequest(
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

    private fun nationalityPatchable(): Patchable<String> {
        val code = nationality?.code?.takeIf { it.isNotBlank() } ?: return Patchable.Unset
        if (code.equals(nationalityBaselineCode.orEmpty(), ignoreCase = true)) return Patchable.Unset
        return Patchable.Value(code.uppercase())
    }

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
                specialNeeds = parentSpecialNeeds("father"),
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
                specialNeeds = parentSpecialNeeds("mother"),
            ),
        )
    }

    private fun anyParentLeafTouched(prefix: String): Boolean =
        PARENT_LEAVES.any { touched("${prefix}_$it") != null }

    /** Core stores an empty list when a parent block leaves this one out, so an untouched list is sent as it is. */
    private fun parentSpecialNeeds(prefix: String): Patchable<List<String>> {
        val id = "${prefix}_specialNeeds"
        return (touched(id) ?: value(id))?.toListPatchable() ?: Patchable.Unset
    }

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
                specialNeeds = parentSpecialNeeds("guardian"),
            ),
        )
    }

    fun changedFieldIds(): List<String> =
        fields.map { it.id }.filter { !isDerivedField(it) && touched(it) != null }

    private fun dirtyIds(): List<String> = changedFieldIds()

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

    private fun patchableList(id: String): Patchable<List<String>> =
        touched(id)?.toListPatchable() ?: Patchable.Unset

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

    private fun String.toListPatchable(): Patchable<List<String>> {
        val values = split(",").filter { it.isNotBlank() }
        return if (values.isEmpty()) Patchable.Null else Patchable.Value(values)
    }

    private fun LocationItem?.toLocationPatchable(): Patchable<LocationItemRequest> =
        if (this == null) Patchable.Null else Patchable.Value(LocationItemRequest(code = code, name = name))

    private fun String.normaliseEmpty(): String = if (this == "-") "" else this

    private companion object {
        val EMPTY_PROFILE = ProfileRequest()

        val DERIVED_FIELD_IDS = setOf("nationality", "address_country")

        val PARENT_LEAVES = listOf(
            "name", "nik", "birthPlace", "birthDate", "education",
            "occupation", "income", "phone", "specialNeeds",
        )

        val ADDRESS_TEXT_IDS = listOf(
            "address_street", "address_rt", "address_rw", "address_postal_code",
        )
    }
}
