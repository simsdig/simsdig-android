package com.android.coreapp.ui.screen.profile

import android.util.Base64
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.R
import com.android.data.source.local.datastore.AuthPreferences
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UpdateUserAddress
import com.android.domain.model.currentuser.UpdateUserInfo
import com.android.domain.model.currentuser.UpdateUserProfile
import com.android.domain.model.currentuser.UserProfile
import com.android.domain.model.currentuser.UserType
import com.android.domain.usecase.user.GetCurrentUserUseCase
import com.android.domain.usecase.user.UpdateCurrentUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val validator: (String) -> String? = { null }
)

enum class FieldSection(val title: String) {
    ACCOUNT_INFO("Informasi Akun"),
    PERSONAL_INFO("Data Diri"),
    ADDRESS("Alamat"),
    PHYSICAL_DATA("Data Fisik"),
    EMPLOYMENT("Informasi Kepegawaian"),
    OTHER_INFO("Informasi Lainnya"),
    FAMILY_INFO("Data Keluarga")
}

enum class FieldType {
    TEXT,
    EMAIL,
    PHONE,
    DATE,
    DROPDOWN,
    NUMBER,
    NIK,
    NISN
}

data class EditProfileUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingImage: Boolean = false,
    val currentUser: CurrentUser? = null,
    val profileFields: List<EditProfileField> = emptyList(),
    val fieldsBySection: Map<FieldSection, List<EditProfileField>> = emptyMap(),
    val error: String? = null,
    val saveSuccess: Boolean = false,
    val hasChanges: Boolean = false,
    val uploadImageSuccess: Boolean = false,
    val uploadImageError: String? = null
)

class EditProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val updateCurrentUserUseCase: UpdateCurrentUserUseCase,
    private val uploadImageUseCase: com.android.domain.usecase.user.UploadImageUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    init {
        loadCurrentUser()
    }

    private fun loadCurrentUser(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            // Use cache by default, only force refresh when explicitly needed
            getCurrentUserUseCase(forceRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true, error = null) }
                    }
                    is Resource.Success -> {
                        val currentUser = resource.data
                        val fields = currentUser?.let { buildProfileFields(it) } ?: emptyList()
                        val fieldsBySection = fields.groupBy { it.section }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = currentUser,
                                profileFields = fields,
                                fieldsBySection = fieldsBySection,
                                error = null,
                                hasChanges = false
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = resource.message
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    fun retry() {
        loadCurrentUser(forceRefresh = true)
    }

    private fun buildProfileFields(currentUser: CurrentUser): List<EditProfileField> {
        val fields = mutableListOf<EditProfileField>()
        val userInfo = currentUser.user
        val profile = currentUser.profile

        // === ACCOUNT INFO SECTION ===
        fields.add(
            EditProfileField(
                id = "name",
                label = "Nama Lengkap",
                value = userInfo.name,
                icon = R.drawable.ic_person_24,
                section = FieldSection.ACCOUNT_INFO,
                validator = { if (it.isBlank()) "Nama tidak boleh kosong" else null }
            )
        )
        fields.add(
            EditProfileField(
                id = "email",
                label = "Email",
                value = userInfo.email,
                icon = R.drawable.ic_email_24,
                keyboardType = KeyboardType.Email,
                section = FieldSection.ACCOUNT_INFO,
                fieldType = FieldType.EMAIL,
                isEditable = false,
                validator = { value ->
                    when {
                        value.isBlank() -> "Email tidak boleh kosong"
                        !android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "secondaryEmail",
                label = "Email Sekunder",
                value = userInfo.secondaryEmail ?: "",
                icon = R.drawable.ic_email_24,
                keyboardType = KeyboardType.Email,
                section = FieldSection.ACCOUNT_INFO,
                fieldType = FieldType.EMAIL,
                placeholder = "Tambahkan email sekunder",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        !android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
                        else -> null
                    }
                }
            )
        )

        // Role-specific fields
        when (profile) {
            is UserProfile.Student -> buildStudentFields(fields, profile)
            is UserProfile.Teacher -> buildTeacherFields(fields, profile)
            is UserProfile.Staff -> buildStaffFields(fields, profile)
            is UserProfile.Unknown -> { /* No additional fields */ }
        }

        return fields
    }

    private fun buildStudentFields(fields: MutableList<EditProfileField>, profile: UserProfile.Student) {
        fields.add(
            EditProfileField(
                id = "nisn",
                label = "NISN",
                value = profile.nisn ?: "-",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NISN,
                placeholder = "Nomor Induk Siswa Nasional"
            )
        )
        fields.add(
            EditProfileField(
                id = "nipd",
                label = "NIPD",
                value = profile.nipd ?: "-",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Nomor Induk Peserta Didik"
            )
        )
        fields.add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "-",
                icon = R.drawable.ic_card_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan"
            )
        )
        fields.add(
            EditProfileField(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "-",
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Laki-laki", "Perempuan"),
                optionValues = listOf("MALE", "FEMALE"),
                placeholder = "Pilih jenis kelamin"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthPlace",
                label = "Tempat Lahir",
                value = profile.birthPlace ?: "-",
                icon = R.drawable.ic_location_24,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Masukkan tempat lahir"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "-",
                icon = R.drawable.ic_calendar_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir"
            )
        )
        fields.add(
            EditProfileField(
                id = "religion",
                label = "Agama",
                value = profile.religion ?: "-",
                icon = R.drawable.ic_church_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"),
                optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN"),
                placeholder = "Pilih agama"
            )
        )
        fields.add(
            EditProfileField(
                id = "bloodType",
                label = "Golongan Darah",
                value = profile.bloodType ?: "-",
                icon = R.drawable.ic_favorite_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("A", "B", "AB", "O"),
                optionValues = listOf("A", "B", "AB", "O"),
                placeholder = "Pilih golongan darah"
            )
        )
        fields.add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "-",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.length < 10 -> "Minimal 10 digit"
                        value.length > 15 -> "Maksimal 15 digit"
                        else -> null
                    }
                }
            )
        )

        // === ADDRESS SECTION ===
        profile.address?.let { address ->
            fields.add(
                EditProfileField(
                    id = "address_street",
                    label = "Jalan",
                    value = address.street ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama jalan dan nomor rumah"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rt",
                    label = "RT",
                    value = address.rt ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 001"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rw",
                    label = "RW",
                    value = address.rw ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 002"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_subDistrict",
                    label = "Kelurahan/Desa",
                    value = address.subDistrict ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kelurahan/desa"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_district",
                    label = "Kecamatan",
                    value = address.district ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kecamatan"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_city",
                    label = "Kota/Kabupaten",
                    value = address.city ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kota/kabupaten"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_province",
                    label = "Provinsi",
                    value = address.province ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama provinsi"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_postalCode",
                    label = "Kode Pos",
                    value = address.postalCode ?: "-",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 12345",
                    validator = { value ->
                        when {
                            value.isBlank() -> null
                            value.length != 5 -> "Kode pos harus 5 digit"
                            else -> null
                        }
                    }
                )
            )
        }

        // === PHYSICAL DATA SECTION ===
        fields.add(
            EditProfileField(
                id = "height",
                label = "Tinggi Badan (cm)",
                value = profile.height?.toString() ?: "",
                icon = R.drawable.ic_height_24,
                section = FieldSection.PHYSICAL_DATA,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 170",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.toIntOrNull() == null -> "Harus berupa angka"
                        value.toInt() < 50 || value.toInt() > 250 -> "Tinggi tidak valid"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "weight",
                label = "Berat Badan (kg)",
                value = profile.weight?.toString() ?: "",
                icon = R.drawable.ic_weight_24,
                section = FieldSection.PHYSICAL_DATA,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 60",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.toIntOrNull() == null -> "Harus berupa angka"
                        value.toInt() < 10 || value.toInt() > 300 -> "Berat tidak valid"
                        else -> null
                    }
                }
            )
        )

        // === OTHER INFO SECTION ===
        fields.add(
            EditProfileField(
                id = "residenceType",
                label = "Jenis Tinggal",
                value = profile.residenceType ?: "",
                icon = R.drawable.ic_home_24,
                section = FieldSection.OTHER_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Bersama Orang Tua", "Wali", "Kos", "Asrama", "Panti Asuhan", "Lainnya"),
                optionValues = listOf("PARENTS", "GUARDIAN", "BOARDING", "DORMITORY", "ORPHANAGE", "OTHER"),
                placeholder = "Pilih jenis tinggal"
            )
        )
        fields.add(
            EditProfileField(
                id = "transportationMode",
                label = "Moda Transportasi",
                value = profile.transportationMode ?: "",
                icon = R.drawable.ic_directions_24,
                section = FieldSection.OTHER_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Jalan Kaki", "Sepeda", "Motor", "Mobil", "Angkutan Umum", "Antar Jemput", "Lainnya"),
                optionValues = listOf("WALKING", "BICYCLE", "MOTORCYCLE", "CAR", "PUBLIC_TRANSPORT", "SHUTTLE", "OTHER"),
                placeholder = "Pilih moda transportasi"
            )
        )
        fields.add(
            EditProfileField(
                id = "distance",
                label = "Jarak ke Sekolah (km)",
                value = profile.distance?.toString() ?: "",
                icon = R.drawable.ic_distance_24,
                section = FieldSection.OTHER_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 5",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.toIntOrNull() == null -> "Harus berupa angka"
                        value.toInt() < 0 -> "Jarak tidak valid"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "travelTime",
                label = "Waktu Tempuh (menit)",
                value = profile.travelTime?.toString() ?: "",
                icon = R.drawable.ic_time_24,
                section = FieldSection.OTHER_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 30",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.toIntOrNull() == null -> "Harus berupa angka"
                        value.toInt() < 0 -> "Waktu tidak valid"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "hobby",
                label = "Hobi",
                value = profile.hobby ?: "",
                icon = R.drawable.ic_sports_24,
                section = FieldSection.OTHER_INFO,
                placeholder = "Contoh: Membaca, Olahraga"
            )
        )
        fields.add(
            EditProfileField(
                id = "dream",
                label = "Cita-cita",
                value = profile.dream ?: "",
                icon = R.drawable.ic_star_24,
                section = FieldSection.OTHER_INFO,
                placeholder = "Contoh: Menjadi Dokter"
            )
        )

        // === FAMILY INFO SECTION ===
        fields.add(
            EditProfileField(
                id = "siblings",
                label = "Jumlah Saudara",
                value = profile.siblings?.toString() ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 2"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthOrder",
                label = "Anak ke-",
                value = profile.birthOrder?.toString() ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 1"
            )
        )
    }

    private fun buildTeacherFields(fields: MutableList<EditProfileField>, profile: UserProfile.Teacher) {
        // === PERSONAL INFO SECTION ===
        fields.add(
            EditProfileField(
                id = "nuptk",
                label = "NUPTK",
                value = profile.nuptk ?: "",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan"
            )
        )
        fields.add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "",
                icon = R.drawable.ic_card_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan"
            )
        )
        fields.add(
            EditProfileField(
                id = "npwp",
                label = "NPWP",
                value = profile.npwp ?: "",
                icon = R.drawable.ic_card_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Nomor Pokok Wajib Pajak"
            )
        )
        fields.add(
            EditProfileField(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "",
                icon = R.drawable.ic_gender,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Laki-laki", "Perempuan"),
                optionValues = listOf("MALE", "FEMALE"),
                placeholder = "Pilih jenis kelamin"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "",
                icon = R.drawable.ic_calendar_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir"
            )
        )
        fields.add(
            EditProfileField(
                id = "religion",
                label = "Agama",
                value = profile.religion ?: "",
                icon = R.drawable.ic_mosque,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"),
                optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN"),
                placeholder = "Pilih agama"
            )
        )
        fields.add(
            EditProfileField(
                id = "bloodType",
                label = "Golongan Darah",
                value = profile.bloodType ?: "",
                icon = R.drawable.ic_favorite_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("A", "B", "AB", "O"),
                optionValues = listOf("A", "B", "AB", "O"),
                placeholder = "Pilih golongan darah"
            )
        )
        fields.add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.length < 10 -> "Minimal 10 digit"
                        value.length > 15 -> "Maksimal 15 digit"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "landline",
                label = "Telepon Rumah",
                value = profile.landline ?: "",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 021-1234567"
            )
        )

        // === EMPLOYMENT SECTION ===
        fields.add(
            EditProfileField(
                id = "ptkType",
                label = "Jenis PTK",
                value = profile.ptkType ?: "",
                icon = R.drawable.ic_work_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Jenis Pendidik dan Tenaga Kependidikan"
            )
        )
        fields.add(
            EditProfileField(
                id = "ptkPosition",
                label = "Jabatan",
                value = profile.ptkPosition ?: "",
                icon = R.drawable.ic_work_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Jabatan saat ini"
            )
        )
        fields.add(
            EditProfileField(
                id = "ptkStatus",
                label = "Status Kepegawaian",
                value = profile.ptkStatus ?: "",
                icon = R.drawable.ic_verified_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Status kepegawaian"
            )
        )
        fields.add(
            EditProfileField(
                id = "assignmentDate",
                label = "Tanggal Penugasan",
                value = profile.assignmentDate ?: "",
                icon = R.drawable.ic_calendar_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.DATE,
                placeholder = "Tanggal mulai bertugas"
            )
        )

        profile.address?.let { address ->
            fields.add(
                EditProfileField(
                    id = "address_street",
                    label = "Jalan",
                    value = address.street ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama jalan dan nomor rumah"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rt",
                    label = "RT",
                    value = address.rt ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 001"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rw",
                    label = "RW",
                    value = address.rw ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 002"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_subDistrict",
                    label = "Kelurahan/Desa",
                    value = address.subDistrict ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kelurahan/desa"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_district",
                    label = "Kecamatan",
                    value = address.district ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kecamatan"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_city",
                    label = "Kota/Kabupaten",
                    value = address.city ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kota/kabupaten"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_province",
                    label = "Provinsi",
                    value = address.province ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama provinsi"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_postalCode",
                    label = "Kode Pos",
                    value = address.postalCode ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 12345",
                    validator = { value ->
                        when {
                            value.isBlank() -> null
                            value.length != 5 -> "Kode pos harus 5 digit"
                            else -> null
                        }
                    }
                )
            )
        }
    }

    private fun buildStaffFields(fields: MutableList<EditProfileField>, profile: UserProfile.Staff) {
        fields.add(
            EditProfileField(
                id = "nuptk",
                label = "NUPTK",
                value = profile.nuptk ?: "",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan"
            )
        )
        fields.add(
            EditProfileField(
                id = "nik",
                label = "NIK",
                value = profile.nik ?: "",
                icon = R.drawable.ic_card_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NIK,
                placeholder = "Nomor Induk Kependudukan"
            )
        )
        fields.add(
            EditProfileField(
                id = "npwp",
                label = "NPWP",
                value = profile.npwp ?: "",
                icon = R.drawable.ic_card_24,
                isEditable = false,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Nomor Pokok Wajib Pajak"
            )
        )
        fields.add(
            EditProfileField(
                id = "gender",
                label = "Jenis Kelamin",
                value = profile.gender ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Laki-laki", "Perempuan"),
                optionValues = listOf("MALE", "FEMALE"),
                placeholder = "Pilih jenis kelamin"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthDate",
                label = "Tanggal Lahir",
                value = profile.birthDate ?: "",
                icon = R.drawable.ic_calendar_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal lahir"
            )
        )
        fields.add(
            EditProfileField(
                id = "religion",
                label = "Agama",
                value = profile.religion ?: "",
                icon = R.drawable.ic_church_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"),
                optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN"),
                placeholder = "Pilih agama"
            )
        )
        fields.add(
            EditProfileField(
                id = "bloodType",
                label = "Golongan Darah",
                value = profile.bloodType ?: "",
                icon = R.drawable.ic_favorite_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("A", "B", "AB", "O"),
                optionValues = listOf("A", "B", "AB", "O"),
                placeholder = "Pilih golongan darah"
            )
        )
        fields.add(
            EditProfileField(
                id = "phone",
                label = "No. Telepon",
                value = profile.phone ?: "",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 08123456789",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.length < 10 -> "Minimal 10 digit"
                        value.length > 15 -> "Maksimal 15 digit"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "landline",
                label = "Telepon Rumah",
                value = profile.landline ?: "",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 021-1234567"
            )
        )

        fields.add(
            EditProfileField(
                id = "ptkType",
                label = "Jenis PTK",
                value = profile.ptkType ?: "",
                icon = R.drawable.ic_work_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Jenis Pendidik dan Tenaga Kependidikan"
            )
        )
        fields.add(
            EditProfileField(
                id = "ptkPosition",
                label = "Jabatan",
                value = profile.ptkPosition ?: "",
                icon = R.drawable.ic_work_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Jabatan saat ini"
            )
        )
        fields.add(
            EditProfileField(
                id = "ptkStatus",
                label = "Status Kepegawaian",
                value = profile.ptkStatus ?: "",
                icon = R.drawable.ic_verified_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Status kepegawaian"
            )
        )
        fields.add(
            EditProfileField(
                id = "assignmentDate",
                label = "Tanggal Penugasan",
                value = profile.assignmentDate ?: "",
                icon = R.drawable.ic_calendar_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.DATE,
                placeholder = "Tanggal mulai bertugas"
            )
        )

        // === ADDRESS SECTION ===
        profile.address?.let { address ->
            fields.add(
                EditProfileField(
                    id = "address_street",
                    label = "Jalan",
                    value = address.street ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama jalan dan nomor rumah"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rt",
                    label = "RT",
                    value = address.rt ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 001"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_rw",
                    label = "RW",
                    value = address.rw ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 002"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_subDistrict",
                    label = "Kelurahan/Desa",
                    value = address.subDistrict ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kelurahan/desa"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_district",
                    label = "Kecamatan",
                    value = address.district ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kecamatan"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_city",
                    label = "Kota/Kabupaten",
                    value = address.city ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama kota/kabupaten"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_province",
                    label = "Provinsi",
                    value = address.province ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    placeholder = "Nama provinsi"
                )
            )
            fields.add(
                EditProfileField(
                    id = "address_postalCode",
                    label = "Kode Pos",
                    value = address.postalCode ?: "",
                    icon = R.drawable.ic_location_24,
                    section = FieldSection.ADDRESS,
                    keyboardType = KeyboardType.Number,
                    placeholder = "Contoh: 12345",
                    validator = { value ->
                        when {
                            value.isBlank() -> null
                            value.length != 5 -> "Kode pos harus 5 digit"
                            else -> null
                        }
                    }
                )
            )
        }
    }

    fun updateField(fieldId: String, newValue: String) {
        _uiState.update { state ->
            val updatedFields = state.profileFields.map { field ->
                if (field.id == fieldId) field.copy(value = newValue) else field
            }
            state.copy(
                profileFields = updatedFields,
                fieldsBySection = updatedFields.groupBy { it.section },
                hasChanges = true
            )
        }
    }

    fun saveProfile() {
        val currentUser = _uiState.value.currentUser ?: return
        val fields = _uiState.value.profileFields

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveSuccess = false) }

            val request = buildUpdateRequest(currentUser.type, fields)

            updateCurrentUserUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        // Already set isSaving to true
                    }
                    is Resource.Success -> {
                        val updatedUser = resource.data
                        val updatedFields = updatedUser?.let { buildProfileFields(it) } ?: fields

                        // Update AuthPreferences if name changed
                        updatedUser?.let { user ->
                            if (currentUser.user.name != user.user.name) {
                                authPreferences.saveUserName(user.user.name)
                            }
                        }

                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                currentUser = updatedUser,
                                profileFields = updatedFields,
                                fieldsBySection = updatedFields.groupBy { f -> f.section },
                                saveSuccess = true,
                                error = null,
                                hasChanges = false
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                error = resource.message,
                                saveSuccess = false
                            )
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    fun uploadImage(imageBytes: ByteArray, filename: String = "profile_image.jpg") {
        viewModelScope.launch {
            // Check file size (5MB = 5 * 1024 * 1024 bytes)
            val maxSizeBytes = 5 * 1024 * 1024
            if (imageBytes.size > maxSizeBytes) {
                _uiState.update {
                    it.copy(
                        uploadImageError = "Ukuran file terlalu besar. Maksimal 5 MB",
                        uploadImageSuccess = false
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isUploadingImage = true,
                    uploadImageError = null,
                    uploadImageSuccess = false
                )
            }

            try {
                val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

                uploadImageUseCase(base64Image, filename).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Already set isUploadingImage to true
                        }
                        is Resource.Success -> {
                            loadCurrentUser(forceRefresh = true)

                            resource.data?.uploadImage?.let { imageUrl ->
                                authPreferences.saveUserProfile(imageUrl)
                            }

                            _uiState.update {
                                it.copy(
                                    isUploadingImage = false,
                                    uploadImageSuccess = true,
                                    uploadImageError = null
                                )
                            }
                        }
                        is Resource.Error -> {
                            _uiState.update {
                                it.copy(
                                    isUploadingImage = false,
                                    uploadImageError = resource.message ?: "Gagal mengunggah gambar",
                                    uploadImageSuccess = false
                                )
                            }
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        uploadImageError = e.message ?: "Terjadi kesalahan",
                        uploadImageSuccess = false
                    )
                }
            }
        }
    }

    fun clearUploadImageStatus() {
        _uiState.update {
            it.copy(
                uploadImageSuccess = false,
                uploadImageError = null
            )
        }
    }

    private fun getFieldValue(fields: List<EditProfileField>, fieldId: String): String? {
        return fields.find { it.id == fieldId && it.isEditable }?.value?.takeIf { it.isNotBlank() }
    }

    private fun cleanPhoneNumber(phone: String?): String? {
        if (phone.isNullOrBlank()) return null

        val digitsOnly = phone.filter { it.isDigit() }

        return when {
            digitsOnly.startsWith("62") && digitsOnly.length > 10 -> {
                "0" + digitsOnly.substring(2)
            }
            else -> digitsOnly
        }
    }

    private fun buildUpdateRequest(userType: UserType, fields: List<EditProfileField>): UpdateCurrentUserRequest {
        val updateUserInfo = UpdateUserInfo(
            name = getFieldValue(fields, "name"),
            email = getFieldValue(fields, "email"),
            secondaryEmail = getFieldValue(fields, "secondaryEmail")
        )

        val updateAddress = buildAddressFromFields(fields)

        val updateProfile: UpdateUserProfile? = when (userType) {
            UserType.STUDENT -> UpdateUserProfile.Student(
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                birthPlace = getFieldValue(fields, "birthPlace"),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),
                bloodType = getFieldValue(fields, "bloodType"),
                height = getFieldValue(fields, "height")?.toIntOrNull(),
                weight = getFieldValue(fields, "weight")?.toIntOrNull(),
                residenceType = getFieldValue(fields, "residenceType"),
                transportationMode = getFieldValue(fields, "transportationMode"),
                distance = getFieldValue(fields, "distance")?.toIntOrNull(),
                travelTime = getFieldValue(fields, "travelTime")?.toIntOrNull(),
                hobby = getFieldValue(fields, "hobby"),
                dream = getFieldValue(fields, "dream"),
                siblings = getFieldValue(fields, "siblings")?.toIntOrNull(),
                birthOrder = getFieldValue(fields, "birthOrder")?.toIntOrNull(),
                address = updateAddress
            )
            UserType.TEACHER -> UpdateUserProfile.Teacher(
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                landline = cleanPhoneNumber(getFieldValue(fields, "landline")),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),
                bloodType = getFieldValue(fields, "bloodType"),
                address = updateAddress
            )
            UserType.STAFF -> UpdateUserProfile.Staff(
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                landline = cleanPhoneNumber(getFieldValue(fields, "landline")),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),
                bloodType = getFieldValue(fields, "bloodType"),
                address = updateAddress
            )
            UserType.UNKNOWN -> null
        }

        return UpdateCurrentUserRequest(
            type = userType,
            user = updateUserInfo,
            profile = updateProfile
        )
    }

    private fun buildAddressFromFields(fields: List<EditProfileField>): UpdateUserAddress? {
        val addressFields = fields.filter { it.id.startsWith("address_") && it.isEditable }
        if (addressFields.isEmpty()) return null

        val hasAnyValue = addressFields.any { it.value.isNotBlank() }
        if (!hasAnyValue) return null

        return UpdateUserAddress(
            street = getFieldValue(fields, "address_street"),
            rt = getFieldValue(fields, "address_rt"),
            rw = getFieldValue(fields, "address_rw"),
            subDistrict = getFieldValue(fields, "address_subDistrict"),
            district = getFieldValue(fields, "address_district"),
            city = getFieldValue(fields, "address_city"),
            province = getFieldValue(fields, "address_province"),
            postalCode = getFieldValue(fields, "address_postalCode")
        )
    }

    fun clearSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }
}

