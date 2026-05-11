package com.android.coreapp.ui.screen.profile.edit

import androidx.compose.ui.text.input.KeyboardType
import com.android.domain.model.currentuser.LocationLevel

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
    MARITAL_INFO("Data Keluarga")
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
    COUNTRY_PICKER
}

data class EditProfileField(
    val id: String,
    val label: String,
    val value: String,
    val icon: Int,
    val keyboardType: KeyboardType = KeyboardType.Text,
    val isEditable: Boolean = true,
    val section: FieldSection = FieldSection.PERSONAL_INFO,
    val fieldType: FieldType = FieldType.TEXT,
    val options: List<String> = emptyList(),
    val optionValues: List<String> = emptyList(),
    val placeholder: String = "Belum diisi",
    val validator: (String) -> String? = { null },
    val locationLevel: LocationLevel? = null,
    val locationCode: String? = null
)
