package com.android.feature.profile.ui.edit

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.session.SessionRepository
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UpdateCurrentUserUseCase
import com.android.core.common.user.UploadImageUseCase
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.ProfileOptions
import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserType
import com.android.feature.profile.FakeLocationRepository
import com.android.feature.profile.FakeUserRepository
import com.android.feature.profile.airPutih
import com.android.feature.profile.currentUser
import com.android.feature.profile.generalUser
import com.android.feature.profile.indonesia
import com.android.feature.profile.kaltim
import com.android.feature.profile.malaysia
import com.android.feature.profile.record
import com.android.feature.profile.samarinda
import com.android.feature.profile.samarindaUlu
import com.android.feature.profile.staffProfile
import com.android.feature.profile.studentProfile
import com.android.feature.profile.teacherProfile
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/**
 * `imageReadyForCrop`, `imageCropped` and the private `compressToJpeg` are deliberately absent:
 * they take an `android.graphics.Bitmap` and reach `Bitmap.compress`, which is a throwing stub on
 * the JVM unit-test classpath. Covering them needs Robolectric, which this project does not use.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val users = FakeUserRepository()
    private val locations = FakeLocationRepository()
    private val session = mockk<SessionRepository>(relaxed = true)

    private val fullAddress = UserAddress(
        province = kaltim,
        regency = samarinda,
        district = samarindaUlu,
        village = airPutih,
        street = "Jl. Merdeka",
        rt = "01",
        rw = "02",
        country = indonesia,
        postalCode = "75123",
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---- load ----

    @Test
    fun `the form is built from the profile the API returns`() = runTest {
        val vm = loaded()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.currentUser)
        assertTrue(state.profileFields.isNotEmpty())
        assertEquals(
            "the sections are the field list regrouped, never a second list",
            state.profileFields.size,
            state.fieldsBySection.values.sumOf { it.size },
        )
        assertNull(state.error)
        assertFalse(state.hasAnyPendingChanges)
    }

    @Test
    fun `a wali on file switches the wali block on by itself`() = runTest {
        assertFalse(loaded().uiState.value.isGuardianEnabled)

        assertTrue(loaded(currentUser(profile = studentProfile(guardianName = "Siti"))).uiState.value.isGuardianEnabled)
    }

    @Test
    fun `a failed load is an error, and retry asks the API again`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)

        users.currentUserAnswer = { Resource.Success(currentUser()) }
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(listOf(false, true), users.currentUserCalls)
    }

    @Test
    fun `refresh spins the pull-to-refresh, not the blocking loader`() = runTest {
        val vm = loaded()
        val states = record(vm.uiState)

        vm.refresh()
        advanceUntilIdle()

        assertTrue("the form stays on screen while it reloads", states.any { it.isRefreshing })
        assertTrue(states.none { it.isLoading })
        assertEquals(listOf(false, true), users.currentUserCalls)
    }

    @Test
    fun `the country list is fetched once and reused`() = runTest {
        val vm = loaded()
        assertEquals(1, locations.countryRequests)

        vm.refresh()
        advanceUntilIdle()

        assertEquals("a list of countries does not change between two reads", 1, locations.countryRequests)
    }

    @Test
    fun `a stored country code becomes its name once the list lands`() = runTest {
        val vm = loaded()

        assertEquals(indonesia, vm.uiState.value.selectedNationality)
        assertEquals("Indonesia", vm.uiState.value.profileFields.first { it.id == "nationality" }.value)
        assertFalse(
            "resolving a code to a name is not something the user typed",
            vm.uiState.value.hasAnyPendingChanges,
        )
    }

    @Test
    fun `a country the list does not carry keeps the code it was stored with`() = runTest {
        locations.countries = Resource.Success(listOf(malaysia))
        val vm = loaded()

        assertEquals("ID", vm.uiState.value.selectedNationality?.code)
        assertEquals("ID", vm.uiState.value.selectedNationality?.name)
    }

    @Test
    fun `a failed country load is reported, and the retry clears it`() = runTest {
        locations.countries = Resource.Error("Masalah koneksi internet")
        val vm = loaded()
        assertEquals("Masalah koneksi internet", vm.uiState.value.countriesError)
        assertFalse(vm.uiState.value.isLoadingCountries)

        locations.countries = Resource.Success(listOf(indonesia, malaysia))
        vm.retryCountriesLoad()
        advanceUntilIdle()

        assertNull(vm.uiState.value.countriesError)
        assertEquals(2, vm.uiState.value.availableCountries.size)
    }

    // ---- the edit sheet ----

    @Test
    fun `selecting a text field opens the sheet on its current value`() = runTest {
        val vm = loaded()

        vm.selectField("hobby")

        val state = vm.uiState.value
        assertTrue(state.isSheetVisible)
        assertEquals("hobby", state.activeFieldId)
        assertEquals("Membaca", state.editingValue)
        assertNull(state.validationError)
    }

    @Test
    fun `a date is edited in the form it is displayed in`() = runTest {
        val vm = loaded()

        vm.selectField("birthDate")

        assertEquals("17 Mei 2008", vm.uiState.value.editingValue)
    }

    @Test
    fun `a school-managed number cannot be opened at all`() = runTest {
        val vm = loaded()

        vm.selectField("nisn")

        assertFalse(
            "self-service updates ignore nisn server-side; an input would lie",
            vm.uiState.value.isSheetVisible,
        )
    }

    @Test
    fun `a field that does not exist is ignored`() = runTest {
        val vm = loaded()

        vm.selectField("no_such_field")

        assertFalse(vm.uiState.value.isSheetVisible)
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
    fun `typing with no field open changes nothing`() = runTest {
        val vm = loaded()

        vm.updateFieldValue("apa saja")

        assertEquals("", vm.uiState.value.editingValue)
    }

    @Test
    fun `saving a field closes the sheet and marks the form dirty`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")

        vm.saveField()

        val state = vm.uiState.value
        assertFalse(state.isSheetVisible)
        assertNull(state.activeFieldId)
        assertEquals("Memancing", state.profileFields.first { it.id == "hobby" }.value)
        assertTrue(state.hasPendingChanges)
    }

    @Test
    fun `a saved date is stored back as ISO and a saved phone in the wire form`() = runTest {
        val vm = loaded()

        vm.selectField("birthDate")
        vm.updateFieldValue("17 Mei 2008")
        vm.saveField()
        assertEquals(
            "2008-05-17T00:00:00.000Z",
            vm.uiState.value.profileFields.first { it.id == "birthDate" }.value,
        )

        vm.selectField("phone")
        vm.updateFieldValue("081234567890")
        vm.saveField()
        assertEquals(
            "6281234567890",
            vm.uiState.value.profileFields.first { it.id == "phone" }.value,
        )

        vm.selectField("phone")
        vm.updateFieldValue("6289900001111")
        vm.saveField()
        assertEquals(
            "a number already in the wire form is left alone",
            "6289900001111",
            vm.uiState.value.profileFields.first { it.id == "phone" }.value,
        )
    }

    @Test
    fun `an invalid value keeps the sheet open and says why`() = runTest {
        val vm = loaded()
        vm.selectField("address_postal_code")
        vm.updateFieldValue("75AB")

        vm.saveField()

        assertTrue(vm.uiState.value.isSheetVisible)
        assertEquals("Kode pos hanya boleh angka", vm.uiState.value.validationError)
        assertFalse(vm.uiState.value.hasPendingChanges)
    }

    @Test
    fun `saving with no field open does nothing`() = runTest {
        val vm = loaded()

        vm.saveField()

        assertFalse(vm.uiState.value.hasPendingChanges)
    }

    @Test
    fun `dismissing the sheet leaves the field as it was`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")

        vm.dismissSheet()

        assertFalse(vm.uiState.value.isSheetVisible)
        assertNull(vm.uiState.value.activeFieldId)
        assertEquals("Membaca", vm.uiState.value.profileFields.first { it.id == "hobby" }.value)
        assertFalse(vm.uiState.value.hasPendingChanges)
    }

    @Test
    fun `clearing a field blanks it without asking the validator`() = runTest {
        val vm = loaded()
        vm.selectField("hobby")

        vm.clearActiveField()

        assertEquals("", vm.uiState.value.profileFields.first { it.id == "hobby" }.value)
        assertFalse(vm.uiState.value.isSheetVisible)
        assertTrue(vm.uiState.value.hasPendingChanges)
    }

    @Test
    fun `clearing with no field open does nothing`() = runTest {
        val vm = loaded()

        vm.clearActiveField()

        assertFalse(vm.uiState.value.hasPendingChanges)
    }

    @Test
    fun `the wali switch is itself a change`() = runTest {
        val vm = loaded()

        vm.toggleGuardian()

        assertTrue(vm.uiState.value.isGuardianEnabled)
        assertTrue(vm.uiState.value.hasPendingChanges)
    }

    // ---- the date picker ----

    @Test
    fun `the date picker opens, writes the display form, and closes`() = runTest {
        val vm = loaded()
        vm.selectField("birthDate")

        vm.showDatePicker()
        assertTrue(vm.uiState.value.isDatePickerVisible)

        vm.selectDate("2009-01-31")

        assertEquals("31 Januari 2009", vm.uiState.value.editingValue)
        assertFalse(vm.uiState.value.isDatePickerVisible)
        assertNull(vm.uiState.value.validationError)
    }

    @Test
    fun `dismissing the date picker keeps the sheet open`() = runTest {
        val vm = loaded()
        vm.selectField("birthDate")
        vm.showDatePicker()

        vm.dismissDatePicker()

        assertFalse(vm.uiState.value.isDatePickerVisible)
        assertTrue(vm.uiState.value.isSheetVisible)
    }

    // ---- the location cascade ----

    @Test
    fun `an address field opens the picker instead of the text sheet`() = runTest {
        val vm = loaded()

        vm.selectField("address_province")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse("a province is picked from a list, not typed", state.isSheetVisible)
        assertTrue(state.isLocationPickerVisible)
        assertEquals(LocationLevel.PROVINCE, state.activeLocationLevel)
        assertEquals(listOf(kaltim), state.availableProvinces)
        assertNull(state.loadingLocationLevel)
    }

    @Test
    fun `a kabupaten cannot be opened before its provinsi`() = runTest {
        val vm = loaded()

        vm.selectField("address_regency")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLocationPickerVisible)
        assertEquals(0, locations.regencyRequests.size)
    }

    @Test
    fun `asking for a level with nothing above it selected requests nothing`() = runTest {
        val vm = loaded()

        vm.openLocationPicker(LocationLevel.REGENCY)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLocationPickerVisible)
        assertEquals(0, locations.regencyRequests.size)
    }

    @Test
    fun `picking a province advances to the kabupaten and asks for its list`() = runTest {
        val vm = loaded()
        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()

        vm.selectLocation(LocationLevel.PROVINCE, kaltim)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(kaltim, state.selectedAddress?.province)
        assertEquals(LocationLevel.REGENCY, state.activeLocationLevel)
        assertTrue(state.isLocationPickerVisible)
        assertEquals(listOf("64"), locations.regencyRequests)
        assertEquals("Kalimantan Timur", state.profileFields.first { it.id == "address_province" }.value)
        assertTrue("a picked province is a change with no field typed into", state.hasAnyPendingChanges)
    }

    @Test
    fun `picking a kelurahan ends the cascade`() = runTest {
        val vm = loaded()
        vm.selectLocation(LocationLevel.PROVINCE, kaltim)
        vm.selectLocation(LocationLevel.REGENCY, samarinda)
        vm.selectLocation(LocationLevel.DISTRICT, samarindaUlu)
        advanceUntilIdle()

        vm.selectLocation(LocationLevel.VILLAGE, airPutih)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLocationPickerVisible)
        assertNull(state.activeLocationLevel)
        assertEquals(airPutih, state.selectedAddress?.village)
        assertEquals(listOf("6472"), locations.districtRequests)
        assertEquals(listOf("647201"), locations.villageRequests)
    }

    @Test
    fun `picking a province again drops everything under it`() = runTest {
        val vm = loaded(currentUser(profile = studentProfile(address = fullAddress)))

        vm.selectLocation(LocationLevel.PROVINCE, kaltim)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(kaltim, state.selectedAddress?.province)
        assertNull("a kabupaten from the old province is not a valid address", state.selectedAddress?.regency)
        assertNull(state.selectedAddress?.district)
        assertNull(state.selectedAddress?.village)
        assertEquals("", state.profileFields.first { it.id == "address_regency" }.value)
        assertEquals(
            "the list under it is thrown away and asked for again against the new province",
            listOf("64"),
            locations.regencyRequests,
        )
    }

    @Test
    fun `clearing a level clears the ones under it and closes the picker`() = runTest {
        val vm = loaded(currentUser(profile = studentProfile(address = fullAddress)))

        vm.clearLocation(LocationLevel.REGENCY)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("the level above is left alone", kaltim, state.selectedAddress?.province)
        assertNull(state.selectedAddress?.regency)
        assertNull(state.selectedAddress?.district)
        assertNull(state.selectedAddress?.village)
        assertFalse(state.isLocationPickerVisible)
        assertTrue(state.hasAnyPendingChanges)
    }

    @Test
    fun `clearing the lower levels leaves everything above them standing`() = runTest {
        val kecamatan = loaded(currentUser(profile = studentProfile(address = fullAddress)))
        kecamatan.clearLocation(LocationLevel.DISTRICT)
        advanceUntilIdle()
        with(kecamatan.uiState.value.selectedAddress) {
            assertEquals(samarinda, this?.regency)
            assertNull(this?.district)
            assertNull(this?.village)
        }

        val kelurahan = loaded(currentUser(profile = studentProfile(address = fullAddress)))
        kelurahan.clearLocation(LocationLevel.VILLAGE)
        advanceUntilIdle()
        with(kelurahan.uiState.value.selectedAddress) {
            assertEquals(samarindaUlu, this?.district)
            assertNull(this?.village)
        }
    }

    @Test
    fun `picking or clearing a location before the profile has loaded does nothing`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        vm.clearLocation(LocationLevel.PROVINCE)
        vm.selectLocation(LocationLevel.PROVINCE, kaltim)
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedAddress)
    }

    @Test
    fun `a failed level load is reported, and the retry clears it`() = runTest {
        locations.provinces = Resource.Error("Masalah koneksi internet")
        val vm = loaded()

        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()
        assertEquals("Masalah koneksi internet", vm.uiState.value.locationError)
        assertNull(vm.uiState.value.loadingLocationLevel)

        locations.provinces = Resource.Success(listOf(kaltim))
        vm.retryLocationLoad(LocationLevel.PROVINCE)
        advanceUntilIdle()

        assertNull(vm.uiState.value.locationError)
        assertEquals(listOf(kaltim), vm.uiState.value.availableProvinces)
    }

    @Test
    fun `the picker's search box and dismissal are plain state`() = runTest {
        val vm = loaded()
        vm.openLocationPicker(LocationLevel.PROVINCE)
        advanceUntilIdle()

        vm.searchLocation("kalim")
        assertEquals("kalim", vm.uiState.value.locationSearchQuery)

        vm.dismissLocationPicker()
        assertFalse(vm.uiState.value.isLocationPickerVisible)
        assertNull(vm.uiState.value.activeLocationLevel)
        assertEquals("", vm.uiState.value.locationSearchQuery)
    }

    // ---- the two country pickers ----

    @Test
    fun `the nationality field and the address country open the same picker aimed differently`() = runTest {
        val vm = loaded()

        vm.selectField("nationality")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isCountryPickerVisible)
        assertEquals(CountryPickerTarget.NATIONALITY, vm.uiState.value.activeCountryPickerTarget)
        assertFalse(vm.uiState.value.isSheetVisible)

        vm.selectField("address_country")
        advanceUntilIdle()
        assertEquals(CountryPickerTarget.ADDRESS_COUNTRY, vm.uiState.value.activeCountryPickerTarget)
    }

    @Test
    fun `picking a new kewarganegaraan is a change`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(CountryPickerTarget.NATIONALITY)
        advanceUntilIdle()

        vm.selectCountry(malaysia)

        val state = vm.uiState.value
        assertEquals(malaysia, state.selectedNationality)
        assertFalse(state.isCountryPickerVisible)
        assertTrue(state.hasPendingChanges)
        assertEquals("Malaysia", state.profileFields.first { it.id == "nationality" }.value)
        assertNull("the address country is a different column", state.selectedAddressCountry)
    }

    @Test
    fun `picking an address country writes the address, not the kewarganegaraan`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(CountryPickerTarget.ADDRESS_COUNTRY)
        advanceUntilIdle()

        vm.selectCountry(malaysia)

        val state = vm.uiState.value
        assertEquals(malaysia, state.selectedAddressCountry)
        assertEquals(malaysia, state.selectedAddress?.country)
        assertEquals("the two pickers must not write each other's column", indonesia, state.selectedNationality)
    }

    @Test
    fun `picking a country before the profile has loaded does nothing`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        vm.selectCountry(malaysia)

        assertNull(vm.uiState.value.selectedNationality)
    }

    @Test
    fun `the country search box and dismissal are plain state`() = runTest {
        val vm = loaded()
        vm.openCountryPicker(CountryPickerTarget.NATIONALITY)
        advanceUntilIdle()

        vm.searchCountry("mal")
        assertEquals("mal", vm.uiState.value.countriesSearchQuery)

        vm.dismissCountryPicker()
        assertFalse(vm.uiState.value.isCountryPickerVisible)
        assertEquals("", vm.uiState.value.countriesSearchQuery)
    }

    // ---- save ----

    @Test
    fun `an accepted save reports it, drops the dirty flag and reloads the profile`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")
        vm.saveField()

        vm.saveAllChanges()
        advanceUntilIdle()

        assertEquals(1, users.updateCalls.size)
        assertEquals(
            EditProfileEffect.ShowToast("Profil berhasil disimpan"),
            effects.single(),
        )
        val state = vm.uiState.value
        assertFalse(state.isSavingAll)
        assertFalse(state.hasPendingChanges)
        assertEquals(emptyMap<String, String>(), state.fieldErrors)
        assertEquals("the saved profile is read back, past the cache", listOf(false, true), users.currentUserCalls)
    }

    @Test
    fun `what is sent is the profile the form is showing`() = runTest {
        val vm = loaded(
            currentUser(
                profile = studentProfile(
                    address = fullAddress,
                    guardianName = "Siti Aminah",
                    father = ParentInfo(
                        name = "Ahmad",
                        nik = null,
                        birthPlace = null,
                        birthDate = null,
                        education = null,
                        occupation = "Petani",
                        income = null,
                        phone = null,
                        specialNeeds = null,
                    ),
                )
            )
        )

        vm.saveAllChanges()
        advanceUntilIdle()

        val request = users.updateCalls.single()
        assertEquals(UserType.STUDENT, request.type)
        val profile = request.profile as UpdateUserProfile.Student
        assertNull("nobody changed the nickname", request.user?.nickname)
        assertEquals("the column stores 62…, the request sends 08…", "08123456789", profile.phone)
        assertEquals("2008-05-17", profile.birthDate)
        assertEquals("MALE", profile.gender)
        assertEquals("ISLAM", profile.religion)
        assertEquals("Membaca", profile.hobby)
        assertEquals(170, profile.height)
        assertEquals("the picker's code, not the label on screen", "ID", profile.nationality)
        assertEquals("Ahmad", profile.father?.name)
        assertEquals("Petani", profile.father?.occupation)
        assertNull("an untouched parent block is left out entirely", profile.mother)
        assertEquals("Siti Aminah", profile.guardian?.name)

        val address = profile.address
        assertNotNull(address)
        assertEquals("Jl. Merdeka", address?.street)
        assertEquals("01", address?.rt)
        assertEquals("02", address?.rw)
        assertEquals(kaltim, address?.province)
        assertEquals("the request calls the kabupaten `city`", samarinda, address?.city)
        assertEquals(samarindaUlu, address?.district)
        assertEquals(airPutih, address?.village)
        assertEquals(indonesia, address?.country)
        assertEquals("75123", address?.postalCode)
    }

    @Test
    fun `a guru sends the employment block, and a tendik its own`() = runTest {
        val guru = loaded(currentUser(profile = teacherProfile(address = fullAddress), type = UserType.TEACHER))
        guru.saveAllChanges()
        advanceUntilIdle()

        val teacher = users.updateCalls.single().profile as UpdateUserProfile.Teacher
        assertEquals("198503022010012001", teacher.nip)
        assertEquals("PNS", teacher.employmentStatus)
        assertEquals("08111222333", teacher.phone)
        assertEquals("ID", teacher.nationality)
        assertEquals(kaltim, teacher.address?.province)

        users.updateCalls.clear()
        val tendik = loaded(currentUser(profile = staffProfile(address = fullAddress), type = UserType.STAFF))
        tendik.saveAllChanges()
        advanceUntilIdle()

        val staff = users.updateCalls.single().profile as UpdateUserProfile.Staff
        assertEquals("198701012011011002", staff.nip)
        assertEquals("PPPK", staff.employmentStatus)
        assertEquals("08999888777", staff.phone)
        assertEquals(samarinda, staff.address?.city)
    }

    @Test
    fun `a wali switched off is left out of the request`() = runTest {
        val vm = loaded(currentUser(profile = studentProfile(guardianName = "Siti Aminah")))

        vm.toggleGuardian()
        vm.saveAllChanges()
        advanceUntilIdle()

        val profile = users.updateCalls.single().profile as UpdateUserProfile.Student
        assertNull(profile.guardian)
    }

    @Test
    fun `a rejected save lands each message on its input and opens the first`() = runTest {
        users.updateAnswer = {
            Resource.Error(
                "Hobi tidak valid (E-140002)",
                fieldErrors = listOf(FieldError("profile.hobby", "Hobi tidak valid (E-140002)")),
            )
        }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.saveAllChanges()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isSavingAll)
        assertEquals("Hobi tidak valid (E-140002)", state.fieldErrors["hobby"])
        assertEquals("hobby", state.activeFieldId)
        assertTrue("landing on the rejected input beats hunting through nine sections", state.isSheetVisible)
        assertEquals("Hobi tidak valid (E-140002)", state.validationError)
        assertEquals(
            EditProfileEffect.ShowToast("Hobi tidak valid (E-140002)", true),
            effects.single(),
        )
    }

    @Test
    fun `a refused entry of Kebutuhan Khusus opens that input, the student's own and a parent's`() = runTest {
        listOf(
            "profile.specialNeeds.0" to "specialNeeds",
            "profile.father.specialNeeds.1" to "father_specialNeeds",
        ).forEach { (path, fieldId) ->
            users.updateAnswer = {
                Resource.Error(
                    "Kebutuhan khusus tidak valid",
                    fieldErrors = listOf(FieldError(path, "Kebutuhan khusus tidak valid")),
                )
            }
            val vm = loaded()

            vm.saveAllChanges()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(mapOf(fieldId to "Kebutuhan khusus tidak valid"), state.fieldErrors)
            assertEquals(fieldId, state.activeFieldId)
            assertTrue(path, state.isSheetVisible)
        }
    }

    @Test
    fun `every Kebutuhan Khusus in the form offers only what the server accepts`() = runTest {
        val offered = listOf(
            currentUser(profile = studentProfile(guardianName = "Siti Aminah")),
            currentUser(profile = teacherProfile(), type = UserType.TEACHER),
            currentUser(profile = staffProfile(), type = UserType.STAFF),
        ).flatMap { user ->
            loaded(user).uiState.value.profileFields.filter { it.fieldType == FieldType.MULTI_SELECT }
        }

        assertEquals(
            listOf(
                "specialNeeds", "father_specialNeeds", "mother_specialNeeds", "guardian_specialNeeds",
                "specialNeeds", "specialNeeds",
            ).sorted(),
            offered.map { it.id }.sorted(),
        )
        offered.forEach { field ->
            assertFalse("${field.id} offers a need Core refuses", "MODERATE_PHYSICAL" in field.optionValues)
            assertEquals(ProfileOptions.specialNeeds.map { it.value }, field.optionValues)
        }
    }

    @Test
    fun `an expired session is left to the app-wide handler`() = runTest {
        users.updateAnswer = { Resource.Error("Sesi telah berakhir (E-100003)", isUnauthorized = true) }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.saveAllChanges()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSavingAll)
        assertEquals(emptyMap<String, String>(), vm.uiState.value.fieldErrors)
        assertEquals("a second sign-out banner over the app's own would be noise", 0, effects.size)
    }

    @Test
    fun `an address with a hole in it is refused before anything is sent`() = runTest {
        val vm = loaded(
            currentUser(profile = studentProfile(address = UserAddress(regency = samarinda)))
        )
        val effects = record(vm.effect)

        vm.saveAllChanges()
        advanceUntilIdle()

        assertEquals(0, users.updateCalls.size)
        assertEquals(EditProfileEffect.ShowToast("Pilih provinsi dulu", true), effects.single())
    }

    @Test
    fun `each level of the address names the one it is missing`() = runTest {
        val kecamatan = loaded(
            currentUser(profile = studentProfile(address = UserAddress(province = kaltim, district = samarindaUlu)))
        )
        val kecamatanEffects = record(kecamatan.effect)
        kecamatan.saveAllChanges()
        advanceUntilIdle()
        assertEquals(
            EditProfileEffect.ShowToast("Pilih kabupaten/kota dulu", true),
            kecamatanEffects.single(),
        )

        val kelurahan = loaded(
            currentUser(
                profile = studentProfile(
                    address = UserAddress(province = kaltim, regency = samarinda, village = airPutih),
                )
            )
        )
        val kelurahanEffects = record(kelurahan.effect)
        kelurahan.saveAllChanges()
        advanceUntilIdle()
        assertEquals(
            EditProfileEffect.ShowToast("Pilih kecamatan dulu", true),
            kelurahanEffects.single(),
        )

        assertEquals(0, users.updateCalls.size)
    }

    @Test
    fun `a postal code that is not a number is refused before anything is sent`() = runTest {
        val vm = loaded(
            currentUser(profile = studentProfile(address = UserAddress(postalCode = "75AB")))
        )
        val effects = record(vm.effect)

        vm.saveAllChanges()
        advanceUntilIdle()

        assertEquals(0, users.updateCalls.size)
        assertEquals(EditProfileEffect.ShowToast("Kode pos hanya boleh angka", true), effects.single())
    }

    /** A `GENERAL` account has no address to be inconsistent, and no profile block to send. */
    @Test
    fun `a general account skips the address rules entirely`() = runTest {
        val vm = loaded(generalUser())

        vm.saveAllChanges()
        advanceUntilIdle()

        val request = users.updateCalls.single()
        assertEquals(UserType.GENERAL, request.type)
        assertEquals(UpdateUserProfile.General, request.profile)
    }

    @Test
    fun `saving before the profile has loaded does nothing`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        vm.saveAllChanges()
        advanceUntilIdle()

        assertEquals(0, users.updateCalls.size)
    }

    // ---- discard ----

    @Test
    fun `discarding puts every field back the way it was loaded`() = runTest {
        val vm = loaded(currentUser(profile = studentProfile(address = fullAddress, guardianName = "Siti")))
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")
        vm.saveField()
        vm.selectLocation(LocationLevel.PROVINCE, malaysiaAsProvince())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.hasAnyPendingChanges)

        vm.discardAllChanges()

        val state = vm.uiState.value
        assertEquals("Membaca", state.profileFields.first { it.id == "hobby" }.value)
        assertEquals(kaltim, state.selectedAddress?.province)
        assertEquals(samarinda, state.selectedAddress?.regency)
        assertTrue(state.isGuardianEnabled)
        assertFalse(state.hasAnyPendingChanges)
    }

    @Test
    fun `discarding before the profile has loaded does nothing`() = runTest {
        users.currentUserAnswer = { Resource.Error("Masalah koneksi internet") }
        val vm = viewModel()
        advanceUntilIdle()

        vm.discardAllChanges()

        assertTrue(vm.uiState.value.profileFields.isEmpty())
    }

    // ---- the crop dialog's own state ----

    @Test
    fun `dismissing the crop dialog closes it and drops the bitmap`() = runTest {
        val vm = loaded()

        vm.dismissCropDialog()

        assertFalse(vm.uiState.value.isCropDialogVisible)
        assertNull(vm.uiState.value.tempCropBitmap)
    }

    @Test
    fun `clearToasts is the screen's no-op`() = runTest {
        val vm = loaded()
        val before = vm.uiState.value

        vm.clearToasts()

        assertEquals(before, vm.uiState.value)
    }

    // ---- helpers ----

    /** A province from another country, used only to move the cascade off its loaded value. */
    private fun malaysiaAsProvince() = com.android.core.common.user.model.LocationItem("16", "Sumatera Selatan")

    private fun viewModel() = EditProfileViewModel(
        getCurrentUserUseCase = GetCurrentUserUseCase(users),
        updateCurrentUserUseCase = UpdateCurrentUserUseCase(users),
        uploadImageUseCase = UploadImageUseCase(users),
        sessionRepository = session,
        getProvincesUseCase = GetProvincesUseCase(locations),
        getRegenciesUseCase = GetRegenciesUseCase(locations),
        getDistrictsUseCase = GetDistrictsUseCase(locations),
        getVillagesUseCase = GetVillagesUseCase(locations),
        getCountriesUseCase = GetCountriesUseCase(locations),
    )

    private fun TestScope.loaded(user: CurrentUser = currentUser()): EditProfileViewModel {
        users.currentUserAnswer = { Resource.Success(user) }
        val vm = viewModel()
        advanceUntilIdle()
        return vm
    }
}
