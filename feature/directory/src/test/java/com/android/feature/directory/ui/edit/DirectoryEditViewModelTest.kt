package com.android.feature.directory.ui.edit

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.access.Ability
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.ProfileOptions
import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
import com.android.core.common.user.location.LocationRepository
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.remote.dto.request.FatherRequest
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.directory.FakeDirectoryRepository
import com.android.feature.directory.domain.DirectoryChangeSignal
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.domain.usecase.GetDirectoryPersonDetailUseCase
import com.android.feature.directory.domain.usecase.UpdateDirectoryPersonUseCase
import com.android.feature.directory.record
import com.android.feature.directory.studentDetail
import com.android.feature.directory.studentProfile
import com.android.feature.directory.teacherDetail
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
@OptIn(ExperimentalCoroutinesApi::class)
class DirectoryEditViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDirectoryRepository()
    private val locations = FakeLocationRepository()
    private val session = mockk<SessionRepository>()
    private val changes = DirectoryChangeSignal()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- load ----

    @Test
    fun `load builds the field list and starts with nothing to save`() = runTest {
        val vm = loaded()

        val state = vm.uiState.value
        assertFalse(state.loading)
        assertNotNull(state.detail)
        assertTrue(state.fields.isNotEmpty())
        assertEquals(
            "every field is seeded from the record it was loaded with",
            state.fields.size,
            state.baseline.size,
        )
        // The one field allowed to drift from its baseline, and the reason `isDerivedField` exists:
        // the record stores a code, and the *name* only appears once the country list lands.
        assertEquals(
            listOf("nationality"),
            state.fields.filter { state.baseline[it.id] != it.value }.map { it.id },
        )
        assertEquals("ID", state.baseline["nationality"])
        assertEquals("Indonesia", state.fields.first { it.id == "nationality" }.value)

        assertFalse("resolving a code to its name is not something anyone typed", state.hasChanges)
        assertNull(state.error)
    }

    @Test
    fun `loading the same person twice does not refetch, and retry always does`() = runTest {
        val vm = loaded()

        vm.load(DirectoryKind.STUDENT, "student-1", "user-1")
        advanceUntilIdle()
        assertEquals(1, repository.detailCalls.size)

        vm.retry()
        advanceUntilIdle()
        assertEquals(2, repository.detailCalls.size)
    }

    /**
     * The account fields this form writes come back only from `GET /api/users/{id}`, and that read
     * shares `manage:user` with the PATCH — a session that may write them may read them.
     */
    @Test
    fun `the record is always read with its account block`() = runTest {
        loaded()

        assertTrue(repository.detailCalls.single().withAccount)
    }

    @Test
    fun `a failed load is an error screen and a toast`() = runTest {
        repository.detailAnswer = { Resource.Error("Data tidak ditemukan (E-140001)") }
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.load(DirectoryKind.STUDENT, "student-1", "user-1")
        advanceUntilIdle()

        assertEquals("Data tidak ditemukan (E-140001)", vm.uiState.value.error)
        assertTrue(vm.uiState.value.showError)
        val toast = effects.filterIsInstance<DirectoryEditEffect.ShowToast>().single()
        assertEquals(ToastType.ERROR, toast.type)
    }

    // ---- the edit sheet ----

    @Test
    fun `selecting a text field opens the sheet on its current value`() = runTest {
        val vm = loaded()

        vm.selectField("hobby")

        val state = vm.uiState.value
        assertTrue(state.sheetVisible)
        assertEquals("hobby", state.activeFieldId)
        assertEquals("Membaca", state.editingValue)
        assertNull(state.validationError)
    }

    @Test
    fun `a date field is edited in the form it is displayed in`() = runTest {
        val vm = loaded(detail = studentDetail(profile = studentProfile().copy(birthDate = "2008-05-17")))

        vm.selectField("birthDate")

        assertEquals("17 Mei 2008", vm.uiState.value.editingValue)
    }

    @Test
    fun `a field the policy locked cannot be opened at all`() = runTest {
        val vm = loaded()

        vm.selectField("kip")

        assertFalse(
            "Core's stripKpsKipPipFields drops the group without manage:all — an input would lie",
            vm.uiState.value.sheetVisible,
        )
    }

    @Test
    fun `manage-all unlocks the welfare group`() = runTest {
        val vm = loaded(permissions = listOf("manage:user", "manage:all"))

        vm.selectField("kip")

        assertTrue(vm.uiState.value.canManageAll)
        assertTrue(vm.uiState.value.sheetVisible)
        assertEquals("kip", vm.uiState.value.activeFieldId)
    }

    @Test
    fun `a field that does not exist is simply ignored`() = runTest {
        val vm = loaded()

        vm.selectField("no_such_field")

        assertFalse(vm.uiState.value.sheetVisible)
    }

    @Test
    fun `typing runs the field's validator as it goes`() = runTest {
        val vm = loaded()
        vm.selectField("phone")

        vm.updateFieldValue("0812")
        assertEquals("Minimal 10 digit", vm.uiState.value.validationError)

        vm.updateFieldValue("081234567890")
        assertNull(vm.uiState.value.validationError)
        assertEquals("081234567890", vm.uiState.value.editingValue)
    }

    /** The phone sheet renders a `+` the column never stores. */
    @Test
    fun `a leading plus is dropped from a phone as it is typed`() = runTest {
        val vm = loaded()
        vm.selectField("phone")

        vm.updateFieldValue("+6281234567890")

        assertEquals("6281234567890", vm.uiState.value.editingValue)
    }

    @Test
    fun `an invalid value keeps the sheet open and says why`() = runTest {
        val vm = loaded()
        vm.selectField("phone")
        vm.updateFieldValue("0812")

        vm.saveField()

        assertTrue("the operator must be able to fix it in place", vm.uiState.value.sheetVisible)
        assertEquals("Minimal 10 digit", vm.uiState.value.validationError)
        assertEquals("628123456789", vm.uiState.value.fields.first { it.id == "phone" }.value)
    }

    @Test
    fun `saving a field closes the sheet and marks the form dirty`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")

        vm.saveField()

        val state = vm.uiState.value
        assertFalse(state.sheetVisible)
        assertNull(state.activeFieldId)
        assertEquals("Memancing", state.fields.first { it.id == "hobby" }.value)
        assertTrue(state.hasChanges)
    }

    @Test
    fun `a saved date is stored back as ISO and a saved phone in the wire form`() = runTest {
        val vm = loaded()

        vm.selectField("birthDate")
        vm.updateFieldValue("17 Mei 2008")
        vm.saveField()
        assertEquals("2008-05-17T00:00:00.000Z", vm.uiState.value.fields.first { it.id == "birthDate" }.value)

        vm.selectField("phone")
        vm.updateFieldValue("081234567890")
        vm.saveField()
        assertEquals("6281234567890", vm.uiState.value.fields.first { it.id == "phone" }.value)
    }

    @Test
    fun `clearing a field blanks it without asking the validator`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")

        vm.clearActiveField()

        assertEquals("", vm.uiState.value.fields.first { it.id == "hobby" }.value)
        assertFalse(vm.uiState.value.sheetVisible)
        assertTrue(vm.uiState.value.hasChanges)
    }

    @Test
    fun `dismissing the sheet keeps the field as it was`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")

        vm.dismissSheet()

        assertFalse(vm.uiState.value.sheetVisible)
        assertNull(vm.uiState.value.activeFieldId)
        assertEquals("Membaca", vm.uiState.value.fields.first { it.id == "hobby" }.value)
        assertFalse(vm.uiState.value.hasChanges)
    }

    @Test
    fun `clearing a field also clears the server rejection sitting on it`() = runTest {
        repository.updateAnswer = {
            Resource.Error("NISN sudah digunakan (E-140002)", fieldErrors = listOf(FieldError("profile.nisn", "NISN sudah digunakan (E-140002)")))
        }
        val vm = loaded()
        vm.selectField("nisn")
        vm.updateFieldValue("0059999999")
        vm.saveField()
        vm.save()
        advanceUntilIdle()
        assertEquals("NISN sudah digunakan (E-140002)", vm.uiState.value.fieldErrors["nisn"])

        vm.selectField("nisn")
        vm.updateFieldValue("0051111111")
        vm.saveField()

        assertNull(vm.uiState.value.fieldErrors["nisn"])
    }

    // ---- the wali switch ----

    @Test
    fun `toggling the wali is itself a change`() = runTest {
        val vm = loaded()
        assertEquals(false, vm.uiState.value.guardianEnabled)

        vm.toggleGuardian()

        assertEquals(true, vm.uiState.value.guardianEnabled)
        assertTrue(vm.uiState.value.hasChanges)

        vm.toggleGuardian()
        assertEquals(false, vm.uiState.value.guardianEnabled)
        assertFalse("back where it started", vm.uiState.value.hasChanges)
    }

    @Test
    fun `a record with no wali block ignores the toggle`() = runTest {
        repository.detailAnswer = { Resource.Success(teacherDetail()) }
        val vm = viewModel()
        vm.load(DirectoryKind.TEACHER, "teacher-1", "user-2")
        advanceUntilIdle()
        assertNull("guru and tendik have no wali", vm.uiState.value.guardianEnabled)

        vm.toggleGuardian()

        assertNull(vm.uiState.value.guardianEnabled)
        assertFalse(vm.uiState.value.hasChanges)
    }

    // ---- the location cascade ----

    @Test
    fun `selecting an address field opens the picker instead of the text sheet`() = runTest {
        val vm = loaded()

        vm.selectField("address_province")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse("a province is picked from a list, not typed", state.sheetVisible)
        assertTrue(state.locationPickerVisible)
        assertEquals(LocationLevel.PROVINCE, state.activeLocationLevel)
        assertEquals(listOf(LocationItem("64", "Kalimantan Timur")), state.provinces)
    }

    @Test
    fun `picking a province advances to the kabupaten and asks for its list`() = runTest {
        val vm = loaded()
        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()

        vm.selectLocation(LocationLevel.PROVINCE, LocationItem("64", "Kalimantan Timur"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(LocationItem("64", "Kalimantan Timur"), state.address?.province)
        assertEquals(LocationLevel.REGENCY, state.activeLocationLevel)
        assertTrue(state.locationPickerVisible)
        assertEquals(listOf("64"), locations.regencyRequests)
        assertTrue("a picked province is a change with no field typed into", state.hasChanges)
        assertEquals("Kalimantan Timur", state.fields.first { it.id == "address_province" }.value)
    }

    @Test
    fun `picking a kelurahan is the end of the cascade`() = runTest {
        val vm = loaded()
        vm.selectLocation(LocationLevel.PROVINCE, LocationItem("64", "Kalimantan Timur"))
        vm.selectLocation(LocationLevel.REGENCY, LocationItem("6472", "Samarinda"))
        vm.selectLocation(LocationLevel.DISTRICT, LocationItem("647201", "Samarinda Ulu"))
        advanceUntilIdle()

        vm.selectLocation(LocationLevel.VILLAGE, LocationItem("6472011001", "Air Putih"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.locationPickerVisible)
        assertNull(state.activeLocationLevel)
        assertEquals("Air Putih", state.address?.village?.name)
    }

    @Test
    fun `picking a province again drops everything below it`() = runTest {
        val vm = loaded()
        vm.selectLocation(LocationLevel.PROVINCE, LocationItem("64", "Kalimantan Timur"))
        vm.selectLocation(LocationLevel.REGENCY, LocationItem("6472", "Samarinda"))
        advanceUntilIdle()

        vm.selectLocation(LocationLevel.PROVINCE, LocationItem("16", "Sumatera Selatan"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("16", state.address?.province?.code)
        assertNull("a kabupaten from another province is not a valid address", state.address?.regency)
        assertNull(state.address?.district)
        assertNull(state.address?.village)
    }

    @Test
    fun `clearing a level clears the ones under it and closes the picker`() = runTest {
        val vm = loaded()
        vm.selectLocation(LocationLevel.PROVINCE, LocationItem("64", "Kalimantan Timur"))
        vm.selectLocation(LocationLevel.REGENCY, LocationItem("6472", "Samarinda"))
        advanceUntilIdle()

        vm.clearLocation(LocationLevel.PROVINCE)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.address?.province)
        assertNull(state.address?.regency)
        assertEquals(emptyList<LocationItem>(), state.regencies)
        assertFalse(state.locationPickerVisible)
    }

    @Test
    fun `a failed level load is reported, and the retry clears it`() = runTest {
        locations.provinces = Resource.Error("Masalah koneksi internet")
        val vm = loaded()

        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.locationError)
        assertNull(vm.uiState.value.loadingLocationLevel)

        locations.provinces = Resource.Success(listOf(LocationItem("64", "Kalimantan Timur")))
        vm.retryLocationLoad(LocationLevel.PROVINCE)
        advanceUntilIdle()

        assertNull(vm.uiState.value.locationError)
        assertEquals(1, vm.uiState.value.provinces.size)
    }

    @Test
    fun `the picker's search box and dismissal are plain state`() = runTest {
        val vm = loaded()
        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()

        vm.searchLocation("kalim")
        assertEquals("kalim", vm.uiState.value.locationQuery)

        vm.dismissLocationPicker()
        assertFalse(vm.uiState.value.locationPickerVisible)
        assertNull(vm.uiState.value.activeLocationLevel)
        assertEquals("", vm.uiState.value.locationQuery)
    }

    // ---- the two country pickers ----

    @Test
    fun `a stored country code resolves to its name without counting as an edit`() = runTest {
        val vm = loaded()

        assertEquals("Indonesia", vm.uiState.value.nationality?.name)
        assertEquals("Indonesia", vm.uiState.value.fields.first { it.id == "nationality" }.value)
        assertFalse(
            "the name appears when the country list lands — a rebuild, not something anyone typed",
            vm.uiState.value.hasChanges,
        )
    }

    @Test
    fun `selecting the nationality field opens its own picker`() = runTest {
        val vm = loaded()

        vm.selectField("nationality")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.countryPickerVisible)
        assertEquals(DirectoryCountryTarget.NATIONALITY, vm.uiState.value.countryTarget)
        assertFalse(vm.uiState.value.sheetVisible)
    }

    @Test
    fun `the address country field opens the same picker aimed elsewhere`() = runTest {
        val vm = loaded()

        vm.selectField("address_country")
        advanceUntilIdle()

        assertEquals(DirectoryCountryTarget.ADDRESS_COUNTRY, vm.uiState.value.countryTarget)
        assertTrue(vm.uiState.value.countryPickerVisible)
    }

    @Test
    fun `picking a new nationality is a change`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(DirectoryCountryTarget.NATIONALITY)
        advanceUntilIdle()

        vm.selectCountry(LocationItem("MY", "Malaysia"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("MY", state.nationality?.code)
        assertFalse(state.countryPickerVisible)
        assertTrue(state.hasChanges)
        assertEquals("Malaysia", state.fields.first { it.id == "nationality" }.value)
    }

    @Test
    fun `picking an address country writes the address, not the nationality`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(DirectoryCountryTarget.ADDRESS_COUNTRY)
        advanceUntilIdle()

        vm.selectCountry(LocationItem("MY", "Malaysia"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("MY", state.addressCountry?.code)
        assertEquals("MY", state.address?.country?.code)
        assertEquals("the two pickers must not write each other's column", "ID", state.nationality?.code)
        assertTrue(state.hasChanges)
    }

    @Test
    fun `the country search box and dismissal are plain state`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(DirectoryCountryTarget.NATIONALITY)
        advanceUntilIdle()

        vm.searchCountry("mal")
        assertEquals("mal", vm.uiState.value.countryQuery)

        vm.dismissCountryPicker()
        assertFalse(vm.uiState.value.countryPickerVisible)
        assertEquals("", vm.uiState.value.countryQuery)
    }

    @Test
    fun `a failed country load is reported, and the retry clears it`() = runTest {
        locations.countries = Resource.Error("Masalah koneksi internet")
        val vm = loaded()
        assertEquals("Masalah koneksi internet", vm.uiState.value.countriesError)
        assertFalse(vm.uiState.value.loadingCountries)

        locations.countries = Resource.Success(listOf(LocationItem("ID", "Indonesia")))
        vm.retryCountriesLoad()
        advanceUntilIdle()

        assertNull(vm.uiState.value.countriesError)
        assertEquals(1, vm.uiState.value.countries.size)
    }

    // ---- save ----

    @Test
    fun `saving nothing sends nothing, and says neither yes nor no`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.save()
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls.size)
        val toast = effects.filterIsInstance<DirectoryEditEffect.ShowToast>().single()
        assertEquals("Tidak ada perubahan untuk disimpan", toast.message)
        assertEquals("nothing was sent, so neither colour would be true", ToastType.INFO, toast.type)
    }

    @Test
    fun `saving before the record has loaded does nothing`() = runTest {
        val vm = viewModel()

        vm.save()
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls.size)
    }

    @Test
    fun `an accepted save sends only what changed, tells the reader, and pings the other screens`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        val signals = record(changes.changes)
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")
        vm.saveField()

        vm.save()
        advanceUntilIdle()

        val call = repository.updateCalls.single()
        assertEquals("user-1", call.userId)
        assertEquals(Patchable.Value("STUDENT"), call.body.type)
        assertEquals(Patchable.Value("Memancing"), call.body.profile?.hobby)
        assertEquals("nothing else was touched", Patchable.Unset, call.body.profile?.nisn)
        assertNull("no account field was touched", call.body.user)

        assertFalse(vm.uiState.value.saving)
        val toast = effects.filterIsInstance<DirectoryEditEffect.ShowToast>().single()
        assertEquals("Perubahan siswa berhasil disimpan", toast.message)
        assertEquals(ToastType.SUCCESS, toast.type)
        assertTrue(effects.any { it is DirectoryEditEffect.Saved })
        assertEquals("the list this screen was opened from is a cached page", 1, signals.size)
    }

    @Test
    fun `saving a father's new phone sends the Kebutuhan Khusus he was loaded with`() = runTest {
        val father = ParentInfo(
            name = "Pak Hasan",
            nik = null,
            birthPlace = null,
            birthDate = null,
            education = null,
            occupation = null,
            income = null,
            phone = "08123456789",
            specialNeeds = listOf("HEARING_IMPAIRMENT", "AUTISM"),
        )
        val vm = loaded(studentDetail(profile = studentProfile().copy(father = father, mother = father)))
        vm.selectField("father_phone")
        vm.updateFieldValue("08111111111")
        vm.saveField()

        vm.save()
        advanceUntilIdle()

        val profile = repository.updateCalls.single().body.profile
        assertEquals(
            Patchable.Value(
                FatherRequest(
                    phone = Patchable.Value("08111111111"),
                    specialNeeds = Patchable.Value(listOf("HEARING_IMPAIRMENT", "AUTISM")),
                ),
            ),
            profile?.father,
        )
        assertEquals("nobody touched the mother", Patchable.Unset, profile?.mother)
    }

    @Test
    fun `every Kebutuhan Khusus in the form offers only what the server accepts`() = runTest {
        listOf(studentDetail() to setOf("father", "mother", "guardian"), teacherDetail() to setOf("father", "mother"))
            .forEach { (detail, parents) ->
                val offered = loaded(detail).uiState.value.fields.filter { it.fieldType == FieldType.MULTI_SELECT }

                assertEquals(parents.map { "${it}_specialNeeds" }.toSet() + "specialNeeds", offered.map { it.id }.toSet())
                offered.forEach { field ->
                    assertFalse("${field.id} offers a need Core refuses", "MODERATE_PHYSICAL" in field.optionValues)
                    assertEquals(ProfileOptions.specialNeeds.map { it.value }, field.optionValues)
                }
            }
    }

    @Test
    fun `a refused entry of a parent's Kebutuhan Khusus opens that input`() = runTest {
        repository.updateAnswer = {
            Resource.Error(
                "Kebutuhan khusus tidak valid",
                fieldErrors = listOf(FieldError("profile.mother.specialNeeds.0", "Kebutuhan khusus tidak valid")),
            )
        }
        val vm = loaded()
        vm.selectField("mother_specialNeeds")
        vm.updateFieldValue("AUTISM")
        vm.saveField()

        vm.save()
        advanceUntilIdle()

        assertEquals("mother_specialNeeds", vm.uiState.value.activeFieldId)
        assertTrue(vm.uiState.value.sheetVisible)
    }

    @Test
    fun `a rejected save lands each message on its input and opens the first`() = runTest {
        repository.updateAnswer = {
            Resource.Error(
                "NISN sudah digunakan (E-140002)",
                fieldErrors = listOf(FieldError("profile.nisn", "NISN sudah digunakan (E-140002)")),
            )
        }
        val vm = loaded()
        val effects = record(vm.effect)
        val signals = record(changes.changes)
        vm.selectField("nisn")
        vm.updateFieldValue("0059999999")
        vm.saveField()

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.saving)
        assertEquals(
            "the server's own copy names which id clashed; a generic 'gagal' would not",
            "NISN sudah digunakan (E-140002)",
            vm.uiState.value.fieldErrors["nisn"],
        )
        assertEquals("nisn", vm.uiState.value.activeFieldId)
        assertTrue("landing on the rejected input beats hunting across nine tabs", vm.uiState.value.sheetVisible)

        val toast = effects.filterIsInstance<DirectoryEditEffect.ShowToast>().last()
        assertEquals(ToastType.ERROR, toast.type)
        assertFalse(effects.any { it is DirectoryEditEffect.Saved })
        assertEquals("nothing was written, so nothing to tell the other screens", 0, signals.size)
    }

    @Test
    fun `an expired session is left to the app-wide handler`() = runTest {
        repository.updateAnswer = { Resource.Error("Sesi telah berakhir (E-100003)", isUnauthorized = true) }
        val vm = loaded()
        val effects = record(vm.effect)
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")
        vm.saveField()

        vm.save()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.saving)
        assertEquals(emptyMap<String, String>(), vm.uiState.value.fieldErrors)
        assertEquals("a second sign-out banner over the app's own would be noise", 0, effects.size)
    }

    /**
     * `clearActiveField` is the one way past the sheet's own validation — it blanks a field without
     * asking — so a required column can reach `save()` empty. That is what this guard is for.
     */
    @Test
    fun `a changed field that fails validation blocks the save before it is sent`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        vm.selectField("email")
        vm.clearActiveField()

        vm.save()
        advanceUntilIdle()

        assertEquals(0, repository.updateCalls.size)
        val toast = effects.filterIsInstance<DirectoryEditEffect.ShowToast>().single()
        assertEquals(ToastType.WARNING, toast.type)
        assertTrue(toast.message.contains("Email tidak boleh kosong"))
        assertEquals("email", vm.uiState.value.activeFieldId)
        assertEquals("Email tidak boleh kosong", vm.uiState.value.fieldErrors["email"])
    }

    // ---- helpers ----

    private fun viewModel(permissions: List<String> = listOf("manage:user")): DirectoryEditViewModel {
        every { session.getAbilityFlow() } returns flowOf(Ability.from(permissions))
        return DirectoryEditViewModel(
            getPersonDetail = GetDirectoryPersonDetailUseCase(repository),
            updatePerson = UpdateDirectoryPersonUseCase(repository),
            sessionRepository = session,
            getProvinces = GetProvincesUseCase(locations),
            getRegencies = GetRegenciesUseCase(locations),
            getDistricts = GetDistrictsUseCase(locations),
            getVillages = GetVillagesUseCase(locations),
            getCountries = GetCountriesUseCase(locations),
            changes = changes,
        )
    }

    private fun TestScope.loaded(
        detail: DirectoryUserDetail = studentDetail(),
        permissions: List<String> = listOf("manage:user"),
    ): DirectoryEditViewModel {
        repository.detailAnswer = { Resource.Success(detail) }
        val vm = viewModel(permissions)
        vm.load(DirectoryKind.STUDENT, "student-1", "user-1")
        advanceUntilIdle()
        return vm
    }

    private class FakeLocationRepository : LocationRepository {
        var provinces: Resource<List<LocationItem>> = Resource.Success(listOf(LocationItem("64", "Kalimantan Timur")))
        var regencies: Resource<List<LocationItem>> = Resource.Success(listOf(LocationItem("6472", "Samarinda")))
        var districts: Resource<List<LocationItem>> = Resource.Success(listOf(LocationItem("647201", "Samarinda Ulu")))
        var villages: Resource<List<LocationItem>> = Resource.Success(listOf(LocationItem("6472011001", "Air Putih")))
        var countries: Resource<List<LocationItem>> =
            Resource.Success(listOf(LocationItem("ID", "Indonesia"), LocationItem("MY", "Malaysia")))

        val regencyRequests = mutableListOf<String>()

        override suspend fun getProvinces() = provinces
        override suspend fun getRegencies(provinceCode: String) = regencies.also { regencyRequests += provinceCode }
        override suspend fun getDistricts(regencyCode: String) = districts
        override suspend fun getVillages(districtCode: String) = villages
        override suspend fun getCountries() = countries
    }
}
