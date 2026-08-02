package com.android.feature.profile.ui.edit

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.session.SessionRepository
import com.android.core.common.Constant
import com.android.core.common.Resource
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.ProfileFieldBuilder
import com.android.core.common.user.editor.ProfileFieldPolicy
import com.android.core.common.user.editor.parseDisplayToIso
import com.android.core.common.user.editor.parseIsoToDisplay
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateGuardianInfo
import com.android.core.common.user.model.UpdateParentInfo
import com.android.core.common.user.model.UpdateUserAddress
import com.android.core.common.user.model.UpdateUserInfo
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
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

    /**
     * Field construction lives in `:core:common` so the admin editor can reuse it; this screen
     * only picks the policy — a user editing their own profile cannot touch the school-managed
     * columns.
     */
    private val fieldBuilder = ProfileFieldBuilder(ProfileFieldPolicy.SelfService)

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

        val locationLevel = field.locationLevel
        if (field.fieldType == FieldType.LOCATION_PICKER && locationLevel != null) {
            openLocationPicker(locationLevel)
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

    /**
     * Delegates to the shared builder in `:core:common`. The self-service policy keeps the
     * school-managed identity numbers (nik/nisn/nipd/nip), the account name/email and the
     * enrolment fields read-only; the admin form in `:feature:directory` passes a policy that
     * unlocks them and gets the same list back.
     *
     * The current field values ride along so a rebuild triggered by the address cascade does not
     * discard a street or postal code that has been typed but not yet saved.
     */
    private fun buildProfileFields(
        currentUser: CurrentUser,
        address: UserAddress?,
        selectedNationality: LocationItem? = null,
        selectedAddressCountry: LocationItem? = null
    ): List<EditProfileField> = fieldBuilder.build(
        user = currentUser.user,
        profile = currentUser.profile,
        address = address,
        selectedNationality = selectedNationality,
        selectedAddressCountry = selectedAddressCountry,
        currentValues = _uiState.value.profileFields.associate { it.id to it.value }
    )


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
