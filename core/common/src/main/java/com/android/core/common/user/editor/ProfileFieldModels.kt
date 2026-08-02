package com.android.core.common.user.editor

import com.android.core.common.user.model.LocationLevel

/**
 * The field-driven profile editor's data model, shared by the self-service editor
 * (`:feature:profile`) and the admin editor in `:feature:directory`.
 *
 * It lives in `:core:common`, which has no Compose dependency, so the two properties that used to
 * be platform types are semantic instead: [FieldIcon] rather than a drawable resource id, and
 * [FieldKeyboard] rather than Compose's `KeyboardType`. `:core:designsystem` maps both when it
 * renders — which also means the field list can be built and unit-tested without Android UI.
 */
enum class FieldSection(val title: String) {
    ACCOUNT_INFO("Informasi Akun"),
    STUDENT_IDENTITY("Identitas Siswa"),
    STUDENT_LIFE("Kehidupan Siswa"),
    PERSONAL_INFO("Data Pribadi"),
    ADDRESS("Alamat"),
    PHYSICAL_DATA("Data Fisik"),
    EMPLOYMENT("Informasi Pekerjaan"),
    OTHER_INFO("Informasi Lainnya"),
    FAMILY_INFO("Data Keluarga"),
    EDUCATION_HISTORY("Akademik"),
    MARITAL_INFO("Data Keluarga"),

    /**
     * KPS/PKH, KIP and PIP. Its own section because it is the one group whose editability hinges on
     * `manage:all` rather than on the surface — see [ProfileFieldPolicy.welfareFieldsEditable].
     */
    WELFARE("Bantuan Pendidikan"),
}

enum class FieldType {
    TEXT,
    EMAIL,
    PHONE,
    DATE,
    DROPDOWN,
    MULTI_SELECT,
    NUMBER,
    NIK,
    NISN,
    LOCATION_PICKER,
    COUNTRY_PICKER,
}

/** Semantic icon slot; `:core:designsystem` owns the drawable each one resolves to. */
enum class FieldIcon {
    PERSON,
    EMAIL,
    BADGE,
    CARD,
    CALENDAR,
    SCHOOL,
    CHURCH,
    MOSQUE,
    PHONE,
    HOME,
    LOCATION,
    MONEY,
    WORK,
    FAMILY,
    SPORTS,
    STAR,
    DESCRIPTION,
    DIRECTIONS,
    DISTANCE,
    TIME,
    VERIFIED,
    HEIGHT,
    WEIGHT,
    FAVORITE,
    GENDER,
}

/** Platform-free stand-in for Compose's `KeyboardType`. */
enum class FieldKeyboard {
    TEXT,
    EMAIL,
    NUMBER,
    PHONE,
}

data class EditProfileField(
    val id: String,
    val label: String,
    val value: String,
    val icon: FieldIcon,
    val keyboardType: FieldKeyboard = FieldKeyboard.TEXT,
    val isEditable: Boolean = true,
    val section: FieldSection = FieldSection.PERSONAL_INFO,
    val fieldType: FieldType = FieldType.TEXT,
    val options: List<String> = emptyList(),
    val optionValues: List<String> = emptyList(),
    val placeholder: String = "Belum diisi",
    val validator: (String) -> String? = { null },
    val locationLevel: LocationLevel? = null,
    val locationCode: String? = null,
)
