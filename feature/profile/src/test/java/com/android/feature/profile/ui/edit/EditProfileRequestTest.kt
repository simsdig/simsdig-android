package com.android.feature.profile.ui.edit

import com.android.core.common.Resource
import com.android.core.common.user.GetCurrentUserUseCase
import com.android.core.common.user.UpdateCurrentUserUseCase
import com.android.core.common.user.UploadImageUseCase
import com.android.core.common.user.editor.profileFieldIdForServerPath
import com.android.core.common.user.location.GetCountriesUseCase
import com.android.core.common.user.location.GetDistrictsUseCase
import com.android.core.common.user.location.GetProvincesUseCase
import com.android.core.common.user.location.GetRegenciesUseCase
import com.android.core.common.user.location.GetVillagesUseCase
import com.android.core.common.user.mapper.UpdateCurrentUserMapper
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserType
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.android.feature.profile.FakeLocationRepository
import com.android.feature.profile.FakeUserRepository
import com.android.feature.profile.airPutih
import com.android.feature.profile.currentUser
import com.android.feature.profile.indonesia
import com.android.feature.profile.kaltim
import com.android.feature.profile.samarinda
import com.android.feature.profile.samarindaUlu
import com.android.feature.profile.staffProfile
import com.android.feature.profile.studentProfile
import com.android.feature.profile.teacherProfile
import com.android.feature.profile.userInfo
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The body `PATCH /users/me` really gets from Edit Profil. The server stores a null for every key it
 * is sent, so a key without an input on screen erases a value nobody touched (SG-753).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileRequestTest {

    private val dispatcher = StandardTestDispatcher()
    private val users = FakeUserRepository()
    private val locations = FakeLocationRepository()

    /** As `NetworkModule` builds it, without `serializeNulls()`. */
    private val gson = GsonBuilder().registerTypeAdapterFactory(PatchableTypeAdapterFactory()).create()

    private val address = UserAddress(
        province = kaltim,
        regency = samarinda,
        district = samarindaUlu,
        village = airPutih,
        street = "Jl. Merdeka",
        rt = "001",
        rw = "002",
        country = indonesia,
        postalCode = "75123",
    )

    private val ayah = ParentInfo(
        name = "Ahmad",
        nik = null,
        birthPlace = null,
        birthDate = null,
        education = null,
        occupation = null,
        income = null,
        phone = null,
        specialNeeds = emptyList(),
    )

    private val student = studentProfile(address = address, father = ayah, guardianName = "Siti").copy(
        skhun = "DN-17 0012345",
        seniorHighSchool = "SMAN 1 Samarinda",
        hasFormalPaud = true,
        hasNonFormalPaud = false,
        kpsPkh = true,
        kip = true,
        pip = true,
        registrationType = "NEW",
        entryDate = "2024-07-15",
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `no role sends a key its form has no input for`() = runTest {
        val photo = userInfo(image = "core/avatars/u1.jpg")
        val withoutInput = listOf(
            currentUser(user = photo, profile = student),
            currentUser(user = photo, profile = teacherProfile(address = address), type = UserType.TEACHER),
            currentUser(user = photo, profile = staffProfile(address = address), type = UserType.STAFF),
        ).associate { user ->
            val vm = loaded(user)
            val body = saved(vm)
            val inputs = vm.uiState.value.profileFields.map { it.id }.toSet()
            val sent = listOf("profile", "user").flatMap { leafPaths(body.getAsJsonObject(it), it) }
            assertTrue("${user.type} sends its phone", "profile.phone" in sent)
            user.type to sent.filterNot { inputFor(it) in inputs }
        }

        val none = emptyList<String>()
        assertEquals(mapOf(UserType.STUDENT to none, UserType.TEACHER to none, UserType.STAFF to none), withoutInput)
    }

    @Test
    fun `changing the hobby leaves the school record out of the request`() = runTest {
        val vm = loaded(currentUser(profile = student))
        vm.selectField("hobby")
        vm.updateFieldValue("Memancing")
        vm.saveField()

        val profile = saved(vm).getAsJsonObject("profile")

        assertEquals("Memancing", profile.get("hobby").asString)
        listOf(
            "skhun", "seniorHighSchool", "hasFormalPaud", "hasNonFormalPaud",
            "kpsPkh", "kip", "pip", "registrationType", "entryDate",
        ).forEach { assertFalse("$it must not be sent", profile.has(it)) }
    }

    @Test
    fun `a cleared field is sent as null, in the profile and in the address`() = runTest {
        val vm = loaded(currentUser(profile = student))
        clear(vm, "hobby", "address_street")

        val profile = saved(vm).getAsJsonObject("profile")

        assertTrue(profile.get("hobby").isJsonNull)
        assertTrue(profile.getAsJsonObject("address").get("street").isJsonNull)
        assertEquals("75123", profile.getAsJsonObject("address").get("postalCode").asString)
    }

    @Test
    fun `clearing the last value of a parent or wali clears the stored block`() = runTest {
        val vm = loaded(currentUser(profile = student))
        clear(vm, "father_name", "guardian_name", "guardian_phone")

        val profile = saved(vm).getAsJsonObject("profile")

        listOf("father", "guardian").forEach { block ->
            val json = profile.getAsJsonObject(block)
            assertTrue("$block carries its name", json.has("name"))
            assertTrue("$block is all null", json.entrySet().all { it.value.isJsonNull })
        }
    }

    @Test
    fun `a parent block that held nothing stays out of the request`() = runTest {
        val empty = ayah.copy(name = null)
        val vm = loaded(currentUser(profile = student.copy(father = empty, mother = null, guardian = null)))
        vm.toggleGuardian()

        val profile = saved(vm).getAsJsonObject("profile")

        listOf("father", "mother", "guardian").forEach { assertFalse(it, profile.has(it)) }
    }

    @Test
    fun `a wali switched off stays out even when its fields were cleared first`() = runTest {
        val vm = loaded(currentUser(profile = student))
        clear(vm, "guardian_name", "guardian_phone")
        vm.toggleGuardian()

        assertFalse(saved(vm).getAsJsonObject("profile").has("guardian"))
    }

    // ---- Nama Panggilan, which the server reads from `user` (SG-757) ----

    @Test
    fun `a changed nickname is sent in the user object, and not in the profile`() = runTest {
        val vm = loaded(currentUser(profile = student))
        change(vm, "nickname", "Adi")

        val body = saved(vm)

        assertEquals("Adi", body.getAsJsonObject("user").get("nickname")?.asString)
        assertFalse("the server drops it there", body.getAsJsonObject("profile").has("nickname"))
    }

    @Test
    fun `a cleared nickname is sent as null in the user object`() = runTest {
        val vm = loaded(currentUser(profile = student))
        clear(vm, "nickname")

        val user = saved(vm).getAsJsonObject("user")

        assertTrue("an absent key would keep the old nickname", user.has("nickname"))
        assertTrue(user.get("nickname").isJsonNull)
    }

    @Test
    fun `changing another field does not send the nickname`() = runTest {
        listOf("Budi", null, "-").forEach { stored ->
            val vm = loaded(currentUser(user = userInfo(nickname = stored), profile = student))
            change(vm, "hobby", "Memancing")

            val body = saved(vm)

            assertFalse("$stored in user", body.getAsJsonObject("user").has("nickname"))
            assertFalse("$stored in profile", body.getAsJsonObject("profile").has("nickname"))
        }
    }

    @Test
    fun `a teacher and a staff member never send a nickname`() = runTest {
        listOf(
            currentUser(user = userInfo(nickname = "Budi"), profile = teacherProfile(), type = UserType.TEACHER),
            currentUser(user = userInfo(nickname = "Budi"), profile = staffProfile(), type = UserType.STAFF),
        ).forEach { user ->
            val vm = loaded(user)
            change(vm, "birthPlace", "Balikpapan")

            val body = saved(vm)

            assertEquals("Balikpapan", body.getAsJsonObject("profile").get("birthPlace").asString)
            assertFalse("${user.type} in user", body.getAsJsonObject("user").has("nickname"))
            assertFalse("${user.type} in profile", body.getAsJsonObject("profile").has("nickname"))
        }
    }

    @Test
    fun `after a save the form shows the stored nickname, and the next save leaves it alone`() = runTest {
        val before = currentUser(profile = student)
        val vm = loaded(before)
        // Stores what Core stores: `user.nickname` without the spaces around it, and nothing from `profile`.
        users.currentUserAnswer = {
            val sent = users.updateCalls.firstOrNull()
                ?.let { gson.toJsonTree(UpdateCurrentUserMapper.toRequest(it)).asJsonObject.getAsJsonObject("user") }
                ?.get("nickname")?.asString?.trim()
            Resource.Success(before.copy(user = before.user.copy(nickname = sent ?: before.user.nickname)))
        }
        change(vm, "nickname", "Adi ")

        saved(vm)

        assertEquals("Adi", vm.uiState.value.profileFields.single { it.id == "nickname" }.value)

        change(vm, "hobby", "Memancing")
        assertFalse(saved(vm).getAsJsonObject("user").has("nickname"))
    }

    // ---- helpers ----

    private fun leafPaths(json: JsonObject, path: String): List<String> = json.entrySet().flatMap { (key, value) ->
        val isWilayah = value.isJsonObject && value.asJsonObject.has("code")
        if (value.isJsonObject && !isWilayah) leafPaths(value.asJsonObject, "$path.$key") else listOf("$path.$key")
    }

    /** The server keeps the number of siblings in two columns that share one input. */
    private fun inputFor(path: String): String? =
        if (path == "profile.numberOfSiblings") "siblings" else profileFieldIdForServerPath(path)

    private fun change(vm: EditProfileViewModel, fieldId: String, value: String) {
        vm.selectField(fieldId)
        vm.updateFieldValue(value)
        vm.saveField()
    }

    private fun clear(vm: EditProfileViewModel, vararg fieldIds: String) = fieldIds.forEach {
        vm.selectField(it)
        vm.clearActiveField()
    }

    private fun TestScope.saved(vm: EditProfileViewModel): JsonObject {
        users.updateCalls.clear()
        vm.saveAllChanges()
        advanceUntilIdle()
        return gson.toJsonTree(UpdateCurrentUserMapper.toRequest(users.updateCalls.single())).asJsonObject
    }

    private fun TestScope.loaded(user: CurrentUser): EditProfileViewModel {
        users.currentUserAnswer = { Resource.Success(user) }
        val vm = EditProfileViewModel(
            getCurrentUserUseCase = GetCurrentUserUseCase(users),
            updateCurrentUserUseCase = UpdateCurrentUserUseCase(users),
            uploadImageUseCase = UploadImageUseCase(users),
            sessionRepository = mockk(relaxed = true),
            getProvincesUseCase = GetProvincesUseCase(locations),
            getRegenciesUseCase = GetRegenciesUseCase(locations),
            getDistrictsUseCase = GetDistrictsUseCase(locations),
            getVillagesUseCase = GetVillagesUseCase(locations),
            getCountriesUseCase = GetCountriesUseCase(locations),
        )
        advanceUntilIdle()
        return vm
    }
}
