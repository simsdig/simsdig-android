package com.android.feature.directory.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.core.common.Resource
import com.android.core.common.access.AccessCatalog
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.ProfileFieldBuilder
import com.android.core.common.user.editor.ProfileFieldPolicy
import com.android.core.common.user.editor.parseDisplayToIso
import com.android.core.common.user.editor.parseIsoToDisplay
import com.android.core.common.user.editor.profileFieldIdForServerPath
import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryAccount
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import com.android.feature.directory.domain.usecase.UpdateDirectoryPersonUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The admin edit form.
 *
 * It is the self-service editor's engine under a different policy and pointed at a different
 * endpoint: [ProfileFieldBuilder] builds the same field list, `:core:designsystem` renders the same
 * sheets and pickers, and what this class adds is the two things only an admin form needs — the
 * baseline that makes a save a *partial* one, and the `manage:all` check that decides whether the
 * KPS/KIP/PIP group is an input or a read-out.
 */
class DirectoryEditViewModel(
    private val getPersonDetail: GetDirectoryPersonDetailUseCase,
    private val updatePerson: UpdateDirectoryPersonUseCase,
    private val sessionRepository: SessionRepository,
    private val getProvinces: GetProvincesUseCase,
    private val getRegencies: GetRegenciesUseCase,
    private val getDistricts: GetDistrictsUseCase,
    private val getVillages: GetVillagesUseCase,
    private val getCountries: GetCountriesUseCase,
    private val changes: DirectoryChangeSignal,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DirectoryEditUiState())
    val uiState = _uiState.asStateFlow()

    private val _effect = Channel<DirectoryEditEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    private var args: Args? = null
    private var loadJob: Job? = null

    fun load(kind: DirectoryKind, profileId: String, userId: String) {
        val next = Args(kind, profileId, userId)
        if (args == next && _uiState.value.detail != null) return
        args = next
        _uiState.update { it.copy(kind = kind) }
        fetch()
        ensureCountriesLoaded()
    }

    fun retry() {
        fetch()
        ensureCountriesLoaded()
    }

    // === Field editing ===

    fun selectField(fieldId: String) {
        val field = _uiState.value.fields.firstOrNull { it.id == fieldId } ?: return
        if (!field.isEditable) return

        val level = field.locationLevel
        if (field.fieldType == FieldType.LOCATION_PICKER && level != null) {
            openLocationPicker(level)
            return
        }
        if (field.fieldType == FieldType.COUNTRY_PICKER) {
            openCountryPicker(
                if (field.id == "address_country") DirectoryCountryTarget.ADDRESS_COUNTRY
                else DirectoryCountryTarget.NATIONALITY,
            )
            return
        }

        val initial = if (field.fieldType == FieldType.DATE) parseIsoToDisplay(field.value) else field.value
        _uiState.update {
            it.copy(
                activeFieldId = field.id,
                editingValue = initial,
                validationError = it.fieldErrors[field.id],
                sheetVisible = true,
            )
        }
    }

    fun updateFieldValue(value: String) {
        val field = _uiState.value.activeField ?: return
        val clean = if (field.fieldType == FieldType.PHONE) value.removePrefix("+") else value
        _uiState.update { it.copy(editingValue = clean, validationError = field.validator(clean)) }
    }

    fun saveField() {
        val field = _uiState.value.activeField ?: return
        val editing = _uiState.value.editingValue
        val error = field.validator(editing)
        if (error != null) {
            _uiState.update { it.copy(validationError = error) }
            return
        }
        val finalValue = when (field.fieldType) {
            FieldType.DATE -> parseDisplayToIso(editing)
            FieldType.PHONE -> {
                val digits = editing.filter { it.isDigit() }
                if (digits.startsWith("0")) "62" + digits.substring(1) else digits
            }
            else -> editing
        }
        applyFieldValue(field.id, finalValue)
    }

    fun clearActiveField() {
        val field = _uiState.value.activeField ?: return
        applyFieldValue(field.id, "")
    }

    fun dismissSheet() {
        _uiState.update { it.copy(sheetVisible = false, activeFieldId = null) }
    }

    fun toggleGuardian() {
        _uiState.update { state ->
            val next = state.guardianEnabled?.not() ?: return@update state
            state.copy(guardianEnabled = next).withRecomputedChanges()
        }
    }

    // === Location cascade ===

    fun openLocationPicker(level: LocationLevel) {
        _uiState.update {
            it.copy(
                locationPickerVisible = true,
                activeLocationLevel = level,
                locationQuery = "",
                locationError = null,
            )
        }
        fetchLocations(level)
    }

    fun dismissLocationPicker() {
        _uiState.update {
            it.copy(locationPickerVisible = false, activeLocationLevel = null, locationQuery = "")
        }
    }

    fun searchLocation(query: String) = _uiState.update { it.copy(locationQuery = query) }

    fun retryLocationLoad(level: LocationLevel) {
        _uiState.update { it.copy(locationError = null) }
        fetchLocations(level)
    }

    fun selectLocation(level: LocationLevel, item: LocationItem) {
        val base = _uiState.value.address ?: UserAddress()
        val next = when (level) {
            LocationLevel.PROVINCE -> base.copy(province = item, regency = null, district = null, village = null)
            LocationLevel.REGENCY -> base.copy(regency = item, district = null, village = null)
            LocationLevel.DISTRICT -> base.copy(district = item, village = null)
            LocationLevel.VILLAGE -> base.copy(village = item)
        }
        val nextLevel = when (level) {
            LocationLevel.PROVINCE -> LocationLevel.REGENCY
            LocationLevel.REGENCY -> LocationLevel.DISTRICT
            LocationLevel.DISTRICT -> LocationLevel.VILLAGE
            LocationLevel.VILLAGE -> null
        }
        _uiState.update { state ->
            state.copy(
                address = next,
                locationPickerVisible = nextLevel != null,
                activeLocationLevel = nextLevel,
                locationQuery = "",
                regencies = if (level == LocationLevel.PROVINCE) emptyList() else state.regencies,
                districts = if (level.ordinal <= LocationLevel.REGENCY.ordinal) emptyList() else state.districts,
                villages = if (level.ordinal <= LocationLevel.DISTRICT.ordinal) emptyList() else state.villages,
            ).rebuiltFields().withRecomputedChanges()
        }
        if (nextLevel != null) fetchLocations(nextLevel)
    }

    fun clearLocation(level: LocationLevel) {
        val current = _uiState.value.address ?: UserAddress()
        val cleared = when (level) {
            LocationLevel.PROVINCE -> current.copy(province = null, regency = null, district = null, village = null)
            LocationLevel.REGENCY -> current.copy(regency = null, district = null, village = null)
            LocationLevel.DISTRICT -> current.copy(district = null, village = null)
            LocationLevel.VILLAGE -> current.copy(village = null)
        }
        _uiState.update { state ->
            state.copy(
                address = cleared,
                locationPickerVisible = false,
                regencies = if (level == LocationLevel.PROVINCE) emptyList() else state.regencies,
                districts = if (level.ordinal <= LocationLevel.REGENCY.ordinal) emptyList() else state.districts,
                villages = if (level.ordinal <= LocationLevel.DISTRICT.ordinal) emptyList() else state.villages,
            ).rebuiltFields().withRecomputedChanges()
        }
    }

    // === Country pickers ===

    fun openCountryPicker(target: DirectoryCountryTarget) {
        _uiState.update {
            it.copy(
                countryTarget = target,
                countryPickerVisible = true,
                countryQuery = "",
                countriesError = null,
            )
        }
        ensureCountriesLoaded()
    }

    fun dismissCountryPicker() =
        _uiState.update { it.copy(countryPickerVisible = false, countryQuery = "") }

    fun searchCountry(query: String) = _uiState.update { it.copy(countryQuery = query) }

    fun retryCountriesLoad() {
        _uiState.update { it.copy(countriesError = null) }
        fetchCountries()
    }

    fun selectCountry(item: LocationItem) {
        _uiState.update { state ->
            val isAddress = state.countryTarget == DirectoryCountryTarget.ADDRESS_COUNTRY
            state.copy(
                nationality = if (isAddress) state.nationality else item,
                addressCountry = if (isAddress) item else state.addressCountry,
                address = if (isAddress) (state.address ?: UserAddress()).copy(country = item) else state.address,
                countryPickerVisible = false,
                countryQuery = "",
            ).rebuiltFields().withRecomputedChanges()
        }
    }

    // === Save ===

    fun save() {
        val state = _uiState.value
        val detail = state.detail ?: return
        val userId = args?.userId ?: return

        val factory = state.requestFactory(detail)

        val changed = factory.changedFieldIds().toSet()
        val blocking = state.fields.firstOrNull {
            it.id in changed && it.isEditable && it.validator(it.value) != null
        }
        if (blocking != null) {
            val reason = blocking.validator(blocking.value)
            _uiState.update { it.copy(fieldErrors = it.fieldErrors + (blocking.id to reason.orEmpty())) }
            _effect.trySend(
                DirectoryEditEffect.ShowToast("${blocking.label}: $reason", ToastType.WARNING),
            )
            selectField(blocking.id)
            return
        }

        if (!factory.hasChanges()) {
            // Neither a success nor a failure — nothing was sent, so neither colour would be true.
            _effect.trySend(
                DirectoryEditEffect.ShowToast("Tidak ada perubahan untuk disimpan", ToastType.INFO),
            )
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(saving = true) }
            updatePerson(userId = userId, body = factory.build()).collect { result ->
                when (result) {
                    is Resource.Loading -> Unit

                    is Resource.Success -> {
                        _uiState.update { it.copy(saving = false, fieldErrors = emptyMap()) }
                        // The list this screen was opened from is a cached page; without this it
                        // would still show the old name on the way back.
                        changes.notifyChanged()
                        _effect.trySend(
                            DirectoryEditEffect.ShowToast(
                                "Perubahan ${state.kind.title.lowercase()} berhasil disimpan",
                                ToastType.SUCCESS,
                            ),
                        )
                        _effect.trySend(DirectoryEditEffect.Saved)
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(saving = false) }
                        if (result.isUnauthorized) return@collect
                        val mapped = result.fieldErrors.mapNotNull { fieldError ->
                            profileFieldIdForServerPath(fieldError.field)?.let { it to fieldError.message }
                        }.toMap()
                        _uiState.update { it.copy(fieldErrors = mapped) }
                        _effect.trySend(
                            DirectoryEditEffect.ShowToast(
                                // Core's own message, which on a duplicate NISN/NIPD/NIK says which
                                // one clashed — worth more than a generic "gagal menyimpan".
                                result.message ?: "Gagal menyimpan perubahan",
                                ToastType.ERROR,
                            ),
                        )
                        // Land on the first rejected input rather than leaving the operator to hunt
                        // for it across nine tabs.
                        mapped.keys.firstOrNull()?.let { selectField(it) }
                    }

                    else -> Unit
                }
            }
        }
    }

    // === Internals ===

    private fun fetch() {
        val current = args ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val ability = sessionRepository.getAbilityFlow().first()
            val canManageAll = ability.canExactly(AccessCatalog.manageAll)
            getPersonDetail(
                kind = current.kind,
                profileId = current.profileId,
                userId = current.userId,
                // The account fields this form writes (`name`, `email`, `emailVerified`) only come
                // back from `GET /api/users/{id}`, and it shares `manage:user` with the PATCH — a
                // session that may write them may read them.
                withAccount = true,
            ).collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(loading = it.detail == null, error = null)
                    }

                    is Resource.Success -> {
                        val detail = result.data ?: return@collect
                        _uiState.update { it.copy(canManageAll = canManageAll).seededFrom(detail) }
                    }

                    is Resource.Error -> {
                        _uiState.update { it.copy(loading = false, error = result.message) }
                        _effect.trySend(
                            DirectoryEditEffect.ShowToast(
                                result.message ?: "Gagal memuat data pengguna",
                                ToastType.ERROR,
                            ),
                        )
                    }

                    else -> Unit
                }
            }
        }
    }

    /** First build: the field list, and the baseline every later comparison is made against. */
    private fun DirectoryEditUiState.seededFrom(detail: DirectoryUserDetail): DirectoryEditUiState {
        val address = detail.profile.address()
        val nationalityCode = detail.profile.nationality()
        val nationality = countries.matching(nationalityCode)
        val addressCountry = countries.matching(address?.country?.code) ?: address?.country
        val guardian = (detail.profile as? UserProfile.Student)?.guardian
        val builtFields = builder(canManageAll).build(
            user = detail.account.toUserInfo(),
            profile = detail.profile,
            address = address,
            selectedNationality = nationality,
            selectedAddressCountry = addressCountry,
        )
        return copy(
            loading = false,
            error = null,
            detail = detail,
            fields = builtFields,
            fieldsBySection = builtFields.groupBy { it.section },
            baseline = builtFields.associate { it.id to it.value },
            fieldErrors = emptyMap(),
            address = address,
            addressBaseline = address,
            nationality = nationality,
            nationalityBaselineCode = nationalityCode,
            addressCountry = addressCountry,
            guardianEnabled = if (detail.profile is UserProfile.Student) guardian?.name?.isNotBlank() == true else null,
            guardianBaseline = if (detail.profile is UserProfile.Student) guardian?.name?.isNotBlank() == true else null,
            hasChanges = false,
        )
    }

    private fun applyFieldValue(fieldId: String, value: String) {
        _uiState.update { state ->
            val updated = state.fields.map { if (it.id == fieldId) it.copy(value = value) else it }
            state.copy(
                fields = updated,
                fieldsBySection = updated.groupBy { it.section },
                sheetVisible = false,
                activeFieldId = null,
                fieldErrors = state.fieldErrors - fieldId,
            ).withRecomputedChanges()
        }
    }

    /**
     * Rebuilds the field list after a picker changed the address or a country, keeping whatever the
     * operator has typed elsewhere — the builder reads `currentValues` for exactly this.
     */
    private fun DirectoryEditUiState.rebuiltFields(): DirectoryEditUiState {
        val detail = detail ?: return this
        val rebuilt = builder(canManageAll).build(
            user = detail.account.toUserInfo(),
            profile = detail.profile,
            address = address,
            selectedNationality = nationality,
            selectedAddressCountry = addressCountry,
            currentValues = fields.associate { it.id to it.value },
        )
        val merged = rebuilt.map { field ->
            val existing = fields.firstOrNull { it.id == field.id } ?: return@map field
            when (field.fieldType) {
                FieldType.LOCATION_PICKER, FieldType.COUNTRY_PICKER -> field
                else -> field.copy(value = existing.value)
            }
        }
        return copy(fields = merged, fieldsBySection = merged.groupBy { it.section })
    }

    private fun DirectoryEditUiState.withRecomputedChanges(): DirectoryEditUiState {
        val detail = detail ?: return this
        return copy(hasChanges = requestFactory(detail).hasChanges())
    }

    private fun DirectoryEditUiState.requestFactory(detail: DirectoryUserDetail) =
        DirectoryEditRequestFactory(
            // The derived type from the account read wins over the route argument: the route says
            // which list was browsed, `GET /api/users/{id}` says which profile row actually exists.
            kind = detail.type ?: kind,
            fields = fields,
            baseline = baseline,
            address = address,
            addressDirty = addressDirty,
            nationality = nationality,
            nationalityBaselineCode = nationalityBaselineCode,
            addressCountry = addressCountry,
            guardianEnabled = guardianEnabled,
            guardianEnabledBaseline = guardianBaseline,
        )

    private fun fetchLocations(level: LocationLevel) {
        viewModelScope.launch {
            val address = _uiState.value.address
            val flow = when (level) {
                LocationLevel.PROVINCE -> getProvinces()
                LocationLevel.REGENCY -> getRegencies(address?.province?.code ?: return@launch)
                LocationLevel.DISTRICT -> getDistricts(address?.regency?.code ?: return@launch)
                LocationLevel.VILLAGE -> getVillages(address?.district?.code ?: return@launch)
            }
            flow.collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(loadingLocationLevel = level, locationError = null)
                    }

                    is Resource.Success -> {
                        val items = result.data.orEmpty()
                        _uiState.update { state ->
                            when (level) {
                                LocationLevel.PROVINCE -> state.copy(provinces = items, loadingLocationLevel = null)
                                LocationLevel.REGENCY -> state.copy(regencies = items, loadingLocationLevel = null)
                                LocationLevel.DISTRICT -> state.copy(districts = items, loadingLocationLevel = null)
                                LocationLevel.VILLAGE -> state.copy(villages = items, loadingLocationLevel = null)
                            }
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(loadingLocationLevel = null, locationError = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun ensureCountriesLoaded() {
        val state = _uiState.value
        if (state.countries.isNotEmpty() || state.loadingCountries) return
        fetchCountries()
    }

    private fun fetchCountries() {
        viewModelScope.launch {
            getCountries().collect { result ->
                when (result) {
                    is Resource.Loading -> _uiState.update {
                        it.copy(loadingCountries = true, countriesError = null)
                    }

                    is Resource.Success -> {
                        val countries = result.data.orEmpty()
                        _uiState.update { state ->
                            // The record's stored codes only resolve to names once this list is in,
                            // so the fallback is the *baseline code*, not the (still null) item —
                            // reading it from `state.nationality` would lose the record's country.
                            val nationality = countries.matching(state.nationality?.code)
                                ?: countries.matching(state.nationalityBaselineCode)
                                ?: state.nationality
                            val addressCountry = countries.matching(state.addressCountry?.code)
                                ?: countries.matching(state.addressBaseline?.country?.code)
                                ?: state.addressCountry
                            state.copy(
                                countries = countries,
                                loadingCountries = false,
                                nationality = nationality,
                                addressCountry = addressCountry,
                                address = state.address?.copy(country = addressCountry ?: state.address.country),
                            ).rebuiltFields()
                        }
                    }

                    is Resource.Error -> _uiState.update {
                        it.copy(loadingCountries = false, countriesError = result.message)
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun builder(canManageAll: Boolean) =
        ProfileFieldBuilder(ProfileFieldPolicy.admin(canManageAll = canManageAll))

    private fun List<LocationItem>.matching(code: String?): LocationItem? {
        val wanted = code?.takeIf { it.isNotBlank() } ?: return null
        return firstOrNull { it.code.equals(wanted, ignoreCase = true) }
    }

    private fun UserProfile.address(): UserAddress? = when (this) {
        is UserProfile.Student -> address
        is UserProfile.Teacher -> address
        is UserProfile.Staff -> address
        UserProfile.General -> null
    }

    private fun UserProfile.nationality(): String? = when (this) {
        is UserProfile.Student -> nationality
        is UserProfile.Teacher -> nationality
        is UserProfile.Staff -> nationality
        UserProfile.General -> null
    }

    /**
     * The field builder speaks `UserInfo` — the shape `GET /api/users/me` returns — and the detail
     * screen carries the same record as [DirectoryAccount]. One adapter beats a second builder.
     */
    private fun DirectoryAccount.toUserInfo() = UserInfo(
        id = id,
        name = name,
        nickname = nickname,
        email = email.orEmpty(),
        image = image,
        emailVerified = emailVerified == true,
        active = active,
        secondaryEmail = secondaryEmail,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private data class Args(val kind: DirectoryKind, val profileId: String, val userId: String)
}
