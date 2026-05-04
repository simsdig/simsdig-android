package com.android.coreapp.ui.screen.profile.edit

import android.util.Base64
import android.util.Patterns
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.coreapp.R
import com.android.domain.repository.SessionRepository
import com.android.domain.common.Constant
import com.android.domain.common.Resource
import com.android.domain.model.currentuser.CurrentUser
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.model.currentuser.LocationLevel
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UpdateUserAddress
import com.android.domain.model.currentuser.UpdateUserInfo
import com.android.domain.model.currentuser.UpdateUserProfile
import com.android.domain.model.currentuser.UserAddress
import com.android.domain.model.currentuser.UserProfile
import com.android.domain.model.currentuser.UserType
import com.android.domain.usecase.location.GetDistrictsUseCase
import com.android.domain.usecase.location.GetProvincesUseCase
import com.android.domain.usecase.location.GetRegenciesUseCase
import com.android.domain.usecase.location.GetVillagesUseCase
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
    private val sessionRepository: SessionRepository,
    private val getProvincesUseCase: GetProvincesUseCase,
    private val getRegenciesUseCase: GetRegenciesUseCase,
    private val getDistrictsUseCase: GetDistrictsUseCase,
    private val getVillagesUseCase: GetVillagesUseCase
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

                if (field.fieldType == FieldType.LOCATION_PICKER && field.locationLevel != null) {
                    onEvent(EditProfileEvent.OpenLocationPicker(field.locationLevel))
                    return
                }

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

            is EditProfileEvent.ClearToasts -> {}

            is EditProfileEvent.OpenLocationPicker -> {
                _uiState.update {
                    it.copy(
                        activeLocationLevel = event.level,
                        locationSearchQuery = "",
                        locationError = null
                    )
                }
                fetchLocationsFor(event.level)
            }

            is EditProfileEvent.DismissLocationPicker -> {
                _uiState.update {
                    it.copy(
                        activeLocationLevel = null,
                        locationSearchQuery = "",
                        locationError = null
                    )
                }
            }

            is EditProfileEvent.SearchLocation -> {
                _uiState.update { it.copy(locationSearchQuery = event.query) }
            }

            is EditProfileEvent.SelectLocation -> {
                handleLocationSelected(event.level, event.item)
            }

            is EditProfileEvent.RetryLocationLoad -> {
                _uiState.update { it.copy(locationError = null) }
                fetchLocationsFor(event.level)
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
                        val address = extractAddress(currentUser)
                        val fields = currentUser?.let { buildProfileFields(it, address) } ?: emptyList()
                        val fieldsBySection = fields.groupBy { it.section }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = currentUser,
                                profileFields = fields,
                                fieldsBySection = fieldsBySection,
                                selectedAddress = address,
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

    private fun extractAddress(currentUser: CurrentUser?): UserAddress? {
        return when (val profile = currentUser?.profile) {
            is UserProfile.Student -> profile.address
            is UserProfile.Teacher -> profile.address
            is UserProfile.Staff -> profile.address
            else -> null
        }
    }

    private fun fetchLocationsFor(level: LocationLevel) {
        viewModelScope.launch {
            val selectedAddress = _uiState.value.selectedAddress
            val flow = when (level) {
                LocationLevel.PROVINCE -> getProvincesUseCase()
                LocationLevel.REGENCY -> {
                    val code = selectedAddress?.province?.code ?: return@launch
                    getRegenciesUseCase(code)
                }
                LocationLevel.DISTRICT -> {
                    val code = selectedAddress?.regency?.code ?: return@launch
                    getDistrictsUseCase(code)
                }
                LocationLevel.VILLAGE -> {
                    val code = selectedAddress?.district?.code ?: return@launch
                    getVillagesUseCase(code)
                }
            }

            flow.collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(loadingLocationLevel = level, locationError = null) }
                    }
                    is Resource.Success -> {
                        val items = resource.data ?: emptyList()
                        _uiState.update { state ->
                            when (level) {
                                LocationLevel.PROVINCE -> state.copy(availableProvinces = items, loadingLocationLevel = null)
                                LocationLevel.REGENCY -> state.copy(availableRegencies = items, loadingLocationLevel = null)
                                LocationLevel.DISTRICT -> state.copy(availableDistricts = items, loadingLocationLevel = null)
                                LocationLevel.VILLAGE -> state.copy(availableVillages = items, loadingLocationLevel = null)
                            }
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(loadingLocationLevel = null, locationError = resource.message)
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun handleLocationSelected(level: LocationLevel, item: LocationItem) {
        val current = _uiState.value.selectedAddress
        val newAddress = when (level) {
            LocationLevel.PROVINCE -> UserAddress(
                province = item,
                regency = null,
                district = null,
                village = null
            )
            LocationLevel.REGENCY -> UserAddress(
                province = current?.province,
                regency = item,
                district = null,
                village = null
            )
            LocationLevel.DISTRICT -> UserAddress(
                province = current?.province,
                regency = current?.regency,
                district = item,
                village = null
            )
            LocationLevel.VILLAGE -> UserAddress(
                province = current?.province,
                regency = current?.regency,
                district = current?.district,
                village = item
            )
        }

        val currentUser = _uiState.value.currentUser ?: return
        val newFields = buildProfileFields(currentUser, newAddress)
        val newFieldsBySection = newFields.groupBy { it.section }

        _uiState.update {
            it.copy(
                selectedAddress = newAddress,
                profileFields = newFields,
                fieldsBySection = newFieldsBySection,
                activeLocationLevel = null,
                locationSearchQuery = "",
                availableRegencies = if (level == LocationLevel.PROVINCE) emptyList() else it.availableRegencies,
                availableDistricts = if (level.ordinal <= LocationLevel.REGENCY.ordinal) emptyList() else it.availableDistricts,
                availableVillages = if (level.ordinal <= LocationLevel.DISTRICT.ordinal) emptyList() else it.availableVillages
            )
        }

        triggerAddressSave(newAddress, currentUser.type)
    }

    private fun triggerAddressSave(address: UserAddress, userType: UserType) {
        viewModelScope.launch {
            val updateAddress = UpdateUserAddress(
                provinceCode = address.province?.code,
                regencyCode = address.regency?.code,
                districtCode = address.district?.code,
                villageCode = address.village?.code
            )

            val updateProfile: UpdateUserProfile? = when (userType) {
                UserType.STUDENT -> UpdateUserProfile.Student(address = updateAddress)
                UserType.TEACHER -> UpdateUserProfile.Teacher(address = updateAddress)
                UserType.STAFF -> UpdateUserProfile.Staff(address = updateAddress)
                UserType.UNKNOWN -> null
            }

            val request = UpdateCurrentUserRequest(
                type = userType,
                profile = updateProfile
            )

            updateCurrentUserUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val updatedUser = resource.data
                        if (updatedUser != null) {
                            val newAddress = extractAddress(updatedUser)
                            val newFields = buildProfileFields(updatedUser, newAddress)
                            _uiState.update {
                                it.copy(
                                    currentUser = updatedUser,
                                    selectedAddress = newAddress,
                                    profileFields = newFields,
                                    fieldsBySection = newFields.groupBy { f -> f.section }
                                )
                            }
                        }
                        _effect.trySend(EditProfileEffect.ShowToast("Alamat tersimpan"))
                    }
                    is Resource.Error -> {
                        _effect.trySend(EditProfileEffect.ShowToast(resource.message ?: "Gagal menyimpan alamat", true))
                        loadCurrentUser(true)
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

            updateCurrentUserUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        val updatedUser = resource.data
                        val address = extractAddress(updatedUser)
                        val newFields = updatedUser?.let { buildProfileFields(it, address) } ?: updatedFields

                        updatedUser?.let { user ->
                            if (currentUser.user.name != user.user.name) {
                                sessionRepository.saveUserName(user.user.name)
                            }
                        }

                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                currentUser = updatedUser,
                                selectedAddress = address,
                                profileFields = newFields,
                                fieldsBySection = newFields.groupBy { f -> f.section }
                            )
                        }
                        _effect.trySend(EditProfileEffect.ShowToast("Berhasil disimpan"))
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSaving = false) }
                        _effect.trySend(EditProfileEffect.ShowToast(resource.message ?: "Gagal menyimpan", true))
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
                _effect.trySend(EditProfileEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5 MB", true))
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
                                sessionRepository.saveUserProfile(Constant.getAssetUrl(imageUrl))
                            }
                            _uiState.update { it.copy(isUploadingImage = false) }
                            _effect.trySend(EditProfileEffect.ShowToast("Foto berhasil diperbarui"))
                        }
                        is Resource.Error -> {
                            _uiState.update { it.copy(isUploadingImage = false) }
                            _effect.trySend(EditProfileEffect.ShowToast(resource.message ?: "Gagal mengunggah gambar", true))
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isUploadingImage = false) }
                _effect.trySend(EditProfileEffect.ShowToast(e.message ?: "Terjadi kesalahan", true))
            }
        }
    }

    private fun buildProfileFields(currentUser: CurrentUser, address: UserAddress?): List<EditProfileField> {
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
            is UserProfile.Student -> buildStudentFields(fields, profile, address)
            is UserProfile.Teacher -> buildTeacherFields(fields, profile, address)
            is UserProfile.Staff -> buildStaffFields(fields, profile, address)
            else -> {}
        }

        return fields
    }

    private fun buildStudentFields(fields: MutableList<EditProfileField>, profile: UserProfile.Student, address: UserAddress?) {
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

        addAddressFields(fields, address)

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

    private fun buildTeacherFields(fields: MutableList<EditProfileField>, profile: UserProfile.Teacher, address: UserAddress?) {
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

        fields.add(EditProfileField("ptkType", "Jenis PTK", profile.ptkType ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkPosition", "Jabatan", profile.ptkPosition ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkStatus", "Status Kepegawaian", profile.ptkStatus ?: "", R.drawable.ic_verified_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("assignmentDate", "Tanggal Penugasan", profile.assignmentDate ?: "", R.drawable.ic_calendar_24, isEditable = false, section = FieldSection.EMPLOYMENT, fieldType = FieldType.DATE))

        addAddressFields(fields, address)
    }

    private fun buildStaffFields(fields: MutableList<EditProfileField>, profile: UserProfile.Staff, address: UserAddress?) {
        fields.add(EditProfileField("nuptk", "NUPTK", profile.nuptk ?: "", R.drawable.ic_badge_24, isEditable = false, section = FieldSection.PERSONAL_INFO))
        fields.add(EditProfileField("nik", "NIK", profile.nik ?: "", R.drawable.ic_card_24, isEditable = false, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.NIK))
        fields.add(EditProfileField("npwp", "NPWP", profile.npwp ?: "", R.drawable.ic_card_24, isEditable = false, section = FieldSection.PERSONAL_INFO))
        fields.add(EditProfileField("gender", "Jenis Kelamin", profile.gender ?: "", R.drawable.ic_person_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Laki-laki", "Perempuan"), optionValues = listOf("MALE", "FEMALE")))
        fields.add(EditProfileField("birthDate", "Tanggal Lahir", profile.birthDate ?: "", R.drawable.ic_calendar_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DATE))
        fields.add(EditProfileField("religion", "Agama", profile.religion ?: "", R.drawable.ic_church_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"), optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN")))
        fields.add(EditProfileField("bloodType", "Golongan Darah", profile.bloodType ?: "", R.drawable.ic_favorite_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("A", "B", "AB", "O"), optionValues = listOf("A", "B", "AB", "O")))
        fields.add(EditProfileField("phone", "No. Telepon", profile.phone ?: "", R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.PHONE, validator = { if (it.length in 10..15 || it.isBlank()) null else "Minimal 10 digit" }))
        fields.add(EditProfileField("landline", "Telepon Rumah", profile.landline ?: "", R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.PHONE))

        fields.add(EditProfileField("ptkType", "Jenis PTK", profile.ptkType ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkPosition", "Jabatan", profile.ptkPosition ?: "", R.drawable.ic_work_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("ptkStatus", "Status Kepegawaian", profile.ptkStatus ?: "", R.drawable.ic_verified_24, isEditable = false, section = FieldSection.EMPLOYMENT))
        fields.add(EditProfileField("assignmentDate", "Tanggal Penugasan", profile.assignmentDate ?: "", R.drawable.ic_calendar_24, isEditable = false, section = FieldSection.EMPLOYMENT, fieldType = FieldType.DATE))

        addAddressFields(fields, address)
    }

    private fun addAddressFields(fields: MutableList<EditProfileField>, address: UserAddress?) {
        val provinceEnabled = true
        val regencyEnabled = address?.province != null
        val districtEnabled = address?.regency != null
        val villageEnabled = address?.district != null

        fields.add(
            EditProfileField(
                id = "address_province",
                label = "Provinsi",
                value = address?.province?.name ?: "",
                icon = R.drawable.ic_location_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = provinceEnabled,
                placeholder = "Pilih provinsi",
                locationLevel = LocationLevel.PROVINCE,
                locationCode = address?.province?.code
            )
        )
        fields.add(
            EditProfileField(
                id = "address_regency",
                label = "Kabupaten/Kota",
                value = address?.regency?.name ?: "",
                icon = R.drawable.ic_location_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = regencyEnabled,
                placeholder = if (regencyEnabled) "Pilih kabupaten/kota" else "Pilih provinsi terlebih dahulu",
                locationLevel = LocationLevel.REGENCY,
                locationCode = address?.regency?.code
            )
        )
        fields.add(
            EditProfileField(
                id = "address_district",
                label = "Kecamatan",
                value = address?.district?.name ?: "",
                icon = R.drawable.ic_location_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = districtEnabled,
                placeholder = if (districtEnabled) "Pilih kecamatan" else "Pilih kabupaten/kota terlebih dahulu",
                locationLevel = LocationLevel.DISTRICT,
                locationCode = address?.district?.code
            )
        )
        fields.add(
            EditProfileField(
                id = "address_village",
                label = "Kelurahan/Desa",
                value = address?.village?.name ?: "",
                icon = R.drawable.ic_location_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.LOCATION_PICKER,
                isEditable = villageEnabled,
                placeholder = if (villageEnabled) "Pilih kelurahan/desa" else "Pilih kecamatan terlebih dahulu",
                locationLevel = LocationLevel.VILLAGE,
                locationCode = address?.village?.code
            )
        )
    }

    private fun getFieldValue(fields: List<EditProfileField>, fieldId: String): String? {
        return fields.find { it.id == fieldId }?.value?.takeIf { it.isNotBlank() && it != "-" }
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
        val updateUserInfo = UpdateUserInfo(
            name = getFieldValue(fields, "name"),
            email = getFieldValue(fields, "email"),
            secondaryEmail = getFieldValue(fields, "secondaryEmail")
        )

        val updateAddress = buildAddressFromState()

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

    private fun buildAddressFromState(): UpdateUserAddress? {
        val address = _uiState.value.selectedAddress ?: return null
        if (address.province == null && address.regency == null && address.district == null && address.village == null) return null
        return UpdateUserAddress(
            provinceCode = address.province?.code,
            regencyCode = address.regency?.code,
            districtCode = address.district?.code,
            villageCode = address.village?.code
        )
    }
}
