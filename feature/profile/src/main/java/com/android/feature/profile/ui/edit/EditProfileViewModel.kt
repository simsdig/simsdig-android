package com.android.feature.profile.ui.edit

import android.graphics.Bitmap
import android.util.Patterns
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.feature.profile.R
import com.android.core.common.session.SessionRepository
import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateGuardianInfo
import com.android.core.common.user.model.UpdateParentInfo
import com.android.core.common.user.model.UpdateUserAddress
import com.android.core.common.user.model.UpdateUserInfo
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.feature.profile.domain.usecase.location.GetCountriesUseCase
import com.android.feature.profile.domain.usecase.location.GetDistrictsUseCase
import com.android.feature.profile.domain.usecase.location.GetProvincesUseCase
import com.android.feature.profile.domain.usecase.location.GetRegenciesUseCase
import com.android.feature.profile.domain.usecase.location.GetVillagesUseCase
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UpdateCurrentUserUseCase
import com.android.core.common.user.UploadImageUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val updateCurrentUserUseCase: UpdateCurrentUserUseCase,
    private val uploadImageUseCase: UploadImageUseCase,
    private val sessionRepository: SessionRepository,
    private val getProvincesUseCase: GetProvincesUseCase,
    private val getRegenciesUseCase: GetRegenciesUseCase,
    private val getDistrictsUseCase: GetDistrictsUseCase,
    private val getVillagesUseCase: GetVillagesUseCase,
    private val getCountriesUseCase: GetCountriesUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<EditProfileEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        loadCurrentUser()
        ensureCountriesLoaded()
    }

    // === Public intents (MVVM) ===

    fun refresh() {
        loadCurrentUser(forceRefresh = true, isRefresh = true)
        ensureCountriesLoaded()
    }

    fun retry() {
        loadCurrentUser(true)
        ensureCountriesLoaded()
    }

    fun selectField(fieldId: String) {
        val field = _uiState.value.profileFields.find { it.id == fieldId } ?: return
        if (!field.isEditable) return

        if (field.fieldType == FieldType.LOCATION_PICKER && field.locationLevel != null) {
            openLocationPicker(field.locationLevel)
            return
        }

        if (field.fieldType == FieldType.COUNTRY_PICKER) {
            val target = if (field.id == "address_country") {
                CountryPickerTarget.ADDRESS_COUNTRY
            } else {
                CountryPickerTarget.NATIONALITY
            }
            openCountryPicker(target)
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
                validationError = it.fieldErrors[field.id],
                isSheetVisible = true
            )
        }
    }

    fun updateFieldValue(value: String) {
        val newValue = value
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

    fun dismissSheet() {
        _uiState.update { it.copy(isSheetVisible = false, activeFieldId = null) }
    }

    fun showDatePicker() {
        _uiState.update { it.copy(isDatePickerVisible = true) }
    }

    fun dismissDatePicker() {
        _uiState.update { it.copy(isDatePickerVisible = false) }
    }

    fun selectDate(date: String) {
        val displayDate = parseIsoToDisplay(date)
        _uiState.update {
            it.copy(
                editingValue = displayDate,
                isDatePickerVisible = false,
                validationError = null
            )
        }
    }

    fun imageReadyForCrop(bitmap: Bitmap, filename: String) {
        _uiState.update {
            it.copy(
                tempCropBitmap = bitmap,
                tempFileName = filename,
                isCropDialogVisible = true
            )
        }
    }

    fun dismissCropDialog() {
        _uiState.value.tempCropBitmap?.recycle()
        _uiState.update {
            it.copy(
                isCropDialogVisible = false,
                tempCropBitmap = null
            )
        }
    }

    fun imageCropped(bitmap: Bitmap, filename: String) {
        _uiState.update { it.copy(isCropDialogVisible = false, tempCropBitmap = null) }
        viewModelScope.launch {
            val imageBytes = try {
                // JPEG re-encoding (possibly several passes to hit the 5 MB cap) is CPU-bound and
                // was previously done synchronously on the caller's thread (a Compose click
                // handler), freezing the UI while it ran. Push it off the main thread.
                withContext(Dispatchers.Default) { compressToJpeg(bitmap) }
            } catch (e: Exception) {
                _effect.trySend(EditProfileEffect.ShowToast("Gagal memproses gambar", true))
                return@launch
            }
            uploadImage(imageBytes, filename)
        }
    }

    private fun compressToJpeg(bitmap: Bitmap): ByteArray {
        try {
            val outputStream = java.io.ByteArrayOutputStream()
            var quality = 90
            var imageBytes: ByteArray
            do {
                outputStream.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                imageBytes = outputStream.toByteArray()
                quality -= 10
            } while (imageBytes.size > 5 * 1024 * 1024 && quality > 10)
            return imageBytes
        } finally {
            bitmap.recycle()
        }
    }

    fun clearToasts() {}

    fun openLocationPicker(level: LocationLevel) {
        _uiState.update {
            it.copy(
                isLocationPickerVisible = true,
                activeLocationLevel = level,
                locationSearchQuery = "",
                locationError = null
            )
        }
        fetchLocationsFor(level)
    }

    fun dismissLocationPicker() {
        _uiState.update {
            it.copy(
                isLocationPickerVisible = false,
                activeLocationLevel = null,
                locationSearchQuery = "",
                locationError = null
            )
        }
    }

    fun searchLocation(query: String) {
        _uiState.update { it.copy(locationSearchQuery = query) }
    }

    fun selectLocation(level: LocationLevel, item: LocationItem) {
        handleLocationSelected(level, item)
    }

    fun retryLocationLoad(level: LocationLevel) {
        _uiState.update { it.copy(locationError = null) }
        fetchLocationsFor(level)
    }

    fun openCountryPicker(target: CountryPickerTarget) {
        _uiState.update {
            it.copy(
                activeCountryPickerTarget = target,
                isCountryPickerVisible = true,
                countriesSearchQuery = "",
                countriesError = null
            )
        }
        ensureCountriesLoaded()
    }

    fun dismissCountryPicker() {
        _uiState.update {
            it.copy(
                isCountryPickerVisible = false,
                countriesSearchQuery = ""
            )
        }
    }

    fun searchCountry(query: String) {
        _uiState.update { it.copy(countriesSearchQuery = query) }
    }

    fun selectCountry(item: LocationItem) {
        handleCountrySelected(item)
    }

    fun retryCountriesLoad() {
        _uiState.update { it.copy(countriesError = null) }
        fetchCountries()
    }

    fun clearActiveField() {
        val activeField = _uiState.value.activeField ?: return
        val updatedFields = _uiState.value.profileFields.map {
            if (it.id == activeField.id) it.copy(value = "") else it
        }
        _uiState.update {
            it.copy(
                profileFields = updatedFields,
                fieldsBySection = updatedFields.groupBy { f -> f.section },
                isSheetVisible = false,
                activeFieldId = null,
                hasPendingChanges = true,
                fieldErrors = it.fieldErrors - activeField.id
            )
        }
    }

    fun toggleGuardian() {
        _uiState.update { it.copy(isGuardianEnabled = !it.isGuardianEnabled, hasPendingChanges = true) }
    }

    fun clearLocation(level: LocationLevel) {
        val current = _uiState.value.selectedAddress ?: UserAddress()
        val cleared = when (level) {
            LocationLevel.PROVINCE -> current.copy(province = null, regency = null, district = null, village = null)
            LocationLevel.REGENCY -> current.copy(regency = null, district = null, village = null)
            LocationLevel.DISTRICT -> current.copy(district = null, village = null)
            LocationLevel.VILLAGE -> current.copy(village = null)
        }
        val currentUser = _uiState.value.currentUser ?: return
        val newFields = mergeWithCurrentEdits(
            buildProfileFields(
                currentUser = currentUser,
                address = cleared,
                selectedNationality = _uiState.value.selectedNationality,
                selectedAddressCountry = _uiState.value.selectedAddressCountry
            ),
            _uiState.value.profileFields
        )
        _uiState.update {
            it.copy(
                selectedAddress = cleared,
                profileFields = newFields,
                fieldsBySection = newFields.groupBy { f -> f.section },
                isLocationPickerVisible = false,
                availableRegencies = if (level == LocationLevel.PROVINCE) emptyList() else it.availableRegencies,
                availableDistricts = if (level.ordinal <= LocationLevel.REGENCY.ordinal) emptyList() else it.availableDistricts,
                availableVillages = if (level.ordinal <= LocationLevel.DISTRICT.ordinal) emptyList() else it.availableVillages,
                hasPendingChanges = true
            )
        }
    }

    // === Internal logic (unchanged) ===

    private fun loadCurrentUser(forceRefresh: Boolean = false, isRefresh: Boolean = false) {
        viewModelScope.launch {
            getCurrentUserUseCase(forceRefresh).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        if (isRefresh) {
                            _uiState.update { it.copy(isRefreshing = true, error = null) }
                        } else {
                            _uiState.update { it.copy(isLoading = true, error = null) }
                        }
                    }
                    is Resource.Success -> {
                        val currentUser = resource.data
                        val address = extractAddress(currentUser)
                        val nationalityCode = extractNationalityCode(currentUser)
                        val addressCountryCode = address?.country?.code?.takeIf { it.isNotBlank() }
                        val selectedNationality = resolveCountrySelection(
                            code = nationalityCode,
                            availableCountries = _uiState.value.availableCountries
                        )
                        val selectedAddressCountry = resolveCountrySelection(
                            code = addressCountryCode,
                            fallbackName = address?.country?.name,
                            availableCountries = _uiState.value.availableCountries
                        )
                        val selectedAddress = address?.copy(country = selectedAddressCountry ?: address.country)
                        val fields = currentUser?.let {
                            buildProfileFields(
                                currentUser = it,
                                address = selectedAddress,
                                selectedNationality = selectedNationality,
                                selectedAddressCountry = selectedAddressCountry
                            )
                        } ?: emptyList()
                        val fieldsBySection = fields.groupBy { it.section }
                        val isGuardianEnabled = (currentUser?.profile as? UserProfile.Student)
                            ?.guardian?.name?.isNotBlank() == true
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                currentUser = currentUser,
                                profileFields = fields,
                                fieldsBySection = fieldsBySection,
                                selectedAddress = selectedAddress,
                                selectedNationality = selectedNationality,
                                selectedAddressCountry = selectedAddressCountry,
                                isGuardianEnabled = isGuardianEnabled,
                                error = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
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

    private fun extractNationalityCode(currentUser: CurrentUser?): String? {
        return when (val profile = currentUser?.profile) {
            is UserProfile.Student -> profile.nationality?.takeIf { it.isNotBlank() }
            is UserProfile.Teacher -> profile.nationality?.takeIf { it.isNotBlank() }
            is UserProfile.Staff -> profile.nationality?.takeIf { it.isNotBlank() }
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
        val baseAddress = current ?: UserAddress()
        val newAddress = when (level) {
            LocationLevel.PROVINCE -> baseAddress.copy(province = item, regency = null, district = null, village = null)
            LocationLevel.REGENCY -> baseAddress.copy(regency = item, district = null, village = null)
            LocationLevel.DISTRICT -> baseAddress.copy(district = item, village = null)
            LocationLevel.VILLAGE -> baseAddress.copy(village = item)
        }

        val currentUser = _uiState.value.currentUser ?: return
        val newFields = mergeWithCurrentEdits(
            buildProfileFields(
                currentUser = currentUser,
                address = newAddress,
                selectedNationality = _uiState.value.selectedNationality,
                selectedAddressCountry = _uiState.value.selectedAddressCountry
            ),
            _uiState.value.profileFields
        )
        val newFieldsBySection = newFields.groupBy { it.section }

        val nextLevel = when (level) {
            LocationLevel.PROVINCE -> LocationLevel.REGENCY
            LocationLevel.REGENCY -> LocationLevel.DISTRICT
            LocationLevel.DISTRICT -> LocationLevel.VILLAGE
            LocationLevel.VILLAGE -> null
        }

        _uiState.update {
            it.copy(
                selectedAddress = newAddress,
                profileFields = newFields,
                fieldsBySection = newFieldsBySection,
                isLocationPickerVisible = nextLevel != null,
                activeLocationLevel = nextLevel,
                locationSearchQuery = "",
                availableRegencies = if (level == LocationLevel.PROVINCE) emptyList() else it.availableRegencies,
                availableDistricts = if (level.ordinal <= LocationLevel.REGENCY.ordinal) emptyList() else it.availableDistricts,
                availableVillages = if (level.ordinal <= LocationLevel.DISTRICT.ordinal) emptyList() else it.availableVillages
            )
        }

        if (nextLevel != null) {
            fetchLocationsFor(nextLevel)
        }
    }

    private fun fetchCountries() {
        viewModelScope.launch {
            getCountriesUseCase().collect { resource ->
                when (resource) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoadingCountries = true, countriesError = null) }
                    }
                    is Resource.Success -> {
                        val countries = resource.data ?: emptyList()
                        val currentState = _uiState.value
                        val selectedNationality = reconcileCountrySelection(currentState.selectedNationality, countries)
                        val selectedAddressCountry = reconcileCountrySelection(currentState.selectedAddressCountry, countries)
                        val selectedAddress = currentState.selectedAddress?.copy(
                            country = selectedAddressCountry ?: currentState.selectedAddress.country
                        )
                        val fields = currentState.currentUser?.let { currentUser ->
                            mergeWithCurrentEdits(
                                buildProfileFields(
                                    currentUser = currentUser,
                                    address = selectedAddress,
                                    selectedNationality = selectedNationality,
                                    selectedAddressCountry = selectedAddressCountry
                                ),
                                currentState.profileFields
                            )
                        } ?: currentState.profileFields
                        _uiState.update {
                            it.copy(
                                availableCountries = countries,
                                isLoadingCountries = false,
                                selectedAddress = selectedAddress,
                                selectedNationality = selectedNationality,
                                selectedAddressCountry = selectedAddressCountry,
                                profileFields = fields,
                                fieldsBySection = fields.groupBy { f -> f.section }
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(isLoadingCountries = false, countriesError = resource.message)
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun ensureCountriesLoaded() {
        val state = _uiState.value
        if (state.availableCountries.isNotEmpty() || state.isLoadingCountries) return
        fetchCountries()
    }

    private fun handleCountrySelected(item: LocationItem) {
        val currentUser = _uiState.value.currentUser ?: return
        val address = _uiState.value.selectedAddress
        val target = _uiState.value.activeCountryPickerTarget
        val selectedNationality = if (target == CountryPickerTarget.NATIONALITY) item else _uiState.value.selectedNationality
        val selectedAddressCountry = if (target == CountryPickerTarget.ADDRESS_COUNTRY) item else _uiState.value.selectedAddressCountry
        val newAddress = if (target == CountryPickerTarget.ADDRESS_COUNTRY) {
            (address ?: UserAddress()).copy(country = item)
        } else {
            address
        }
        val newFields = mergeWithCurrentEdits(
            buildProfileFields(
                currentUser = currentUser,
                address = newAddress,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry
            ),
            _uiState.value.profileFields
        )
        _uiState.update {
            it.copy(
                selectedAddress = newAddress,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry,
                profileFields = newFields,
                fieldsBySection = newFields.groupBy { f -> f.section },
                isCountryPickerVisible = false,
                countriesSearchQuery = "",
                hasPendingChanges = true
            )
        }
    }

    fun saveField() {
        val activeField = _uiState.value.activeField ?: return
        val editingValue = _uiState.value.editingValue

        val error = activeField.validator(editingValue)
        if (error != null) {
            _uiState.update { it.copy(validationError = error) }
            return
        }

        val finalValue = when (activeField.fieldType) {
            FieldType.DATE -> parseDisplayToIso(editingValue)
            FieldType.PHONE -> {
                val digits = editingValue.filter { it.isDigit() }
                if (digits.startsWith("0")) "62" + digits.substring(1) else digits
            }
            else -> editingValue
        }

        val updatedFields = _uiState.value.profileFields.map {
            if (it.id == activeField.id) it.copy(value = finalValue) else it
        }

        _uiState.update {
            it.copy(
                profileFields = updatedFields,
                fieldsBySection = updatedFields.groupBy { f -> f.section },
                isSheetVisible = false,
                activeFieldId = null,
                hasPendingChanges = true,
                fieldErrors = it.fieldErrors - activeField.id
            )
        }
    }

    fun saveAllChanges() {
        val currentUser = _uiState.value.currentUser ?: return
        val fields = _uiState.value.profileFields
        if (currentUser.type != UserType.GENERAL) {
            val addressValidationError = validateRequiredAddressForSubmit(fields, _uiState.value.selectedAddress)
            if (addressValidationError != null) {
                viewModelScope.launch {
                    _effect.trySend(EditProfileEffect.ShowToast(addressValidationError, true))
                }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingAll = true) }
            val request = buildUpdateRequest(currentUser.type, fields)

            updateCurrentUserUseCase(request).collect { resource ->
                when (resource) {
                    is Resource.Loading -> {}
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(isSavingAll = false, hasPendingChanges = false, fieldErrors = emptyMap())
                        }
                        _effect.trySend(EditProfileEffect.ShowToast("Profil berhasil disimpan"))
                        loadCurrentUser(forceRefresh = true)
                    }
                    is Resource.Error -> {
                        _uiState.update { it.copy(isSavingAll = false) }
                        if (resource.isUnauthorized) {
                            // TokenAuthenticator already cleared the session and emitted
                            // SessionExpiredEvent, which redirects to login app-wide — showing
                            // a "save failed" toast here too would just be a confusing double
                            // message racing the redirect.
                            return@collect
                        }
                        val fieldErrorMap = resource.fieldErrors
                            .mapNotNull { fe -> mapServerFieldToUiFieldId(fe.field)?.let { it to fe.message } }
                            .toMap()
                        _uiState.update { it.copy(fieldErrors = fieldErrorMap) }
                        _effect.trySend(EditProfileEffect.ShowToast(resource.message ?: "Gagal menyimpan", true))
                        fieldErrorMap.keys.firstOrNull()?.let { selectField(it) }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun validateRequiredAddressForSubmit(fields: List<EditProfileField>, selectedAddress: UserAddress?): String? {
        val a = selectedAddress
        if (a?.regency != null && a.province == null) return "Pilih provinsi dulu"
        if (a?.district != null && a.regency == null) return "Pilih kabupaten/kota dulu"
        if (a?.village != null && a.district == null) return "Pilih kecamatan dulu"

        val postalCode = getFieldValue(fields, "address_postal_code")
        if (postalCode != null && !postalCode.all(Char::isDigit)) return "Kode pos hanya boleh angka"

        return null
    }

    fun discardAllChanges() {
        val currentUser = _uiState.value.currentUser ?: return
        val address = extractAddress(currentUser)
        val nationalityCode = extractNationalityCode(currentUser)
        val addressCountryCode = address?.country?.code?.takeIf { it.isNotBlank() }
        val selectedNationality = resolveCountrySelection(
            code = nationalityCode,
            availableCountries = _uiState.value.availableCountries
        )
        val selectedAddressCountry = resolveCountrySelection(
            code = addressCountryCode,
            fallbackName = address?.country?.name,
            availableCountries = _uiState.value.availableCountries
        )
        val selectedAddress = address?.copy(country = selectedAddressCountry ?: address.country)
        val fields = buildProfileFields(
            currentUser = currentUser,
            address = selectedAddress,
            selectedNationality = selectedNationality,
            selectedAddressCountry = selectedAddressCountry
        )
        val isGuardianEnabled = (currentUser.profile as? UserProfile.Student)
            ?.guardian?.name?.isNotBlank() == true
        _uiState.update {
            it.copy(
                profileFields = fields,
                fieldsBySection = fields.groupBy { f -> f.section },
                selectedAddress = selectedAddress,
                selectedNationality = selectedNationality,
                selectedAddressCountry = selectedAddressCountry,
                isGuardianEnabled = isGuardianEnabled,
                hasPendingChanges = false
            )
        }
    }

    private suspend fun uploadImage(imageBytes: ByteArray, filename: String) {
        val maxSizeBytes = 5 * 1024 * 1024
        if (imageBytes.size > maxSizeBytes) {
            _effect.trySend(EditProfileEffect.ShowToast("Ukuran file terlalu besar. Maksimal 5 MB", true))
            return
        }

        _uiState.update { it.copy(isUploadingImage = true) }

        try {
            // Uploaded as raw bytes over multipart (see UserApiService.uploadImage) -- no need to
            // Base64-encode here just to have the repository immediately Base64-decode it back.
            uploadImageUseCase(imageBytes, filename).collect { resource ->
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

    private fun buildProfileFields(
        currentUser: CurrentUser,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null
    ): List<EditProfileField> {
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
                isEditable = false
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
            is UserProfile.Student -> buildStudentFields(fields, profile, userInfo.nickname, address, selectedNationality, selectedAddressCountry)
            is UserProfile.Teacher -> buildTeacherFields(fields, profile, address, selectedNationality, selectedAddressCountry)
            is UserProfile.Staff -> buildStaffFields(fields, profile, address, selectedNationality, selectedAddressCountry)
            else -> {}
        }

        return fields
    }

    private fun buildStudentFields(
        fields: MutableList<EditProfileField>,
        profile: UserProfile.Student,
        nickname: String?,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null
    ) {
        fields.add(
            EditProfileField(
                id = "nickname",
                label = "Nama Panggilan",
                value = nickname ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.STUDENT_IDENTITY,
                placeholder = "Masukkan nama panggilan"
            )
        )
        fields.add(
            EditProfileField(
                id = "nisn",
                label = "NISN",
                value = profile.nisn ?: "-",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.STUDENT_IDENTITY,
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
                section = FieldSection.STUDENT_IDENTITY,
                placeholder = "Nomor Induk Peserta Didik"
            )
        )
        fields.add(
            EditProfileField(
                id = "birthCertificateNumber",
                label = "No. Akta Kelahiran",
                value = profile.birthCertificateNumber ?: "",
                icon = R.drawable.ic_card_24,
                section = FieldSection.STUDENT_IDENTITY,
                placeholder = "Masukkan nomor akta kelahiran"
            )
        )
        fields.add(
            EditProfileField(
                id = "bloodType",
                label = "Golongan Darah",
                value = profile.bloodType ?: "",
                icon = R.drawable.ic_favorite_24,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.DROPDOWN,
                options = listOf("A", "B", "AB", "O"),
                optionValues = listOf("A", "B", "AB", "O"),
                placeholder = "Pilih golongan darah"
            )
        )
        fields.add(
            EditProfileField(
                id = "height",
                label = "Tinggi Badan (cm)",
                value = profile.height?.toString() ?: "",
                icon = R.drawable.ic_height_24,
                section = FieldSection.STUDENT_IDENTITY,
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
                section = FieldSection.STUDENT_IDENTITY,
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
                id = "headCircumference",
                label = "Lingkar Kepala (cm)",
                value = profile.headCircumference?.toString() ?: "",
                icon = R.drawable.ic_height_24,
                section = FieldSection.STUDENT_IDENTITY,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 52",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.toIntOrNull() == null -> "Harus berupa angka"
                        value.toInt() < 30 || value.toInt() > 70 -> "Lingkar kepala tidak valid"
                        else -> null
                    }
                }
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
                id = "familyCardNumber",
                label = "No. Kartu Keluarga",
                value = profile.familyCardNumber ?: "",
                icon = R.drawable.ic_card_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Nomor Kartu Keluarga",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        !value.all { it.isDigit() } -> "Nomor KK hanya boleh berisi angka"
                        value.length != 16 -> "Nomor KK harus 16 digit"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "nationality",
                label = "Kewarganegaraan",
                value = selectedNationality?.name ?: (profile.nationality ?: ""),
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih kewarganegaraan"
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
                id = "religion",
                label = "Agama & Kepercayaan",
                value = profile.religion ?: "-",
                icon = R.drawable.ic_church_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu", "Lainnya"),
                optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN", "OTHERS"),
                placeholder = "Pilih agama"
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
        fields.add(
            EditProfileField(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.MULTI_SELECT,
                options = listOf(
                    "Tunanetra", "Tunarungu", "Tunagrahita Ringan", "Tunagrahita Sedang",
                    "Tunadaksa Ringan", "Tunadaksa Sedang", "Tunalaras", "Gangguan Bicara",
                    "Hiperaktif", "Cerdas Istimewa", "Bakat Istimewa", "Kesulitan Belajar",
                    "Korban Napza", "Indigo", "Down Syndrome", "Autisme"
                ),
                optionValues = listOf(
                    "VISUAL_IMPAIRMENT", "HEARING_IMPAIRMENT", "MILD_INTELLECTUAL", "MODERATE_INTELLECTUAL",
                    "MILD_PHYSICAL", "MODERATE_PHYSICAL", "BEHAVIORAL", "SPEECH_IMPAIRMENT",
                    "HYPERACTIVE", "GIFTED_INTELLIGENCE", "GIFTED_TALENT", "LEARNING_DIFFICULTY",
                    "SUBSTANCE_ABUSE", "INDIGO", "DOWN_SYNDROME", "AUTISM"
                ),
                placeholder = "Pilih kebutuhan khusus"
            )
        )

        addAddressFields(fields, address, selectedAddressCountry)

        fields.add(
            EditProfileField(
                id = "hobby",
                label = "Hobi",
                value = profile.hobby ?: "",
                icon = R.drawable.ic_sports_24,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Membaca, Olahraga"
            )
        )
        fields.add(
            EditProfileField(
                id = "dream",
                label = "Cita-cita",
                value = profile.dream ?: "",
                icon = R.drawable.ic_star_24,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Menjadi Dokter"
            )
        )
        fields.add(
            EditProfileField(
                id = "languageAtHome",
                label = "Bahasa di Rumah",
                value = profile.languageAtHome ?: "",
                icon = R.drawable.ic_description_24,
                section = FieldSection.STUDENT_LIFE,
                placeholder = "Contoh: Indonesia"
            )
        )
        fields.add(
            EditProfileField(
                id = "landline",
                label = "Telepon di Rumah",
                value = profile.landline ?: "",
                icon = R.drawable.ic_phone_24,
                keyboardType = KeyboardType.Phone,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.PHONE,
                placeholder = "Contoh: 02112345678",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.length < 7 -> "Minimal 7 digit"
                        value.length > 15 -> "Maksimal 15 digit"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "residenceType",
                label = "Tempat Tinggal",
                value = profile.residenceType ?: "",
                icon = R.drawable.ic_home_24,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Bersama Orang Tua", "Wali", "Kos", "Asrama", "Panti Asuhan", "Pesantren", "Lainnya"),
                optionValues = listOf("WITH_PARENTS", "WITH_GUARDIAN", "BOARDING_HOUSE", "DORMITORY", "ORPHANAGE", "ISLAMIC_BOARDING", "OTHER"),
                placeholder = "Pilih tempat tinggal"
            )
        )
        fields.add(
            EditProfileField(
                id = "transportationMode",
                label = "Transportasi ke Sekolah",
                value = profile.transportationMode ?: "",
                icon = R.drawable.ic_directions_24,
                section = FieldSection.STUDENT_LIFE,
                fieldType = FieldType.DROPDOWN,
                options = listOf(
                    "Jalan Kaki",
                    "Angkutan Umum",
                    "Antar Jemput (Bus Sekolah)",
                    "Kereta",
                    "Ojek Online",
                    "Transportasi Tradisional",
                    "Perahu",
                    "Kuda",
                    "Sepeda",
                    "Sepeda Motor",
                    "Mobil Pribadi",
                    "Lainnya"
                ),
                optionValues = listOf(
                    "WALKING",
                    "PUBLIC_TRANSPORT",
                    "SCHOOL_BUS",
                    "TRAIN",
                    "MOTORCYCLE_TAXI",
                    "TRADITIONAL_TRANSPORT",
                    "BOAT",
                    "HORSE",
                    "BICYCLE",
                    "MOTORCYCLE",
                    "PRIVATE_CAR",
                    "OTHER"
                ),
                placeholder = "Pilih moda transportasi"
            )
        )
        fields.add(
            EditProfileField(
                id = "distance",
                label = "Jarak ke Sekolah (km)",
                value = profile.distance?.toString() ?: "",
                icon = R.drawable.ic_distance_24,
                section = FieldSection.STUDENT_LIFE,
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
                section = FieldSection.STUDENT_LIFE,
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

        // === FAMILY_INFO — Data Keluarga ===
        fields.add(
            EditProfileField(
                id = "familyStatus",
                label = "Status Keluarga",
                value = profile.familyStatus ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Orang Tua Lengkap", "Yatim Piatu", "Yatim", "Piatu"),
                optionValues = listOf("BOTH_PARENTS", "ORPHAN_BOTH", "ORPHAN_FATHER", "ORPHAN_MOTHER"),
                placeholder = "Pilih status keluarga"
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
        fields.add(
            EditProfileField(
                id = "siblings",
                label = "Jumlah Saudara Kandung",
                value = (profile.siblings ?: profile.numberOfSiblings)?.toString() ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 2"
            )
        )
        fields.add(
            EditProfileField(
                id = "stepSiblings",
                label = "Jumlah Saudara Tiri",
                value = profile.stepSiblings?.toString() ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 0"
            )
        )
        fields.add(
            EditProfileField(
                id = "adoptedSiblings",
                label = "Jumlah Saudara Angkat",
                value = profile.adoptedSiblings?.toString() ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.FAMILY_INFO,
                fieldType = FieldType.NUMBER,
                keyboardType = KeyboardType.Number,
                placeholder = "Contoh: 0"
            )
        )

        // Data Ayah
        addParentFields(fields, "father", profile.father)
        // Data Ibu
        addParentFields(fields, "mother", profile.mother)
        // Data Wali
        addGuardianFields(fields, profile.guardian)

        fields.add(
            EditProfileField(
                id = "registrationType",
                label = "Jenis Pendaftaran",
                value = profile.registrationType ?: "",
                icon = R.drawable.ic_badge_24,
                section = FieldSection.EDUCATION_HISTORY,
                isEditable = false,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Baru", "Pindahan", "Kembali"),
                optionValues = listOf("NEW", "TRANSFER", "RETURNING"),
                placeholder = "Pilih jenis pendaftaran"
            )
        )
        fields.add(
            EditProfileField(
                id = "entryDate",
                label = "Tanggal Masuk",
                value = profile.entryDate ?: "",
                icon = R.drawable.ic_calendar_24,
                section = FieldSection.EDUCATION_HISTORY,
                isEditable = false,
                fieldType = FieldType.DATE,
                placeholder = "Pilih tanggal masuk"
            )
        )
        fields.add(
            EditProfileField(
                id = "elementarySchool",
                label = "Asal SD",
                value = profile.elementarySchool ?: "",
                icon = R.drawable.ic_school_24,
                section = FieldSection.EDUCATION_HISTORY,
                placeholder = "Masukkan nama SD asal"
            )
        )
        fields.add(
            EditProfileField(
                id = "juniorHighSchool",
                label = "Asal SMP",
                value = profile.juniorHighSchool ?: "",
                icon = R.drawable.ic_school_24,
                section = FieldSection.EDUCATION_HISTORY,
                placeholder = "Masukkan nama SMP asal"
            )
        )
    }

    private fun addParentFields(
        fields: MutableList<EditProfileField>,
        prefix: String,
        parent: ParentInfo?
    ) {
        val educationOptions = listOf(
            "Tidak/Belum Sekolah", "Putus SD", "TK", "PAUD", "SD", "SMP", "SMA/SMK",
            "Paket A", "Paket B", "Paket C", "D1", "D2", "D3", "D4", "S1", "S2",
            "S2 Terapan", "S3", "S3 Terapan", "Sp1", "Sp2", "Profesi", "Informal",
            "Non Formal", "Lainnya"
        )
        val educationValues = listOf(
            "NONE", "DROPPED_OUT_ELEMENTARY", "KINDERGARTEN", "EARLY_CHILDHOOD",
            "ELEMENTARY", "JUNIOR_HIGH", "SENIOR_HIGH", "PACKAGE_A", "PACKAGE_B",
            "PACKAGE_C", "D1", "D2", "D3", "D4", "S1", "S2", "S2_APPLIED", "S3",
            "S3_APPLIED", "SP1", "SP2", "PROFESSION", "INFORMAL", "NON_FORMAL", "OTHER"
        )
        val occupationOptions = listOf(
            "Tidak Bekerja", "Nelayan", "Petani", "Peternak", "PNS/ASN",
            "Karyawan Swasta", "Pedagang Kecil", "Pedagang Besar", "Wiraswasta",
            "Pengusaha", "Buruh", "Pensiun", "TKI/TKW", "Karyawan BUMN",
            "Tidak Berlaku", "Almarhum/Almarhumah", "Lainnya"
        )
        val occupationValues = listOf(
            "UNEMPLOYED", "FISHERMAN", "FARMER", "RANCHER", "GOVERNMENT_OFFICIAL",
            "PRIVATE_EMPLOYEE", "SMALL_TRADER", "LARGE_TRADER", "SELF_EMPLOYED",
            "ENTREPRENEUR", "LABORER", "RETIRED", "MIGRANT_WORKER", "SOE_EMPLOYEE",
            "NOT_APPLICABLE", "DECEASED", "OTHER"
        )
        val specialNeedsOptions = listOf(
            "Tunanetra", "Tunarungu", "Tunagrahita Ringan", "Tunagrahita Sedang",
            "Tunadaksa Ringan", "Tunadaksa Sedang", "Tunalaras", "Gangguan Bicara",
            "Hiperaktif", "Cerdas Istimewa", "Bakat Istimewa", "Kesulitan Belajar",
            "Korban Napza", "Indigo", "Down Syndrome", "Autisme"
        )
        val specialNeedsValues = listOf(
            "VISUAL_IMPAIRMENT", "HEARING_IMPAIRMENT", "MILD_INTELLECTUAL", "MODERATE_INTELLECTUAL",
            "MILD_PHYSICAL", "MODERATE_PHYSICAL", "BEHAVIORAL", "SPEECH_IMPAIRMENT",
            "HYPERACTIVE", "GIFTED_INTELLIGENCE", "GIFTED_TALENT", "LEARNING_DIFFICULTY",
            "SUBSTANCE_ABUSE", "INDIGO", "DOWN_SYNDROME", "AUTISM"
        )

        fields.add(EditProfileField(id = "${prefix}_name", label = "Nama", value = parent?.name ?: "", icon = R.drawable.ic_person_24, section = FieldSection.FAMILY_INFO, placeholder = "Masukkan nama"))
        fields.add(EditProfileField(id = "${prefix}_nik", label = "NIK", value = parent?.nik ?: "", icon = R.drawable.ic_card_24, keyboardType = KeyboardType.Number, section = FieldSection.FAMILY_INFO, fieldType = FieldType.NIK, placeholder = "Nomor Induk Kependudukan", validator = ::validateNik))
        fields.add(EditProfileField(id = "${prefix}_birthDate", label = "Tanggal Lahir", value = parent?.birthDate ?: "", icon = R.drawable.ic_calendar_24, section = FieldSection.FAMILY_INFO, fieldType = FieldType.DATE, placeholder = "Pilih tanggal lahir"))
        fields.add(EditProfileField(id = "${prefix}_birthPlace", label = "Tempat Lahir", value = parent?.birthPlace ?: "", icon = R.drawable.ic_location_24, section = FieldSection.FAMILY_INFO, placeholder = "Masukkan tempat lahir"))
        fields.add(EditProfileField(id = "${prefix}_education", label = "Pendidikan", value = parent?.education ?: "", icon = R.drawable.ic_school_24, section = FieldSection.FAMILY_INFO, fieldType = FieldType.DROPDOWN, options = educationOptions, optionValues = educationValues, placeholder = "Pilih pendidikan"))
        fields.add(EditProfileField(id = "${prefix}_phone", label = "No. Telepon", value = parent?.phone ?: "", icon = R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.FAMILY_INFO, fieldType = FieldType.PHONE, placeholder = "Contoh: 08123456789", validator = { v -> if (v.isBlank() || v.length in 7..15) null else "7–15 digit" }))
        fields.add(EditProfileField(id = "${prefix}_occupation", label = "Pekerjaan", value = parent?.occupation ?: "", icon = R.drawable.ic_work_24, section = FieldSection.FAMILY_INFO, fieldType = FieldType.DROPDOWN, options = occupationOptions, optionValues = occupationValues, placeholder = "Pilih pekerjaan"))
        val incomeOptions = listOf("Tidak ada", "Di bawah Rp500.000", "Rp500.000 – Rp1.000.000", "Rp1.000.000 – Rp2.000.000", "Rp2.000.000 – Rp5.000.000", "Rp5.000.000 – Rp20.000.000", "Di atas Rp20.000.000")
        val incomeValues = listOf("NO_INCOME", "BELOW_500K", "RANGE_500K_1M", "RANGE_1M_2M", "RANGE_2M_5M", "RANGE_5M_20M", "ABOVE_20M")
        fields.add(EditProfileField(id = "${prefix}_income", label = "Penghasilan", value = parent?.income ?: "", icon = R.drawable.ic_money_24, section = FieldSection.FAMILY_INFO, fieldType = FieldType.DROPDOWN, options = incomeOptions, optionValues = incomeValues, placeholder = "Pilih penghasilan"))
        fields.add(EditProfileField(id = "${prefix}_specialNeeds", label = "Kebutuhan Khusus", value = parent?.specialNeeds?.joinToString(",") ?: "", icon = R.drawable.ic_person_24, section = FieldSection.FAMILY_INFO, fieldType = FieldType.MULTI_SELECT, options = specialNeedsOptions, optionValues = specialNeedsValues, placeholder = "Pilih kebutuhan khusus"))
    }

    private fun addGuardianFields(
        fields: MutableList<EditProfileField>,
        guardian: GuardianInfo?
    ) {
        addParentFields(fields, "guardian", guardian?.let {
            ParentInfo(
                name = it.name, nik = it.nik, birthPlace = it.birthPlace,
                birthDate = it.birthDate, education = it.education,
                occupation = it.occupation, income = it.income,
                phone = it.phone, specialNeeds = it.specialNeeds
            )
        })
    }

    private fun buildTeacherFields(
        fields: MutableList<EditProfileField>,
        profile: UserProfile.Teacher,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null
    ) {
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
                id = "nip",
                label = "NIP",
                value = profile.nip ?: "",
                icon = R.drawable.ic_badge_24,
                isEditable = false,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nomor Induk Pegawai"
            )
        )
        fields.add(
            EditProfileField(
                id = "npwp",
                label = "NPWP",
                value = profile.taxNumber ?: "",
                icon = R.drawable.ic_card_24,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nomor Pokok Wajib Pajak",
                validator = { value ->
                    val digitsOnly = value.filter { it.isDigit() }
                    when {
                        value.isBlank() -> null
                        digitsOnly.length !in 15..16 -> "NPWP harus 15 atau 16 digit"
                        else -> null
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "nuptk",
                label = "NUPTK",
                value = profile.nuptk ?: "",
                icon = R.drawable.ic_badge_24,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.NUMBER,
                placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan",
                validator = { value ->
                    when {
                        value.isBlank() -> null
                        value.length != 16 -> "NUPTK harus 16 digit"
                        else -> null
                    }
                }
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
                id = "birthPlace",
                label = "Tempat Lahir",
                value = profile.birthPlace ?: "",
                icon = R.drawable.ic_location_24,
                section = FieldSection.PERSONAL_INFO,
                placeholder = "Masukkan tempat lahir"
            )
        )
        fields.add(
            EditProfileField(
                id = "nationality",
                label = "Kewarganegaraan",
                value = selectedNationality?.name ?: (profile.nationality ?: ""),
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih kewarganegaraan"
            )
        )
        fields.add(
            EditProfileField(
                id = "taxName",
                label = "Nama Wajib Pajak",
                value = profile.taxName ?: "",
                icon = R.drawable.ic_card_24,
                section = FieldSection.EMPLOYMENT,
                placeholder = "Nama sesuai NPWP"
            )
        )
        fields.add(
            EditProfileField(
                id = "maritalStatus",
                label = "Status Pernikahan",
                value = profile.maritalStatus ?: "",
                icon = R.drawable.ic_family_24,
                section = FieldSection.MARITAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf("Belum Menikah", "Menikah", "Cerai Hidup", "Cerai Mati"),
                optionValues = listOf("SINGLE", "MARRIED", "DIVORCED", "WIDOWED"),
                placeholder = "Pilih status pernikahan"
            )
        )
        fields.add(
            EditProfileField(
                id = "spouseName",
                label = "Nama Pasangan",
                value = profile.spouseName ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.MARITAL_INFO,
                placeholder = "Masukkan nama pasangan"
            )
        )
        fields.add(
            EditProfileField(
                id = "spouseNip",
                label = "NIP Pasangan",
                value = profile.spouseNip ?: "",
                icon = R.drawable.ic_badge_24,
                section = FieldSection.MARITAL_INFO,
                placeholder = "Masukkan NIP pasangan"
            )
        )
        fields.add(
            EditProfileField(
                id = "spouseOccupation",
                label = "Pekerjaan Pasangan",
                value = profile.spouseOccupation ?: "",
                icon = R.drawable.ic_work_24,
                section = FieldSection.MARITAL_INFO,
                fieldType = FieldType.DROPDOWN,
                options = listOf(
                    "Tidak Bekerja", "Nelayan", "Petani", "Peternak", "PNS/ASN",
                    "Karyawan Swasta", "Pedagang Kecil", "Pedagang Besar", "Wiraswasta",
                    "Pengusaha", "Buruh", "Pensiun", "TKI/TKW", "Karyawan BUMN",
                    "Tidak Berlaku", "Almarhum/Almarhumah", "Lainnya"
                ),
                optionValues = listOf(
                    "UNEMPLOYED", "FISHERMAN", "FARMER", "RANCHER", "GOVERNMENT_OFFICIAL",
                    "PRIVATE_EMPLOYEE", "SMALL_TRADER", "LARGE_TRADER", "SELF_EMPLOYED",
                    "ENTREPRENEUR", "LABORER", "RETIRED", "MIGRANT_WORKER", "SOE_EMPLOYEE",
                    "NOT_APPLICABLE", "DECEASED", "OTHER"
                ),
                placeholder = "Pilih pekerjaan pasangan"
            )
        )
        fields.add(
            EditProfileField(
                id = "employmentStatus",
                label = "Status Kepegawaian",
                value = profile.employmentStatus ?: "",
                icon = R.drawable.ic_verified_24,
                section = FieldSection.EMPLOYMENT,
                fieldType = FieldType.DROPDOWN,
                options = listOf(
                    "PNS", "PNS Dipekerjakan", "PNS Depag", "GTY/PTY",
                    "Honor Provinsi", "Honor Kabupaten/Kota", "Honor Sekolah (Guru)",
                    "Honor Sekolah (Staf)", "CPNS", "PPPK", "PPNPN",
                    "Guru Pengganti", "Tenaga Asing Kontrak", "Dewan Direksi",
                    "Direktur Utama", "Direktur", "Manajer", "Administrasi/Gudang",
                    "Teknisi", "Kepala Divisi", "Supervisor", "Kepala Bengkel",
                    "Sekretaris", "Bendahara", "Marketing", "Karyawan",
                    "Pemilik", "Keuangan", "Produksi"
                ),
                optionValues = listOf(
                    "PNS", "PNS_SECONDED", "PNS_DEPAG", "GTY_PTY",
                    "PROVINCIAL_HONOR", "DISTRICT_HONOR", "SCHOOL_TEACHER_HONOR",
                    "SCHOOL_STAFF_HONOR", "CPNS", "PPPK", "PPNPN",
                    "SUBSTITUTE_TEACHER", "FOREIGN_WORKER_CONTRACT", "BOARD_OF_DIRECTORS",
                    "PRESIDENT_DIRECTOR", "DIRECTOR", "MANAGER", "ADMINISTRATION_WAREHOUSE",
                    "TECHNICIAN", "DIVISION_HEAD", "SUPERVISOR", "WORKSHOP_HEAD",
                    "SECRETARY", "TREASURER", "MARKETING", "EMPLOYEE",
                    "OWNER", "FINANCE", "PRODUCTION"
                ),
                placeholder = "Pilih status kepegawaian"
            )
        )

        fields.add(
            EditProfileField(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.MULTI_SELECT,
                options = listOf(
                    "Tunanetra", "Tunarungu", "Tunagrahita Ringan", "Tunagrahita Sedang",
                    "Tunadaksa Ringan", "Tunadaksa Sedang", "Tunalaras", "Gangguan Bicara",
                    "Hiperaktif", "Cerdas Istimewa", "Bakat Istimewa", "Kesulitan Belajar",
                    "Korban Napza", "Indigo", "Down Syndrome", "Autisme"
                ),
                optionValues = listOf(
                    "VISUAL_IMPAIRMENT", "HEARING_IMPAIRMENT", "MILD_INTELLECTUAL", "MODERATE_INTELLECTUAL",
                    "MILD_PHYSICAL", "MODERATE_PHYSICAL", "BEHAVIORAL", "SPEECH_IMPAIRMENT",
                    "HYPERACTIVE", "GIFTED_INTELLIGENCE", "GIFTED_TALENT", "LEARNING_DIFFICULTY",
                    "SUBSTANCE_ABUSE", "INDIGO", "DOWN_SYNDROME", "AUTISM"
                ),
                placeholder = "Pilih kebutuhan khusus"
            )
        )

        addAddressFields(fields, address, selectedAddressCountry)
    }

    private fun buildStaffFields(
        fields: MutableList<EditProfileField>,
        profile: UserProfile.Staff,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null
    ) {
        fields.add(EditProfileField("nik", "NIK", profile.nik ?: "", R.drawable.ic_card_24, isEditable = false, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.NIK))
        fields.add(EditProfileField("nip", "NIP", profile.nip ?: "", R.drawable.ic_badge_24, isEditable = false, section = FieldSection.EMPLOYMENT, placeholder = "Nomor Induk Pegawai"))
        fields.add(EditProfileField("npwp", "NPWP", profile.taxNumber ?: "", R.drawable.ic_card_24, section = FieldSection.EMPLOYMENT, placeholder = "Nomor Pokok Wajib Pajak", validator = { value ->
            val digitsOnly = value.filter { it.isDigit() }
            when {
                value.isBlank() -> null
                digitsOnly.length !in 15..16 -> "NPWP harus 15 atau 16 digit"
                else -> null
            }
        }))
        fields.add(EditProfileField("nuptk", "NUPTK", profile.nuptk ?: "", R.drawable.ic_badge_24, section = FieldSection.EMPLOYMENT, fieldType = FieldType.NUMBER, placeholder = "Nomor Unik Pendidik dan Tenaga Kependidikan", validator = { value ->
            when {
                value.isBlank() -> null
                value.length != 16 -> "NUPTK harus 16 digit"
                else -> null
            }
        }))
        fields.add(EditProfileField("gender", "Jenis Kelamin", profile.gender ?: "", R.drawable.ic_person_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Laki-laki", "Perempuan"), optionValues = listOf("MALE", "FEMALE")))
        fields.add(EditProfileField("birthDate", "Tanggal Lahir", profile.birthDate ?: "", R.drawable.ic_calendar_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DATE))
        fields.add(EditProfileField("religion", "Agama", profile.religion ?: "", R.drawable.ic_church_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu"), optionValues = listOf("ISLAM", "CHRISTIAN", "CATHOLIC", "HINDU", "BUDDHIST", "CONFUCIAN")))
        fields.add(EditProfileField("phone", "No. Telepon", profile.phone ?: "", R.drawable.ic_phone_24, keyboardType = KeyboardType.Phone, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.PHONE, validator = { if (it.length in 10..15 || it.isBlank()) null else "Minimal 10 digit" }))
        fields.add(EditProfileField("birthPlace", "Tempat Lahir", profile.birthPlace ?: "", R.drawable.ic_location_24, section = FieldSection.PERSONAL_INFO, placeholder = "Masukkan tempat lahir"))
        fields.add(EditProfileField("nationality", "Kewarganegaraan", selectedNationality?.name ?: (profile.nationality ?: ""), R.drawable.ic_person_24, section = FieldSection.PERSONAL_INFO, fieldType = FieldType.COUNTRY_PICKER, placeholder = "Pilih kewarganegaraan"))
        fields.add(EditProfileField("taxName", "Nama Wajib Pajak", profile.taxName ?: "", R.drawable.ic_card_24, section = FieldSection.EMPLOYMENT, placeholder = "Nama sesuai NPWP"))

        fields.add(EditProfileField("maritalStatus", "Status Pernikahan", profile.maritalStatus ?: "", R.drawable.ic_family_24, section = FieldSection.MARITAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf("Belum Menikah", "Menikah", "Cerai Hidup", "Cerai Mati"), optionValues = listOf("SINGLE", "MARRIED", "DIVORCED", "WIDOWED"), placeholder = "Pilih status pernikahan"))
        fields.add(EditProfileField("spouseName", "Nama Pasangan", profile.spouseName ?: "", R.drawable.ic_person_24, section = FieldSection.MARITAL_INFO, placeholder = "Masukkan nama pasangan"))
        fields.add(EditProfileField("spouseNip", "NIP Pasangan", profile.spouseNip ?: "", R.drawable.ic_badge_24, section = FieldSection.MARITAL_INFO, placeholder = "Masukkan NIP pasangan"))
        fields.add(EditProfileField("spouseOccupation", "Pekerjaan Pasangan", profile.spouseOccupation ?: "", R.drawable.ic_work_24, section = FieldSection.MARITAL_INFO, fieldType = FieldType.DROPDOWN, options = listOf(
            "Tidak Bekerja", "Nelayan", "Petani", "Peternak", "PNS/ASN",
            "Karyawan Swasta", "Pedagang Kecil", "Pedagang Besar", "Wiraswasta",
            "Pengusaha", "Buruh", "Pensiun", "TKI/TKW", "Karyawan BUMN",
            "Tidak Berlaku", "Almarhum/Almarhumah", "Lainnya"
        ), optionValues = listOf(
            "UNEMPLOYED", "FISHERMAN", "FARMER", "RANCHER", "GOVERNMENT_OFFICIAL",
            "PRIVATE_EMPLOYEE", "SMALL_TRADER", "LARGE_TRADER", "SELF_EMPLOYED",
            "ENTREPRENEUR", "LABORER", "RETIRED", "MIGRANT_WORKER", "SOE_EMPLOYEE",
            "NOT_APPLICABLE", "DECEASED", "OTHER"
        ), placeholder = "Pilih pekerjaan pasangan"))

        fields.add(EditProfileField(
            id = "employmentStatus",
            label = "Status Kepegawaian",
            value = profile.employmentStatus ?: "",
            icon = R.drawable.ic_verified_24,
            section = FieldSection.EMPLOYMENT,
            fieldType = FieldType.DROPDOWN,
            options = listOf(
                "PNS", "PNS Dipekerjakan", "PNS Depag", "GTY/PTY",
                "Honor Provinsi", "Honor Kabupaten/Kota", "Honor Sekolah (Guru)",
                "Honor Sekolah (Staf)", "CPNS", "PPPK", "PPNPN",
                "Guru Pengganti", "Tenaga Asing Kontrak", "Dewan Direksi",
                "Direktur Utama", "Direktur", "Manajer", "Administrasi/Gudang",
                "Teknisi", "Kepala Divisi", "Supervisor", "Kepala Bengkel",
                "Sekretaris", "Bendahara", "Marketing", "Karyawan",
                "Pemilik", "Keuangan", "Produksi"
            ),
            optionValues = listOf(
                "PNS", "PNS_SECONDED", "PNS_DEPAG", "GTY_PTY",
                "PROVINCIAL_HONOR", "DISTRICT_HONOR", "SCHOOL_TEACHER_HONOR",
                "SCHOOL_STAFF_HONOR", "CPNS", "PPPK", "PPNPN",
                "SUBSTITUTE_TEACHER", "FOREIGN_WORKER_CONTRACT", "BOARD_OF_DIRECTORS",
                "PRESIDENT_DIRECTOR", "DIRECTOR", "MANAGER", "ADMINISTRATION_WAREHOUSE",
                "TECHNICIAN", "DIVISION_HEAD", "SUPERVISOR", "WORKSHOP_HEAD",
                "SECRETARY", "TREASURER", "MARKETING", "EMPLOYEE",
                "OWNER", "FINANCE", "PRODUCTION"
            ),
            placeholder = "Pilih status kepegawaian"
        ))
        fields.add(
            EditProfileField(
                id = "specialNeeds",
                label = "Kebutuhan Khusus",
                value = profile.specialNeeds?.joinToString(",") ?: "",
                icon = R.drawable.ic_person_24,
                section = FieldSection.PERSONAL_INFO,
                fieldType = FieldType.MULTI_SELECT,
                options = listOf(
                    "Tunanetra", "Tunarungu", "Tunagrahita Ringan", "Tunagrahita Sedang",
                    "Tunadaksa Ringan", "Tunadaksa Sedang", "Tunalaras", "Gangguan Bicara",
                    "Hiperaktif", "Cerdas Istimewa", "Bakat Istimewa", "Kesulitan Belajar",
                    "Korban Napza", "Indigo", "Down Syndrome", "Autisme"
                ),
                optionValues = listOf(
                    "VISUAL_IMPAIRMENT", "HEARING_IMPAIRMENT", "MILD_INTELLECTUAL", "MODERATE_INTELLECTUAL",
                    "MILD_PHYSICAL", "MODERATE_PHYSICAL", "BEHAVIORAL", "SPEECH_IMPAIRMENT",
                    "HYPERACTIVE", "GIFTED_INTELLIGENCE", "GIFTED_TALENT", "LEARNING_DIFFICULTY",
                    "SUBSTANCE_ABUSE", "INDIGO", "DOWN_SYNDROME", "AUTISM"
                ),
                placeholder = "Pilih kebutuhan khusus"
            )
        )
        addAddressFields(fields, address, selectedAddressCountry)
    }

    private fun addAddressFields(fields: MutableList<EditProfileField>, address: UserAddress?, selectedAddressCountry: LocationItem?) {
        val provinceEnabled = true
        val regencyEnabled = address?.province != null
        val districtEnabled = address?.regency != null
        val villageEnabled = address?.district != null
        val currentStreet = getFieldValue(_uiState.value.profileFields, "address_street") ?: (address?.street ?: "")
        val currentRt = getFieldValue(_uiState.value.profileFields, "address_rt") ?: (address?.rt ?: "")
        val currentRw = getFieldValue(_uiState.value.profileFields, "address_rw") ?: (address?.rw ?: "")
        val currentCountry = selectedAddressCountry?.name
            ?: getFieldValue(_uiState.value.profileFields, "address_country")
            ?: (address?.country?.name ?: "")
        val currentPostalCode = getFieldValue(_uiState.value.profileFields, "address_postal_code") ?: (address?.postalCode ?: "")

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
        fields.add(
            EditProfileField(
                id = "address_street",
                label = "Jalan",
                value = currentStreet,
                icon = R.drawable.ic_home_24,
                section = FieldSection.ADDRESS,
                placeholder = "Masukkan nama jalan",
                validator = { null }
            )
        )
        fields.add(
            EditProfileField(
                id = "address_rt",
                label = "RT",
                value = currentRt,
                icon = R.drawable.ic_home_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan RT",
                validator = {
                    when {
                        it.isBlank() -> null
                        it.all(Char::isDigit) -> null
                        else -> "RT hanya boleh angka"
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "address_rw",
                label = "RW",
                value = currentRw,
                icon = R.drawable.ic_home_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan RW",
                validator = {
                    when {
                        it.isBlank() -> null
                        it.all(Char::isDigit) -> null
                        else -> "RW hanya boleh angka"
                    }
                }
            )
        )
        fields.add(
            EditProfileField(
                id = "address_country",
                label = "Negara",
                value = currentCountry,
                icon = R.drawable.ic_location_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.COUNTRY_PICKER,
                placeholder = "Pilih negara",
                validator = { null }
            )
        )
        fields.add(
            EditProfileField(
                id = "address_postal_code",
                label = "Kode Pos",
                value = currentPostalCode,
                icon = R.drawable.ic_card_24,
                section = FieldSection.ADDRESS,
                fieldType = FieldType.NUMBER,
                placeholder = "Masukkan kode pos",
                validator = {
                    when {
                        it.isBlank() -> null
                        it.all(Char::isDigit) -> null
                        else -> "Kode pos hanya boleh angka"
                    }
                }
            )
        )
    }

    /**
     * Maps a backend validation error's dot-path (e.g. `profile.father.nik`,
     * `profile.address.postalCode`, `profile.taxNumber`) onto this screen's `EditProfileField.id`
     * so the offending input can be opened/highlighted directly. Best-effort: covers the known
     * naming conventions (father_/mother_/guardian_ prefixes, address_ prefix, the taxNumber→npwp
     * id mismatch) and falls back to the last path segment, which matches most top-level fields.
     */
    private fun mapServerFieldToUiFieldId(dotPath: String): String? {
        val segments = dotPath.removePrefix("profile.").removePrefix("user.").split(".")
        val leaf = segments.lastOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val root = segments.first()
        return when {
            segments.size >= 2 && root in setOf("father", "mother", "guardian") -> "${root}_$leaf"
            root == "address" && leaf == "postalCode" -> "address_postal_code"
            segments.size >= 2 && root == "address" -> "address_$leaf"
            leaf == "taxNumber" -> "npwp"
            else -> leaf
        }
    }

    private fun getFieldValue(fields: List<EditProfileField>, fieldId: String): String? {
        return fields.find { it.id == fieldId }?.value?.takeIf { it.isNotBlank() && it != "-" }
    }

    /**
     * Indonesian NIK structure check beyond "16 digits": the birthdate embedded at digits 7-10
     * (DD, +40 offset for female) must be a real day/month. The backend enforces this too, so a
     * fake-looking NIK (e.g. all-zero birthdate) must be caught here before the PATCH, not after.
     */
    private fun validateNik(value: String): String? {
        if (value.isBlank()) return null
        if (!value.all { it.isDigit() }) return "NIK hanya boleh berisi angka"
        if (value.length != 16) return "NIK harus 16 digit"
        val day = value.substring(6, 8).toInt().let { if (it > 40) it - 40 else it }
        val month = value.substring(8, 10).toInt()
        if (day !in 1..31) return "Tanggal lahir pada NIK tidak valid"
        if (month !in 1..12) return "Bulan lahir pada NIK tidak valid"
        return null
    }

    private fun mergeWithCurrentEdits(
        newFields: List<EditProfileField>,
        currentFields: List<EditProfileField>
    ): List<EditProfileField> {
        if (currentFields.isEmpty()) return newFields
        val currentMap = currentFields.associateBy { it.id }
        return newFields.map { newField ->
            val current = currentMap[newField.id] ?: return@map newField
            when (newField.fieldType) {
                FieldType.LOCATION_PICKER, FieldType.COUNTRY_PICKER -> newField
                else -> newField.copy(value = current.value)
            }
        }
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
        val nationalityCode = _uiState.value.selectedNationality?.code
            ?: getFieldValue(fields, "nationality")
        val updateUserInfo = UpdateUserInfo(
            secondaryEmail = getFieldValue(fields, "secondaryEmail"),
            image = _uiState.value.currentUser?.user?.image
        )

        val updateAddress = buildAddressFromState(fields)

        val updateProfile: UpdateUserProfile? = when (userType) {
            UserType.STUDENT -> UpdateUserProfile.Student(
                nickname = getFieldValue(fields, "nickname"),
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                birthPlace = getFieldValue(fields, "birthPlace"),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),
                bloodType = getFieldValue(fields, "bloodType"),
                birthCertificateNumber = getFieldValue(fields, "birthCertificateNumber"),
                familyCardNumber = getFieldValue(fields, "familyCardNumber"),
                specialNeeds = getFieldValue(fields, "specialNeeds")
                    ?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null },
                height = getFieldValue(fields, "height")?.toIntOrNull(),
                weight = getFieldValue(fields, "weight")?.toIntOrNull(),
                headCircumference = getFieldValue(fields, "headCircumference")?.toIntOrNull(),
                residenceType = getFieldValue(fields, "residenceType"),
                transportationMode = getFieldValue(fields, "transportationMode"),
                distance = getFieldValue(fields, "distance")?.toIntOrNull(),
                travelTime = getFieldValue(fields, "travelTime")?.toIntOrNull(),
                hobby = getFieldValue(fields, "hobby"),
                dream = getFieldValue(fields, "dream"),
                landline = cleanPhoneNumber(getFieldValue(fields, "landline")),
                languageAtHome = getFieldValue(fields, "languageAtHome"),
                siblings = getFieldValue(fields, "siblings")?.toIntOrNull(),
                numberOfSiblings = getFieldValue(fields, "siblings")?.toIntOrNull(),
                stepSiblings = getFieldValue(fields, "stepSiblings")?.toIntOrNull(),
                adoptedSiblings = getFieldValue(fields, "adoptedSiblings")?.toIntOrNull(),
                birthOrder = getFieldValue(fields, "birthOrder")?.toIntOrNull(),
                nationality = nationalityCode,
                elementarySchool = getFieldValue(fields, "elementarySchool"),
                juniorHighSchool = getFieldValue(fields, "juniorHighSchool"),
                familyStatus = getFieldValue(fields, "familyStatus"),
                father = buildParentInfo(fields, "father"),
                mother = buildParentInfo(fields, "mother"),
                guardian = if (_uiState.value.isGuardianEnabled) buildGuardianInfo(fields) else null,
                address = updateAddress
            )
            UserType.TEACHER -> UpdateUserProfile.Teacher(
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                landline = cleanPhoneNumber(getFieldValue(fields, "landline")),
                birthPlace = getFieldValue(fields, "birthPlace"),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),
                nip = getFieldValue(fields, "nip"),
                nuptk = getFieldValue(fields, "nuptk"),
                taxNumber = getFieldValue(fields, "npwp"),
                taxName = getFieldValue(fields, "taxName"),
                employmentStatus = getFieldValue(fields, "employmentStatus"),
                maritalStatus = getFieldValue(fields, "maritalStatus"),
                spouseName = getFieldValue(fields, "spouseName"),
                spouseNip = getFieldValue(fields, "spouseNip"),
                spouseOccupation = getFieldValue(fields, "spouseOccupation"),
                nationality = nationalityCode,
                specialNeeds = getFieldValue(fields, "specialNeeds")
                    ?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null },
                address = updateAddress
            )
            UserType.STAFF -> UpdateUserProfile.Staff(
                phone = cleanPhoneNumber(getFieldValue(fields, "phone")),
                landline = cleanPhoneNumber(getFieldValue(fields, "landline")),
                birthPlace = getFieldValue(fields, "birthPlace"),
                birthDate = getFieldValue(fields, "birthDate"),
                gender = getFieldValue(fields, "gender"),
                religion = getFieldValue(fields, "religion"),

                nip = getFieldValue(fields, "nip"),
                nuptk = getFieldValue(fields, "nuptk"),
                taxNumber = getFieldValue(fields, "npwp"),
                taxName = getFieldValue(fields, "taxName"),
                employmentStatus = getFieldValue(fields, "employmentStatus"),
                maritalStatus = getFieldValue(fields, "maritalStatus"),
                spouseName = getFieldValue(fields, "spouseName"),
                spouseNip = getFieldValue(fields, "spouseNip"),
                spouseOccupation = getFieldValue(fields, "spouseOccupation"),
                nationality = nationalityCode,
                specialNeeds = getFieldValue(fields, "specialNeeds")
                    ?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null },
                address = updateAddress
            )
            UserType.GENERAL -> UpdateUserProfile.General
        }

        return UpdateCurrentUserRequest(
            type = userType,
            user = updateUserInfo,
            profile = updateProfile
        )
    }

    private fun buildParentInfo(fields: List<EditProfileField>, prefix: String): UpdateParentInfo? {
        val name = getFieldValue(fields, "${prefix}_name")
        val nik = getFieldValue(fields, "${prefix}_nik")
        val birthPlace = getFieldValue(fields, "${prefix}_birthPlace")
        val birthDate = getFieldValue(fields, "${prefix}_birthDate")
        val education = getFieldValue(fields, "${prefix}_education")
        val occupation = getFieldValue(fields, "${prefix}_occupation")
        val income = getFieldValue(fields, "${prefix}_income")
        val phone = cleanPhoneNumber(getFieldValue(fields, "${prefix}_phone"))
        val specialNeeds = getFieldValue(fields, "${prefix}_specialNeeds")
            ?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null }
        if (listOf(name, nik, birthPlace, birthDate, education, occupation, income, phone).all { it == null } && specialNeeds == null) return null
        return UpdateParentInfo(
            name = name, nik = nik, birthPlace = birthPlace, birthDate = birthDate,
            education = education, occupation = occupation, income = income,
            phone = phone, specialNeeds = specialNeeds
        )
    }

    private fun buildGuardianInfo(fields: List<EditProfileField>): UpdateGuardianInfo? {
        val name = getFieldValue(fields, "guardian_name")
        val nik = getFieldValue(fields, "guardian_nik")
        val birthPlace = getFieldValue(fields, "guardian_birthPlace")
        val birthDate = getFieldValue(fields, "guardian_birthDate")
        val education = getFieldValue(fields, "guardian_education")
        val occupation = getFieldValue(fields, "guardian_occupation")
        val income = getFieldValue(fields, "guardian_income")
        val phone = cleanPhoneNumber(getFieldValue(fields, "guardian_phone"))
        val specialNeeds = getFieldValue(fields, "guardian_specialNeeds")
            ?.split(",")?.filter { it.isNotBlank() }?.ifEmpty { null }
        if (listOf(name, nik, birthPlace, birthDate, education, occupation, income, phone).all { it == null } && specialNeeds == null) return null
        return UpdateGuardianInfo(
            name = name, nik = nik, birthPlace = birthPlace, birthDate = birthDate,
            education = education, occupation = occupation, income = income,
            phone = phone, specialNeeds = specialNeeds
        )
    }

    private fun buildAddressFromState(fields: List<EditProfileField>): UpdateUserAddress? {
        val address = _uiState.value.selectedAddress
        val street = getFieldValue(fields, "address_street")
        val rt = getFieldValue(fields, "address_rt")
        val rw = getFieldValue(fields, "address_rw")
        val country = _uiState.value.selectedAddressCountry ?: address?.country
        val postalCode = getFieldValue(fields, "address_postal_code")
        if (address == null && street == null && rt == null && rw == null && country == null && postalCode == null) return null
        return UpdateUserAddress(
            street = street,
            rt = rt,
            rw = rw,
            village = address?.village,
            district = address?.district,
            city = address?.regency,
            province = address?.province,
            country = country,
            postalCode = postalCode
        )
    }
}
