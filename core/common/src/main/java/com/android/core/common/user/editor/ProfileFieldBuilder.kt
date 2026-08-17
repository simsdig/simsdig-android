package com.android.core.common.user.editor

import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile

/**
 * Turns a profile into the list of fields an editor renders.
 *
 * This is the field-construction half of the editor engine, lifted out of
 * `:feature:profile`'s `EditProfileViewModel` so the self-service form and the admin form in
 * `:feature:directory` build the *same* list. What differs between them is a [ProfileFieldPolicy],
 * not a second copy of the list: the admin policy unlocks the school-managed identity numbers and
 * the account fields, and nothing else changes.
 *
 * The output is data — no Compose, no Android UI — so a field list can be built and asserted in a
 * plain unit test. `:core:designsystem` maps [FieldIcon] and [FieldKeyboard] when it renders.
 */
class ProfileFieldBuilder(
    private val policy: ProfileFieldPolicy = ProfileFieldPolicy.SelfService,
) {

    /**
     * @param currentValues the values already on screen, keyed by field id. Only the free-text
     *   address inputs read this: rebuilding the list after a cascade step (provinsi → kabupaten →
     *   …) must not wipe a street or postal code the user has typed but not yet saved. Blank and
     *   `"-"` count as absent, matching how the editor reads its own fields.
     */
    fun build(
        user: UserInfo,
        profile: UserProfile,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null,
        currentValues: Map<String, String> = emptyMap(),
    ): List<EditProfileField> {
        val fields = mutableListOf<EditProfileField>()

        fields += EditProfileField(
            id = "name",
            label = "Nama Lengkap",
            value = user.name,
            icon = FieldIcon.PERSON,
            section = FieldSection.ACCOUNT_INFO,
            isEditable = policy.accountFieldsEditable,
        )
        fields += EditProfileField(
            id = "email",
            label = "Email",
            value = user.email,
            icon = FieldIcon.EMAIL,
            keyboardType = FieldKeyboard.EMAIL,
            section = FieldSection.ACCOUNT_INFO,
            fieldType = FieldType.EMAIL,
            isEditable = policy.accountFieldsEditable,
            validator = ProfileFieldValidators.email(required = true),
        )
        fields += EditProfileField(
            id = "secondaryEmail",
            label = "Email Sekunder",
            value = user.secondaryEmail ?: "",
            icon = FieldIcon.EMAIL,
            keyboardType = FieldKeyboard.EMAIL,
            section = FieldSection.ACCOUNT_INFO,
            fieldType = FieldType.EMAIL,
            placeholder = "Tambahkan email sekunder",
            validator = ProfileFieldValidators.email(required = false),
        )
        // Only the admin variant of `PATCH /api/users/{id}` accepts `emailVerified`; the
        // self-service body has no such key, so the field is not merely locked there, it is absent.
        // `active` is deliberately not a field: deactivation is a confirmed action with a stated
        // consequence (a teacher's LMS courses get flagged), which AND-77 owns.
        if (policy.accountFieldsEditable) {
            fields += dropdown(
                id = "emailVerified",
                label = "Email Terverifikasi",
                value = user.emailVerified.toString(),
                icon = FieldIcon.VERIFIED,
                section = FieldSection.ACCOUNT_INFO,
                options = ProfileOptions.yesNo,
                placeholder = "Pilih Ya/Tidak",
            )
        }

        when (profile) {
            is UserProfile.Student -> fields.addStudentFields(
                profile = profile,
                nickname = user.nickname,
                address = address,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry,
                currentValues = currentValues,
            )
            is UserProfile.Teacher -> fields.addTeacherFields(
                profile = profile,
                address = address,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry,
                currentValues = currentValues,
            )
            is UserProfile.Staff -> fields.addStaffFields(
                profile = profile,
                address = address,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry,
                currentValues = currentValues,
            )
            UserProfile.General -> Unit
        }

        return fields
    }

    // === Siswa ===

    private fun MutableList<EditProfileField>.addStudentFields(
        profile: UserProfile.Student,
        nickname: String?,
        address: UserAddress?,
        selectedNationality: LocationItem?,
        selectedAddressCountry: LocationItem?,
        currentValues: Map<String, String>,
    ) {
        add(
            EditProfileField(
                id = "nickname",
                label = "Nama Panggilan",
                value = nickname ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.STUDENT_IDENTITY,
                placeholder = "Masukkan nama panggilan",
            )
        )
        add(
            EditProfileField(
                id = "nisn",
                label = "NISN",
                value = profile.nisn ?: "-",
                icon = FieldIcon.BADGE,
                keyboardType = FieldKeyboard.NUMBER,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NISN,
                placeholder = "Nomor Induk Siswa Nasional",
                validator = ProfileFieldValidators.digitsWithMaxLength(10, "NISN maksimal 10 digit"),
            )
        )
        add(
            EditProfileField(
                id = "nipd",
                label = "NIPD",
                value = profile.nipd ?: "-",
                icon = FieldIcon.BADGE,
                keyboardType = FieldKeyboard.NUMBER,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Induk Peserta Didik",
                validator = ProfileFieldValidators.digitsWithMaxLength(10, "NIPD maksimal 10 digit"),
            )
        )
        if (policy.schoolRecordFieldsVisible) {
            add(
                EditProfileField(
                    id = "skhun",
                    label = "No. SKHUN",
                    value = profile.skhun ?: "",
                    icon = FieldIcon.CARD,
                    section = FieldSection.STUDENT_IDENTITY,
                    placeholder = "Nomor SKHUN",
                )
            )
        }
        add(
            EditProfileField(
                id = "birthCertificateNumber",
                label = "No. Akta Kelahiran",
                value = profile.birthCertificateNumber ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.STUDENT_IDENTITY,
                placeholder = "Masukkan nomor akta kelahiran",
            )
        )
        add(
            dropdown(
                id = "bloodType",
                label = "Golongan Darah",
                value = profile.bloodType ?: "",
                icon = FieldIcon.FAVORITE,
                section = FieldSection.STUDENT_IDENTITY,
                options = ProfileOptions.bloodType,
                placeholder = "Pilih golongan darah",
            )
        )
        add(
            EditProfileField(
                id = "height",
                label = "Tinggi Badan (cm)",
                value = profile.height?.toString() ?: "",
                icon = FieldIcon.HEIGHT,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 170",
                validator = policy.rules.height,
            )
        )
        add(
            EditProfileField(
                id = "weight",
                label = "Berat Badan (kg)",
                value = profile.weight?.toString() ?: "",
                icon = FieldIcon.WEIGHT,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 60",
                validator = policy.rules.weight,
            )
        )
        add(
            EditProfileField(
                id = "headCircumference",
                label = "Lingkar Kepala (cm)",
                value = profile.headCircumference?.toString() ?: "",
                icon = FieldIcon.HEIGHT,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 52",
                validator = policy.rules.headCircumference,
            )
        )

        add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "-",
                icon = FieldIcon.CARD,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan",
                validator = ProfileFieldValidators::nik,
            )
        )
        add(
            EditProfileField(
                id = "familyCardNumber",
                label = "No. Kartu Keluarga",
                value = profile.familyCardNumber ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Nomor Kartu Keluarga",
                validator = ProfileFieldValidators::familyCardNumber,
            )
        )
        add(
            EditProfileField(
                id = "nationality",
                label = "Kewarganegaraan",
                value = selectedNationality?.name ?: (profile.nationality ?: ""),
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih kewarganegaraan",
            )
        )
        add(
            EditProfileField(
                id = "birthPlace",
                label = "Tempat Lahir",
                value = profile.birthPlace ?: "-",
                icon = FieldIcon.LOCATION,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Masukkan tempat lahir",
            )
        )
        add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "-",
                icon = FieldIcon.CALENDAR,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir",
            )
        )
        add(
            dropdown(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "-",
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.gender,
                placeholder = "Pilih jenis kelamin",
            )
        )
        add(
            dropdown(
                id = "religion",
                label = "Agama & Kepercayaan",
                value = profile.religion ?: "-",
                icon = FieldIcon.CHURCH,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.religion,
                placeholder = "Pilih agama",
            )
        )
        add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "-",
                icon = FieldIcon.PHONE,
                keyboardType = FieldKeyboard.PHONE,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = ProfileFieldValidators::phone,
            )
        )
        add(
            dropdown(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.specialNeeds,
                placeholder = "Pilih kebutuhan khusus",
                fieldType = FieldType.MULTI_SELECT,
            )
        )

        addAddressFields(address, selectedAddressCountry, currentValues)

        add(
            EditProfileField(
                id = "hobby",
                label = "Hobi",
                value = profile.hobby ?: "",
                icon = FieldIcon.SPORTS,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Membaca, Olahraga",
            )
        )
        add(
            EditProfileField(
                id = "dream",
                label = "Cita-cita",
                value = profile.dream ?: "",
                icon = FieldIcon.STAR,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Menjadi Dokter",
            )
        )
        add(
            EditProfileField(
                id = "languageAtHome",
                label = "Bahasa di Rumah",
                value = profile.languageAtHome ?: "",
                icon = FieldIcon.DESCRIPTION,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Indonesia",
            )
        )
        add(
            EditProfileField(
                id = "landline",
                label = "Telepon di Rumah",
                value = profile.landline ?: "",
                icon = FieldIcon.PHONE,
                keyboardType = FieldKeyboard.PHONE,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 02112345678",
                validator = ProfileFieldValidators::landline,
            )
        )
        add(
            dropdown(
                id = "residenceType",
                label = "Tempat Tinggal",
                value = profile.residenceType ?: "",
                icon = FieldIcon.HOME,
                section = FieldSection.STUDENT_LIFE,
                options = ProfileOptions.residenceType,
                placeholder = "Pilih tempat tinggal",
            )
        )
        add(
            dropdown(
                id = "transportationMode",
                label = "Transportasi ke Sekolah",
                value = profile.transportationMode ?: "",
                icon = FieldIcon.DIRECTIONS,
                section = FieldSection.STUDENT_LIFE,
                options = ProfileOptions.transportationMode,
                placeholder = "Pilih moda transportasi",
            )
        )
        add(
            EditProfileField(
                id = "distance",
                label = "Jarak ke Sekolah (km)",
                value = profile.distance?.toString() ?: "",
                icon = FieldIcon.DISTANCE,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 5",
                validator = policy.rules.distance,
            )
        )
        add(
            EditProfileField(
                id = "travelTime",
                label = "Waktu Tempuh (menit)",
                value = profile.travelTime?.toString() ?: "",
                icon = FieldIcon.TIME,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 30",
                validator = policy.rules.travelTime,
            )
        )

        // === FAMILY_INFO — Data Keluarga ===
        add(
            dropdown(
                id = "familyStatus",
                label = "Status Keluarga",
                value = profile.familyStatus ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.FAMILY_INFO,
                options = ProfileOptions.familyStatus,
                placeholder = "Pilih status keluarga",
            )
        )
        add(
            EditProfileField(
                id = "birthOrder",
                label = "Anak ke-",
                value = profile.birthOrder?.toString() ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 1",
                validator = policy.rules.birthOrder,
            )
        )
        add(
            EditProfileField(
                id = "siblings",
                label = "Jumlah Saudara Kandung",
                value = (profile.siblings ?: profile.numberOfSiblings)?.toString() ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 2",
                validator = policy.rules.siblingCount,
            )
        )
        add(
            EditProfileField(
                id = "stepSiblings",
                label = "Jumlah Saudara Tiri",
                value = profile.stepSiblings?.toString() ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 0",
                validator = policy.rules.siblingCount,
            )
        )
        add(
            EditProfileField(
                id = "adoptedSiblings",
                label = "Jumlah Saudara Angkat",
                value = profile.adoptedSiblings?.toString() ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Contoh: 0",
                validator = policy.rules.siblingCount,
            )
        )

        addParentFields("father", profile.father)
        addParentFields("mother", profile.mother)
        addGuardianFields(profile.guardian)

        add(
            dropdown(
                id = "registrationType",
                label = "Jenis Pendaftaran",
                value = profile.registrationType ?: "",
                icon = FieldIcon.BADGE,
                section = FieldSection.EDUCATION_HISTORY,
                options = ProfileOptions.registrationType,
                placeholder = "Pilih jenis pendaftaran",
                isEditable = policy.enrollmentFieldsEditable,
            )
        )
        add(
            EditProfileField(
                id = "entryDate",
                label = "Tanggal Masuk",
                value = profile.entryDate ?: "",
                icon = FieldIcon.CALENDAR,
                section = FieldSection.EDUCATION_HISTORY,
                isEditable = policy.enrollmentFieldsEditable,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal masuk",
            )
        )
        add(
            EditProfileField(
                id = "elementarySchool",
                label = "Asal SD",
                value = profile.elementarySchool ?: "",
                icon = FieldIcon.SCHOOL,
                section = FieldSection.EDUCATION_HISTORY,
                placeholder = "Masukkan nama SD asal",
            )
        )
        add(
            EditProfileField(
                id = "juniorHighSchool",
                label = "Asal SMP",
                value = profile.juniorHighSchool ?: "",
                icon = FieldIcon.SCHOOL,
                section = FieldSection.EDUCATION_HISTORY,
                placeholder = "Masukkan nama SMP asal",
            )
        )

        if (policy.schoolRecordFieldsVisible) {
            add(
                EditProfileField(
                    id = "seniorHighSchool",
                    label = "Asal SMA/SMK",
                    value = profile.seniorHighSchool ?: "",
                    icon = FieldIcon.SCHOOL,
                    section = FieldSection.EDUCATION_HISTORY,
                    placeholder = "Masukkan nama SMA/SMK asal",
                )
            )
            add(
                dropdown(
                    id = "hasFormalPaud",
                    label = "Pernah PAUD Formal",
                    value = profile.hasFormalPaud.toOptionValue(),
                    icon = FieldIcon.SCHOOL,
                    section = FieldSection.EDUCATION_HISTORY,
                    options = ProfileOptions.yesNo,
                    placeholder = "Pilih Ya/Tidak",
                )
            )
            add(
                dropdown(
                    id = "hasNonFormalPaud",
                    label = "Pernah PAUD Non-Formal",
                    value = profile.hasNonFormalPaud.toOptionValue(),
                    icon = FieldIcon.SCHOOL,
                    section = FieldSection.EDUCATION_HISTORY,
                    options = ProfileOptions.yesNo,
                    placeholder = "Pilih Ya/Tidak",
                )
            )
        }

        if (policy.welfareFieldsVisible) addWelfareFields(profile)
    }

    /**
     * KPS/PKH, KIP, PIP and the two PIP reasons.
     *
     * Editable only for a `manage:all` holder: `stripKpsKipPipFields` removes all five from a
     * `PATCH /api/users/{userId}` raised by anyone else, so for an operator these are a display of
     * what the school's data says, not an input.
     */
    private fun MutableList<EditProfileField>.addWelfareFields(profile: UserProfile.Student) {
        val editable = policy.welfareFieldsEditable
        add(
            dropdown(
                id = "kpsPkh",
                label = "Penerima KPS/PKH",
                value = profile.kpsPkh.toOptionValue(),
                icon = FieldIcon.MONEY,
                section = FieldSection.WELFARE,
                options = ProfileOptions.yesNo,
                placeholder = "Pilih Ya/Tidak",
                isEditable = editable,
            )
        )
        add(
            dropdown(
                id = "kip",
                label = "Punya KIP",
                value = profile.kip.toOptionValue(),
                icon = FieldIcon.CARD,
                section = FieldSection.WELFARE,
                options = ProfileOptions.yesNo,
                placeholder = "Pilih Ya/Tidak",
                isEditable = editable,
            )
        )
        add(
            dropdown(
                id = "pip",
                label = "Penerima PIP",
                value = profile.pip.toOptionValue(),
                icon = FieldIcon.MONEY,
                section = FieldSection.WELFARE,
                options = ProfileOptions.yesNo,
                placeholder = "Pilih Ya/Tidak",
                isEditable = editable,
            )
        )
        add(
            EditProfileField(
                id = "pipEligibilityReason",
                label = "Alasan Layak PIP",
                value = profile.pipEligibilityReason ?: "",
                icon = FieldIcon.DESCRIPTION,
                section = FieldSection.WELFARE,
                isEditable = editable,
                placeholder = "Diisi bila penerima PIP",
            )
        )
        add(
            EditProfileField(
                id = "pipRejectionReason",
                label = "Alasan Tidak Layak PIP",
                value = profile.pipRejectionReason ?: "",
                icon = FieldIcon.DESCRIPTION,
                section = FieldSection.WELFARE,
                isEditable = editable,
                placeholder = "Diisi bila bukan penerima PIP",
            )
        )
    }

    /** Ayah, ibu and wali share one shape; [prefix] is `father`, `mother` or `guardian`. */
    private fun MutableList<EditProfileField>.addParentFields(
        prefix: String,
        parent: ParentInfo?,
        section: FieldSection = FieldSection.FAMILY_INFO,
    ) {
        add(
            EditProfileField(
                id = "${prefix}_name",
                label = "Nama",
                value = parent?.name ?: "",
                icon = FieldIcon.PERSON,
                section = section,
                placeholder = "Masukkan nama",
            )
        )
        add(
            EditProfileField(
                id = "${prefix}_nik",
                label = "NIK",
                value = parent?.nik ?: "",
                icon = FieldIcon.CARD,
                keyboardType = FieldKeyboard.NUMBER,
                section = section,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan",
                validator = ProfileFieldValidators::nik,
            )
        )
        add(
            EditProfileField(
                id = "${prefix}_birthDate",
                label = "Tanggal Lahir",
                value = parent?.birthDate ?: "",
                icon = FieldIcon.CALENDAR,
                section = section,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir",
            )
        )
        add(
            EditProfileField(
                id = "${prefix}_birthPlace",
                label = "Tempat Lahir",
                value = parent?.birthPlace ?: "",
                icon = FieldIcon.LOCATION,
                section = section,
                placeholder = "Masukkan tempat lahir",
            )
        )
        add(
            dropdown(
                id = "${prefix}_education",
                label = "Pendidikan",
                value = parent?.education ?: "",
                icon = FieldIcon.SCHOOL,
                section = section,
                options = ProfileOptions.parentEducation,
                placeholder = "Pilih pendidikan",
            )
        )
        add(
            EditProfileField(
                id = "${prefix}_phone",
                label = "No. Telepon",
                value = parent?.phone ?: "",
                icon = FieldIcon.PHONE,
                keyboardType = FieldKeyboard.PHONE,
                section = section,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = ProfileFieldValidators::parentPhone,
            )
        )
        add(
            dropdown(
                id = "${prefix}_occupation",
                label = "Pekerjaan",
                value = parent?.occupation ?: "",
                icon = FieldIcon.WORK,
                section = section,
                options = ProfileOptions.parentOccupation,
                placeholder = "Pilih pekerjaan",
            )
        )
        add(
            dropdown(
                id = "${prefix}_income",
                label = "Penghasilan",
                value = parent?.income ?: "",
                icon = FieldIcon.MONEY,
                section = section,
                options = ProfileOptions.parentIncome,
                placeholder = "Pilih penghasilan",
            )
        )
        add(
            dropdown(
                id = "${prefix}_specialNeeds",
                label = "Kebutuhan Khusus",
                value = parent?.specialNeeds?.joinToString(",") ?: "",
                icon = FieldIcon.PERSON,
                section = section,
                options = ProfileOptions.specialNeeds,
                placeholder = "Pilih kebutuhan khusus",
                fieldType = FieldType.MULTI_SELECT,
            )
        )
    }

    private fun MutableList<EditProfileField>.addGuardianFields(guardian: GuardianInfo?) {
        addParentFields(
            prefix = "guardian",
            parent = guardian?.let {
                ParentInfo(
                    name = it.name, nik = it.nik, birthPlace = it.birthPlace,
                    birthDate = it.birthDate, education = it.education,
                    occupation = it.occupation, income = it.income,
                    phone = it.phone, specialNeeds = it.specialNeeds
                )
            },
        )
    }

    // === Guru ===

    private fun MutableList<EditProfileField>.addTeacherFields(
        profile: UserProfile.Teacher,
        address: UserAddress?,
        selectedNationality: LocationItem?,
        selectedAddressCountry: LocationItem?,
        currentValues: Map<String, String>,
    ) {
        add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "",
                icon = FieldIcon.CARD,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan",
                validator = ProfileFieldValidators::nik,
            )
        )
        add(
            EditProfileField(
                id = "nip",
                label = "NIP",
                value = profile.nip ?: "",
                icon = FieldIcon.BADGE,
                keyboardType = FieldKeyboard.NUMBER,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Induk Pegawai",
                validator = ProfileFieldValidators.digitsWithExactLength(18, "NIP harus 18 digit"),
            )
        )
        add(
            EditProfileField(
                id = "npwp",
                label = "NPWP",
                value = profile.taxNumber ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nomor Pokok Wajib Pajak",
                validator = ProfileFieldValidators::npwp,
            )
        )
        add(
            EditProfileField(
                id = "nuptk",
                label = "NUPTK",
                value = profile.nuptk ?: "",
                icon = FieldIcon.BADGE,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan",
                validator = ProfileFieldValidators::nuptk,
            )
        )
        add(
            dropdown(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "",
                icon = FieldIcon.GENDER,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.gender,
                placeholder = "Pilih jenis kelamin",
            )
        )
        add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "",
                icon = FieldIcon.CALENDAR,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir",
            )
        )
        add(
            dropdown(
                id = "religion",
                label = "Agama",
                value = profile.religion ?: "",
                icon = FieldIcon.MOSQUE,
                section = FieldSection.PERSONAL_INFO,
                options = STAFF_RELIGION,
                placeholder = "Pilih agama",
            )
        )
        add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "",
                icon = FieldIcon.PHONE,
                keyboardType = FieldKeyboard.PHONE,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = ProfileFieldValidators::phone,
            )
        )
        add(
            EditProfileField(
                id = "birthPlace",
                label = "Tempat Lahir",
                value = profile.birthPlace ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Masukkan tempat lahir",
            )
        )
        add(
            EditProfileField(
                id = "nationality",
                label = "Kewarganegaraan",
                value = selectedNationality?.name ?: (profile.nationality ?: ""),
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih kewarganegaraan",
            )
        )
        add(
            EditProfileField(
                id = "taxName",
                label = "Nama Wajib Pajak",
                value = profile.taxName ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nama sesuai NPWP",
            )
        )
        addMaritalFields(
            maritalStatus = profile.maritalStatus,
            spouseName = profile.spouseName,
            spouseNip = profile.spouseNip,
            spouseOccupation = profile.spouseOccupation,
        )
        add(
            dropdown(
                id = "employmentStatus",
                label = "Status Kepegawaian",
                value = profile.employmentStatus ?: "",
                icon = FieldIcon.VERIFIED,
                section = FieldSection.EMPLOYMENT,
                options = ProfileOptions.employmentStatus,
                placeholder = "Pilih status kepegawaian",
            )
        )
        add(
            dropdown(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.specialNeeds,
                placeholder = "Pilih kebutuhan khusus",
                fieldType = FieldType.MULTI_SELECT,
            )
        )

        addGtkSchoolRecordFields(
            familyCardNumber = profile.familyCardNumber,
            rank = profile.rank,
            father = profile.father,
            mother = profile.mother,
        )

        addAddressFields(address, selectedAddressCountry, currentValues)
    }

    // === Tendik ===

    private fun MutableList<EditProfileField>.addStaffFields(
        profile: UserProfile.Staff,
        address: UserAddress?,
        selectedNationality: LocationItem?,
        selectedAddressCountry: LocationItem?,
        currentValues: Map<String, String>,
    ) {
        add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "",
                icon = FieldIcon.CARD,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                validator = ProfileFieldValidators::nik,
            )
        )
        add(
            EditProfileField(
                id = "nip",
                label = "NIP",
                value = profile.nip ?: "",
                icon = FieldIcon.BADGE,
                keyboardType = FieldKeyboard.NUMBER,
                isEditable = policy.identityNumbersEditable,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Induk Pegawai",
                validator = ProfileFieldValidators.digitsWithExactLength(18, "NIP harus 18 digit"),
            )
        )
        add(
            EditProfileField(
                id = "npwp",
                label = "NPWP",
                value = profile.taxNumber ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nomor Pokok Wajib Pajak",
                validator = ProfileFieldValidators::npwp,
            )
        )
        add(
            EditProfileField(
                id = "nuptk",
                label = "NUPTK",
                value = profile.nuptk ?: "",
                icon = FieldIcon.BADGE,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan",
                validator = ProfileFieldValidators::nuptk,
            )
        )
        add(
            dropdown(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.gender,
            )
        )
        add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "",
                icon = FieldIcon.CALENDAR,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
            )
        )
        add(
            dropdown(
                id = "religion",
                label = "Agama",
                value = profile.religion ?: "",
                icon = FieldIcon.CHURCH,
                section = FieldSection.PERSONAL_INFO,
                options = STAFF_RELIGION,
            )
        )
        add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "",
                icon = FieldIcon.PHONE,
                keyboardType = FieldKeyboard.PHONE,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                validator = ProfileFieldValidators::staffPhone,
            )
        )
        add(
            EditProfileField(
                id = "birthPlace",
                label = "Tempat Lahir",
                value = profile.birthPlace ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Masukkan tempat lahir",
            )
        )
        add(
            EditProfileField(
                id = "nationality",
                label = "Kewarganegaraan",
                value = selectedNationality?.name ?: (profile.nationality ?: ""),
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih kewarganegaraan",
            )
        )
        add(
            EditProfileField(
                id = "taxName",
                label = "Nama Wajib Pajak",
                value = profile.taxName ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nama sesuai NPWP",
            )
        )
        addMaritalFields(
            maritalStatus = profile.maritalStatus,
            spouseName = profile.spouseName,
            spouseNip = profile.spouseNip,
            spouseOccupation = profile.spouseOccupation,
        )
        add(
            dropdown(
                id = "employmentStatus",
                label = "Status Kepegawaian",
                value = profile.employmentStatus ?: "",
                icon = FieldIcon.VERIFIED,
                section = FieldSection.EMPLOYMENT,
                options = ProfileOptions.employmentStatus,
                placeholder = "Pilih status kepegawaian",
            )
        )
        add(
            dropdown(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.PERSONAL_INFO,
                options = ProfileOptions.specialNeeds,
                placeholder = "Pilih kebutuhan khusus",
                fieldType = FieldType.MULTI_SELECT,
            )
        )

        addGtkSchoolRecordFields(
            familyCardNumber = profile.familyCardNumber,
            rank = profile.rank,
            father = profile.father,
            mother = profile.mother,
        )

        addAddressFields(address, selectedAddressCountry, currentValues)
    }

    /**
     * `familyCardNumber` plus the parent block, which `CreateTeacherSchema` and `CreateStaffSchema`
     * both carry and Edit Profil has never rendered. Admin-only, so lifting the engine stayed the
     * pure refactor AND-75 promised.
     */
    private fun MutableList<EditProfileField>.addGtkSchoolRecordFields(
        familyCardNumber: String?,
        rank: String?,
        father: ParentInfo?,
        mother: ParentInfo?,
    ) {
        if (!policy.schoolRecordFieldsVisible) return
        // A picklist, not free text: Core validates the column against the `Rank` enum, and the
        // 34 keys it accepts are nothing anyone would type — "III/a" is a fragment of a label.
        add(
            dropdown(
                id = "rank",
                label = "Pangkat/Golongan",
                value = rank ?: "",
                icon = FieldIcon.VERIFIED,
                section = FieldSection.EMPLOYMENT,
                options = ProfileOptions.rank,
                placeholder = "Pilih pangkat/golongan",
                emptyOptionLabel = "Tidak ada (honorer)",
            )
        )
        add(
            EditProfileField(
                id = "familyCardNumber",
                label = "No. Kartu Keluarga",
                value = familyCardNumber ?: "",
                icon = FieldIcon.CARD,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = FieldKeyboard.NUMBER,
                placeholder = "Nomor Kartu Keluarga",
                validator = ProfileFieldValidators::familyCardNumber,
            )
        )
        // Into MARITAL_INFO rather than FAMILY_INFO: both enum entries are titled "Data Keluarga",
        // and a GTK record with parents *and* spouse would otherwise grow two tabs with the same
        // name. The section card still splits ayah/ibu out by field-id prefix.
        addParentFields("father", father, FieldSection.MARITAL_INFO)
        addParentFields("mother", mother, FieldSection.MARITAL_INFO)
    }

    /** Guru and tendik carry the identical "Data Keluarga" block. */
    private fun MutableList<EditProfileField>.addMaritalFields(
        maritalStatus: String?,
        spouseName: String?,
        spouseNip: String?,
        spouseOccupation: String?,
    ) {
        add(
            dropdown(
                id = "maritalStatus",
                label = "Status Pernikahan",
                value = maritalStatus ?: "",
                icon = FieldIcon.FAMILY,
                section = FieldSection.MARITAL_INFO,
                options = ProfileOptions.maritalStatus,
                placeholder = "Pilih status pernikahan",
            )
        )
        add(
            EditProfileField(
                id = "spouseName",
                label = "Nama Pasangan",
                value = spouseName ?: "",
                icon = FieldIcon.PERSON,
                section = FieldSection.MARITAL_INFO,
                placeholder = "Masukkan nama pasangan",
            )
        )
        add(
            EditProfileField(
                id = "spouseNip",
                label = "NIP Pasangan",
                value = spouseNip ?: "",
                icon = FieldIcon.BADGE,
                section = FieldSection.MARITAL_INFO,
                placeholder = "Masukkan NIP pasangan",
            )
        )
        add(
            dropdown(
                id = "spouseOccupation",
                label = "Pekerjaan Pasangan",
                value = spouseOccupation ?: "",
                icon = FieldIcon.WORK,
                section = FieldSection.MARITAL_INFO,
                options = ProfileOptions.parentOccupation,
                placeholder = "Pilih pekerjaan pasangan",
            )
        )
    }

    // === Alamat ===

    private fun MutableList<EditProfileField>.addAddressFields(
        address: UserAddress?,
        selectedAddressCountry: LocationItem?,
        currentValues: Map<String, String>,
    ) {
        val regencyEnabled = address?.province != null
        val districtEnabled = address?.regency != null
        val villageEnabled = address?.district != null

        val currentStreet = currentValues.filled("address_street") ?: (address?.street ?: "")
        val currentRt = currentValues.filled("address_rt") ?: (address?.rt ?: "")
        val currentRw = currentValues.filled("address_rw") ?: (address?.rw ?: "")
        val currentCountry = selectedAddressCountry?.name
            ?: currentValues.filled("address_country")
            ?: (address?.country?.name ?: "")
        val currentPostalCode = currentValues.filled("address_postal_code") ?: (address?.postalCode ?: "")

        add(
            EditProfileField(
                id = "address_province",
                label = "Provinsi",
                value = address?.province?.name ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                placeholder = "Pilih provinsi",
                locationLevel = LocationLevel.PROVINCE,
                locationCode = address?.province?.code,
            )
        )
        add(
            EditProfileField(
                id = "address_regency",
                label = "Kabupaten/Kota",
                value = address?.regency?.name ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = regencyEnabled,
                placeholder = if (regencyEnabled) "Pilih kabupaten/kota" else "Pilih provinsi terlebih dahulu",
                locationLevel = LocationLevel.REGENCY,
                locationCode = address?.regency?.code,
            )
        )
        add(
            EditProfileField(
                id = "address_district",
                label = "Kecamatan",
                value = address?.district?.name ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = districtEnabled,
                placeholder = if (districtEnabled) "Pilih kecamatan" else "Pilih kabupaten/kota terlebih dahulu",
                locationLevel = LocationLevel.DISTRICT,
                locationCode = address?.district?.code,
            )
        )
        add(
            EditProfileField(
                id = "address_village",
                label = "Kelurahan/Desa",
                value = address?.village?.name ?: "",
                icon = FieldIcon.LOCATION,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = villageEnabled,
                placeholder = if (villageEnabled) "Pilih kelurahan/desa" else "Pilih kecamatan terlebih dahulu",
                locationLevel = LocationLevel.VILLAGE,
                locationCode = address?.village?.code,
            )
        )
        add(
            EditProfileField(
                id = "address_street",
                label = "Jalan",
                value = currentStreet,
                icon = FieldIcon.HOME,
                section = FieldSection.ADDRESS,
                placeholder = "Masukkan nama jalan",
            )
        )
        add(
            EditProfileField(
                id = "address_rt",
                label = "RT",
                value = currentRt,
                icon = FieldIcon.HOME,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan RT",
                validator = policy.rules.rtRw,
            )
        )
        add(
            EditProfileField(
                id = "address_rw",
                label = "RW",
                value = currentRw,
                icon = FieldIcon.HOME,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan RW",
                validator = policy.rules.rtRw,
            )
        )
        add(
            EditProfileField(
                id = "address_country",
                label = "Negara",
                value = currentCountry,
                icon = FieldIcon.LOCATION,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih negara",
            )
        )
        add(
            EditProfileField(
                id = "address_postal_code",
                label = "Kode Pos",
                value = currentPostalCode,
                icon = FieldIcon.CARD,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan kode pos",
                validator = ProfileFieldValidators.digitsOnly("Kode pos hanya boleh angka"),
            )
        )
    }

    private companion object {
        /**
         * Guru and tendik pick from the six state-recognised religions; only the student form
         * offers "Lainnya" (kepercayaan).
         */
        val STAFF_RELIGION = ProfileOptions.religion.filterNot { it.value == "OTHERS" }

        fun dropdown(
            id: String,
            label: String,
            value: String,
            icon: FieldIcon,
            section: FieldSection,
            options: List<ProfileOption>,
            placeholder: String = "Belum diisi",
            isEditable: Boolean = true,
            fieldType: FieldType = FieldType.DROPDOWN,
            /**
             * Label of a leading entry that stands for "no value". A dropdown otherwise has no way
             * back to empty once something is picked, and a nullable column — `rank`, where honorer
             * hold neither a pangkat nor a golongan — has to keep that way open. The entry carries
             * the empty string, which the request assembly already reads as "clear this column";
             * the option table itself stays exactly the server's enum.
             */
            emptyOptionLabel: String? = null,
        ): EditProfileField {
            val entries = listOfNotNull(emptyOptionLabel?.let { ProfileOption("", it) }) + options
            return EditProfileField(
                id = id,
                label = label,
                value = value,
                icon = icon,
                isEditable = isEditable,
                section = section,
                fieldType = fieldType,
                options = entries.map { it.label },
                optionValues = entries.map { it.value },
                placeholder = placeholder,
            )
        }

        /** The editor treats blank and `"-"` as "no value"; keep that reading in one place. */
        fun Map<String, String>.filled(id: String): String? =
            this[id]?.takeIf { it.isNotBlank() && it != "-" }

        /**
         * A nullable boolean column as a [ProfileOptions.yesNo] value. `null` stays empty rather
         * than collapsing to "Tidak" — "not recorded" and "recorded as no" are different answers.
         */
        fun Boolean?.toOptionValue(): String = this?.toString() ?: ""
    }
}
