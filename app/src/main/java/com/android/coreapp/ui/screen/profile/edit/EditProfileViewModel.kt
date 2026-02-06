package com.android.coreapp.ui.screen.profile.edit

import android.util.Base64
import android.util.Log
import android.util.Patterns
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.R
import com.android.data.source.local.datastore.AuthPreferences
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UpdateUserAddress
import com.android.domain.model.currentuser.UpdateUserInfo
import com.android.domain.model.currentuser.UpdateUserProfile
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserProfile
import com.android.domain.model.currentuser.UserType
import com.android.domain.usecase.user.GetCurrentUserUseCase
import com.android.domain.usecase.user.UpdateCurrentUserUseCase
import com.android.domain.usecase.user.UploadImageUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EditProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val updateCurrentUserUseCase: UpdateCurrentUserUseCase,
    private val uploadImageUseCase: UploadImageUseCase,
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<EditProfileEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadCurrentUser()
    }

    fun onEvent(event: EditProfileEvent) {
        when (event) {
            is EditProfileEvent.Refresh -> loadCurrentUser(true)
            is EditProfileEvent.Retry -> loadCurrentUser(true)

            is EditProfileEvent.SelectField -> {
                val field = _uiState.value.profileFields.find { it.id == event.fieldId } ?: return
                if (!field.isEditable) return
                
                val initialValue = when (field.fieldType) {
                    FieldType.DATE -> parseIsoToDisplay(field.value)
                    else -> field.value
                }
                
                _uiState.update {
                    it.copy(
                        activeFieldId = field.id,
                        editingValue = initialValue,
                        validationError = null,
                        isSheetVisible = true
                    )
                }
            }

            is EditProfileEvent.UpdateFieldValue -> {
                val newValue = event.value
                val activeField = _uiState.value.activeField ?: return

                val cleanValue = if (activeField.fieldType == FieldType.PHONE) {
                    newValue.removePrefix("+")
                } else {
                    newValue
                }
                
                val error = activeField.validator(cleanValue)
                
                _uiState.update {
                    it.copy(
                        editingValue = cleanValue,
                        validationError = error
                    )
                }
            }

            is EditProfileEvent.SaveProfile -> {
                saveField()
            }

            is EditProfileEvent.DismissSheet -> {
                _uiState.update { it.copy(isSheetVisible = false, activeFieldId = null) }
            }

            is EditProfileEvent.ShowDatePicker -> {
                _uiState.update { it.copy(isDatePickerVisible = true) }
            }

            is EditProfileEvent.DismissDatePicker -> {
                _uiState.update { it.copy(isDatePickerVisible = false) }
            }

            is EditProfileEvent.SelectDate -> {
                val displayDate = parseIsoToDisplay(event.date)
                _uiState.update {
                    it.copy(
                        editingValue = displayDate,
                        isDatePickerVisible = false,
                        validationError = null 
                    )
                }
            }

            is EditProfileEvent.ImageReadyForCrop -> {
                _uiState.update {
                    it.copy(
                        tempCropBitmap = event.bitmap,
                        tempFileName = event.filename,
                        isCropDialogVisible = true
                    )
                }
            }

            is EditProfileEvent.DismissCropDialog -> {
                _uiState.value.tempCropBitmap?.recycle()
                _uiState.update {
                    it.copy(
                        isCropDialogVisible = false,
                        tempCropBitmap = null
                    )
                }
            }

            is EditProfileEvent.ImageCropped -> {
                uploadImage(event.imageBytes, event.filename)
                _uiState.update { it.copy(isCropDialogVisible = false, tempCropBitmap = null) }
            }

            is EditProfileEvent.ClearToasts -> {
                // Not really needed if handled by effects or transient state,
                // but if using state for toasts (like in original), we clear it.
                // Here we use Effects for toasts, so this might be unused.
            }
        }
    }

    private fun loadCurrentUser(forceRefresh: Boolean = false) {
        viewModelScope.launch {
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
                                error = null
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

    private fun saveField() {
        val activeField = _uiState.value.activeField ?: return
        val editingValue = _uiState.value.editingValue
        
        val error = activeField.validator(editingValue)
        if (error != null) {
            _uiState.update { it.copy(validationError = error) }
            return
        }

        val finalValue = when (activeField.fieldType) {
            FieldType.DATE -> parseDisplayToIso(editingValue)
            else -> editingValue
        }

        val currentFields = _uiState.value.profileFields
        val updatedFields = currentFields.map { 
            if (it.id == activeField.id) it.copy(value = finalValue) else it 
        }
        
        _uiState.update { 
            it.copy(
                profileFields = updatedFields,
                fieldsBySection = updatedFields.groupBy { f -> f.section },
                isSheetVisible = false,
                activeFieldId = null
            ) 
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            
            val currentUser = _uiState.value.currentUser
            if (currentUser == null) return@launch

            val request = buildUpdateRequest(currentUser.type, updatedFields)

            Log.d("EditProfileViewModel", "Update Request: $request")

            updateCurrentUserUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val updatedUser = resource.data
                        val newFields = updatedUser?.let { buildProfileFields(it) } ?: updatedFields

                        updatedUser?.let { user ->
                            if (currentUser.user.name != user.user.name) {
                                authPreferences.saveUserName(user.user.name)
                            }
                        }
                        
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                currentUser = updatedUser,
                                profileFields = newFields,
                                fieldsBySection = newFields.groupBy { f -> f.section }
                            )
                        }
                        _effect.send(EditProfileEffect.ShowToast("Berhasil disimpan"))
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSaving = false) }
                        _effect.send(EditProfileEffect.ShowToast(resource.message ?: "Gagal menyimpan", true))

                        loadCurrentUser(true) 
                    }
                    else -> {}
                }
            }
        }
    }

    private fun uploadImage(imageBytes: ByteArray, filename: String) {
        viewModelScope.launch {
            val maxSizeBytes = 5 * 1024 * 1024
            if (imageBytes.size > maxSizeBytes) {
                _effect.send(EditProfileEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5 MB", true))
                return@launch
            }

            _uiState.update { it.copy(isUploadingImage = true) }

            try {
                val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

                uploadImageUseCase(base64Image, filename).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {}
                        is Resource.Success -> {
                            loadCurrentUser(forceRefresh = true)
                            resource.data?.uploadImage?.let { imageUrl ->
                                authPreferences.saveUserProfile(Constant.getAssetUrl(imageUrl))
                            }
                            _uiState.update { it.copy(isUploadingImage = false) }
                            _effect.send(EditProfileEffect.ShowToast("Foto berhasil diperbarui"))
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isUploadingImage = false) }
                            _effect.send(EditProfileEffect.ShowToast(resource.message ?: "Gagal mengunggah gambar", true))
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploadingImage = false) }
                _effect.send(EditProfileEffect.ShowToast(e.message ?: "Terjadi kesalahan", true))
            }
        }
    }

    private fun buildProfileFields(currentUser: CurrentUser): List<EditProfileField> {
        val fields = mutableListOf<EditProfileField>()
        val userInfo = currentUser.user
        val profile = currentUser.profile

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
                        !Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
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
                        !Patterns.EMAIL_ADDRESS.matcher(value).matches() -> "Format email tidak valid"
                        else -> null
                    }
                }
            )
        )

        when (profile) {
            is UserProfile.Student -> buildStudentFields(fields, profile)
            is UserProfile.Teacher -> buildTeacherFields(fields, profile)
            is UserProfile.Staff -> buildStaffFields(fields, profile)
            else -> {}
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

        // Address
        profile.address?.let { addAddressFields(fields, it) }

        // Physical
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

        // Other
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

        // Family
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
        
        // Employment
        fields.add(EditProfileField("ptkType", "Jenis PTK", profile.ptkType ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkPosition", "Jabatan", profile.ptkPosition ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkStatus", "Status Kepegawaian", profile.ptkStatus ?: "", R.drawable.ic_verified_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("assignmentDate", "Tanggal Penugasan", profile.assignmentDate ?: "", R.drawable.ic_calendar_24, isEditable = false, section = FieldSection.EMPLOYMENT, fieldType = FieldType.DATE))
        
        profile.address?.let { addAddressFields(fields, it) }
    }

    private fun buildStaffFields(fields: MutableList<EditProfileField>, profile: UserProfile.Staff) {

        fields.add(EditProfileField("nuptk", "NUPTK", profile.nuptk ?: "", R.drawable.ic_badge_24, isEditable = false, section = FieldSection.PERSONAL_INFO))

        fields.add(EditProfileField("nik", "NIK", profile.nik ?: "", R.drawable.ic_card_24, isEditable = false, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.NIK))
        fields.add(EditProfileField("npwp", "NPWP", profile.npwp ?: "", R.drawable.ic_card_24, isEditable = false, section = FieldSection.PERSONAL_INFO))
        fields.add(EditProfileField("gender", "Jenis Kelamin", profile.gender ?: "", R.drawable.ic_person_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Laki-laki", "Perempuan"), optionValues = listOf("MALE", "FEMALE")))
        fields.add(EditProfileField("birthDate", "Tanggal Lahir", profile.birthDate ?: "", R.drawable.ic_calendar_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DATE))
        fields.add(EditProfileField("religion", "Agama", profile.religion ?: "", R.drawable.ic_church_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"), optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN")))
        fields.add(EditProfileField("bloodType", "Golongan Darah", profile.bloodType ?: "", R.drawable.ic_favorite_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("A", "B", "AB", "O"), optionValues = listOf("A", "B", "AB", "O")))
        fields.add(EditProfileField("phone", "No. Telepon", profile.phone ?: "", R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.PHONE, validator = { if(it.length in 10..15 || it.isBlank()) null else "Minimal 10 digit" }))
        fields.add(EditProfileField("landline", "Telepon Rumah", profile.landline ?: "", R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.PHONE))
        
        fields.add(EditProfileField("ptkType", "Jenis PTK", profile.ptkType ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkPosition", "Jabatan", profile.ptkPosition ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkStatus", "Status Kepegawaian", profile.ptkStatus ?: "", R.drawable.ic_verified_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("assignmentDate", "Tanggal Penugasan", profile.assignmentDate ?: "", R.drawable.ic_calendar_24, isEditable = false, section = FieldSection.EMPLOYMENT, fieldType = FieldType.DATE))
        
        profile.address?.let { addAddressFields(fields, it) }
    }
    
    private fun addAddressFields(fields: MutableList<EditProfileField>, address: UserAddress) {
        fields.add(EditProfileField("address_street", "Jalan", address.street ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS))
        fields.add(EditProfileField("address_rt", "RT", address.rt ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS, keyboardType = KeyboardType.Number))
        fields.add(EditProfileField("address_rw", "RW", address.rw ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS, keyboardType = KeyboardType.Number))
        fields.add(EditProfileField("address_subDistrict", "Kelurahan/Desa", address.subDistrict ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS))
        fields.add(EditProfileField("address_district", "Kecamatan", address.district ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS))
        fields.add(EditProfileField("address_city", "Kota/Kabupaten", address.city ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS))
        fields.add(EditProfileField("address_province", "Provinsi", address.province ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS))
        fields.add(EditProfileField("address_postalCode", "Kode Pos", address.postalCode ?: "", R.drawable.ic_location_24, section = FieldSection.ADDRESS, keyboardType = KeyboardType.Number, validator = { if(it.length != 5 && it.isNotBlank()) "Kode pos harus 5 digit" else null }))
    }

    private fun getFieldValue(fields: List<EditProfileField>, fieldId: String): String? {
        return fields.find { it.id == fieldId }?.value?.takeIf { it.isNotBlank() }
    }

    private fun cleanPhoneNumber(phone: String?): String? {
        if (phone.isNullOrBlank()) return null
        val digitsOnly = phone.filter { it.isDigit() }
        return when {
            digitsOnly.startsWith("62") && digitsOnly.length > 10 -> "0" + digitsOnly.substring(2)
            else -> digitsOnly
        }
    }

    private fun buildUpdateRequest(userType: UserType, fields: List<EditProfileField>): UpdateCurrentUserRequest {
        val originalUser = _uiState.value.currentUser?.user
        val originalProfile = _uiState.value.currentUser?.profile

        // Helper to check if value changed
        fun <T> changed(current: T?, original: T?): T? {
            return if (current == original) null else current
        }

        // 1. User Info
        val nameValue = getFieldValue(fields, "name")
        val secondaryEmailValue = getFieldValue(fields, "secondaryEmail")
        
        val updateUserInfo = UpdateUserInfo(
            name = changed(nameValue, originalUser?.name),
            email = null, // Email is typically read-only or handled separately
            secondaryEmail = changed(secondaryEmailValue, originalUser?.secondaryEmail)
        ).takeIf { it.name != null || it.secondaryEmail != null }

        // 2. Profile Info
        val updateProfile: UpdateUserProfile? = when (userType) {
            UserType.STUDENT -> {
                val original = originalProfile as? UserProfile.Student
                val updateAddress = buildAddressFromFields(fields, original?.address)
                
                UpdateUserProfile.Student(
                    phone = changed(cleanPhoneNumber(getFieldValue(fields, "phone")), original?.phone),
                    birthPlace = changed(getFieldValue(fields, "birthPlace"), original?.birthPlace),
                    birthDate = changed(getFieldValue(fields, "birthDate"), original?.birthDate),
                    gender = changed(getFieldValue(fields, "gender"), original?.gender),
                    religion = changed(getFieldValue(fields, "religion"), original?.religion),
                    bloodType = changed(getFieldValue(fields, "bloodType"), original?.bloodType),
                    height = changed(getFieldValue(fields, "height")?.toIntOrNull(), original?.height),
                    weight = changed(getFieldValue(fields, "weight")?.toIntOrNull(), original?.weight),
                    residenceType = changed(getFieldValue(fields, "residenceType"), original?.residenceType),
                    transportationMode = changed(getFieldValue(fields, "transportationMode"), original?.transportationMode),
                    distance = changed(getFieldValue(fields, "distance")?.toIntOrNull(), original?.distance),
                    travelTime = changed(getFieldValue(fields, "travelTime")?.toIntOrNull(), original?.travelTime),
                    hobby = changed(getFieldValue(fields, "hobby"), original?.hobby),
                    dream = changed(getFieldValue(fields, "dream"), original?.dream),
                    siblings = changed(getFieldValue(fields, "siblings")?.toIntOrNull(), original?.siblings),
                    birthOrder = changed(getFieldValue(fields, "birthOrder")?.toIntOrNull(), original?.birthOrder),
                    address = updateAddress
                ).takeIf { 
                    it.phone != null || it.birthPlace != null || it.birthDate != null || 
                    it.gender != null || it.religion != null || it.bloodType != null || 
                    it.height != null || it.weight != null || it.residenceType != null || 
                    it.transportationMode != null || it.distance != null || it.travelTime != null || 
                    it.hobby != null || it.dream != null || it.siblings != null || 
                    it.birthOrder != null || it.address != null 
                }
            }
            UserType.TEACHER -> {
                val original = originalProfile as? UserProfile.Teacher
                val updateAddress = buildAddressFromFields(fields, original?.address)

                UpdateUserProfile.Teacher(
                    phone = changed(cleanPhoneNumber(getFieldValue(fields, "phone")), original?.phone),
                    landline = changed(cleanPhoneNumber(getFieldValue(fields, "landline")), original?.landline),
                    birthDate = changed(getFieldValue(fields, "birthDate"), original?.birthDate),
                    gender = changed(getFieldValue(fields, "gender"), original?.gender),
                    religion = changed(getFieldValue(fields, "religion"), original?.religion),
                    bloodType = changed(getFieldValue(fields, "bloodType"), original?.bloodType),
                    address = updateAddress
                ).takeIf { 
                    it.phone != null || it.landline != null || it.birthDate != null || 
                    it.gender != null || it.religion != null || it.bloodType != null || it.address != null
                }
            }
            UserType.STAFF -> {
                val original = originalProfile as? UserProfile.Staff
                val updateAddress = buildAddressFromFields(fields, original?.address)

                UpdateUserProfile.Staff(
                    phone = changed(cleanPhoneNumber(getFieldValue(fields, "phone")), original?.phone),
                    landline = changed(cleanPhoneNumber(getFieldValue(fields, "landline")), original?.landline),
                    birthDate = changed(getFieldValue(fields, "birthDate"), original?.birthDate),
                    gender = changed(getFieldValue(fields, "gender"), original?.gender),
                    religion = changed(getFieldValue(fields, "religion"), original?.religion),
                    bloodType = changed(getFieldValue(fields, "bloodType"), original?.bloodType),
                    address = updateAddress
                ).takeIf { 
                    it.phone != null || it.landline != null || it.birthDate != null || 
                    it.gender != null || it.religion != null || it.bloodType != null || it.address != null
                }
            }
            UserType.UNKNOWN -> null
        }

        return UpdateCurrentUserRequest(
            type = if (updateProfile != null) userType else null,
            user = updateUserInfo,
            profile = updateProfile
        )
    }

    private fun buildAddressFromFields(fields: List<EditProfileField>, original: UserAddress?): UpdateUserAddress? {
        fun <T> changed(current: T?, original: T?): T? {
            val cur = current?.toString()?.takeIf { it.isNotBlank() }
            val ori = original?.toString()?.takeIf { it.isNotBlank() }
            return if (cur == ori) null else current
        }

        val updateAddress = UpdateUserAddress(
            street = changed(getFieldValue(fields, "address_street"), original?.street),
            rt = changed(getFieldValue(fields, "address_rt"), original?.rt),
            rw = changed(getFieldValue(fields, "address_rw"), original?.rw),
            subDistrict = changed(getFieldValue(fields, "address_subDistrict"), original?.subDistrict),
            district = changed(getFieldValue(fields, "address_district"), original?.district),
            city = changed(getFieldValue(fields, "address_city"), original?.city),
            province = changed(getFieldValue(fields, "address_province"), original?.province),
            postalCode = changed(getFieldValue(fields, "address_postalCode"), original?.postalCode)
        )

        return updateAddress.takeIf {
            it.street != null || it.rt != null || it.rw != null || 
            it.subDistrict != null || it.district != null || it.city != null || 
            it.province != null || it.postalCode != null
        }
    }
}
