package com.android.data.mapper

import com.android.data.source.remote.dto.deserializer.ResultDeserializer
import com.android.data.source.remote.dto.request.AddressRequest
import com.android.data.source.remote.dto.request.CurrentUserRequest
import com.android.data.source.remote.dto.request.FatherRequest
import com.android.data.source.remote.dto.request.GuardianRequest
import com.android.data.source.remote.dto.request.LocationItemRequest
import com.android.data.source.remote.dto.request.LocationRequest
import com.android.data.source.remote.dto.request.MotherRequest
import com.android.data.source.remote.dto.request.ProfileRequest
import com.android.data.source.remote.dto.request.UserRequest
import com.android.data.source.remote.dto.response.Result
import com.android.data.source.remote.serializer.PatchableAwareSerializer
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.model.currentuser.UpdateCurrentUserRequest
import com.android.domain.model.currentuser.UpdateUserAddress
import com.android.domain.model.currentuser.UpdateUserLocation
import com.android.domain.model.currentuser.UpdateUserProfile
import com.android.domain.model.currentuser.UserType
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCurrentUserMapperTest {

    private val gson = GsonBuilder()
        .registerTypeAdapter(Result::class.java, ResultDeserializer())
        .registerTypeAdapter(CurrentUserRequest::class.java, PatchableAwareSerializer<CurrentUserRequest>())
        .registerTypeAdapter(ProfileRequest::class.java, PatchableAwareSerializer<ProfileRequest>())
        .registerTypeAdapter(AddressRequest::class.java, PatchableAwareSerializer<AddressRequest>())
        .registerTypeAdapter(LocationItemRequest::class.java, PatchableAwareSerializer<LocationItemRequest>())
        .registerTypeAdapter(LocationRequest::class.java, PatchableAwareSerializer<LocationRequest>())
        .registerTypeAdapter(FatherRequest::class.java, PatchableAwareSerializer<FatherRequest>())
        .registerTypeAdapter(MotherRequest::class.java, PatchableAwareSerializer<MotherRequest>())
        .registerTypeAdapter(GuardianRequest::class.java, PatchableAwareSerializer<GuardianRequest>())
        .registerTypeAdapter(UserRequest::class.java, PatchableAwareSerializer<UserRequest>())
        .create()

    @Test
    fun `unset fields are absent from JSON`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                phone = "628123456789"
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertTrue("phone should be present", json.has("phone"))
        assertEquals("628123456789", json.get("phone").asString)
        assertFalse("nisn should be absent (Unset)", json.has("nisn"))
        assertFalse("nik should be absent (Unset)", json.has("nik"))
        assertFalse("father should be absent (Unset)", json.has("father"))
        assertFalse("mother should be absent (Unset)", json.has("mother"))
        assertFalse("guardian should be absent (Unset)", json.has("guardian"))
        assertFalse("nuptk should be absent (Unset)", json.has("nuptk"))
    }

    @Test
    fun `null in-scope fields are sent as JSON null`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                phone = null,
                hobby = null,
                birthPlace = null
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertTrue("phone should be present", json.has("phone"))
        assertTrue("phone should be null", json.get("phone").isJsonNull)
        assertTrue("hobby should be present", json.has("hobby"))
        assertTrue("hobby should be null", json.get("hobby").isJsonNull)
        assertTrue("birthPlace should be present", json.has("birthPlace"))
        assertTrue("birthPlace should be null", json.get("birthPlace").isJsonNull)
    }

    @Test
    fun `non-null in-scope fields are serialized as their values`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                phone = "628123456789",
                hobby = "Membaca",
                height = 170,
                hasFormalPaud = true
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertEquals("628123456789", json.get("phone").asString)
        assertEquals("Membaca", json.get("hobby").asString)
        assertEquals(170, json.get("height").asInt)
        assertEquals(true, json.get("hasFormalPaud").asBoolean)
    }

    @Test
    fun `address location fields send null when cleared`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                address = UpdateUserAddress(
                    province = null,
                    city = null,
                    district = null,
                    village = null,
                    street = "Jl. Melati",
                    postalCode = null
                )
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val addressJson = gson.toJsonTree(
            (dto.profile?.address as? com.android.data.source.remote.dto.request.Patchable.Value<*>)?.value
        ).asJsonObject

        assertTrue("province should be present", addressJson.has("province"))
        assertTrue("province should be null", addressJson.get("province").isJsonNull)
        assertTrue("city should be present", addressJson.has("city"))
        assertTrue("city should be null", addressJson.get("city").isJsonNull)
        assertTrue("district should be present", addressJson.has("district"))
        assertTrue("district should be null", addressJson.get("district").isJsonNull)
        assertTrue("village should be present", addressJson.has("village"))
        assertTrue("village should be null", addressJson.get("village").isJsonNull)
        assertEquals("Jl. Melati", addressJson.get("street").asString)
        assertTrue("postalCode should be present", addressJson.has("postalCode"))
        assertTrue("postalCode should be null", addressJson.get("postalCode").isJsonNull)
    }

    @Test
    fun `address location fields send objects when set`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                address = UpdateUserAddress(
                    province = LocationItem(code = "32", name = "Jawa Barat"),
                    city = LocationItem(code = "3204", name = "Bandung"),
                    district = null,
                    village = null
                )
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val addressJson = gson.toJsonTree(
            (dto.profile?.address as? com.android.data.source.remote.dto.request.Patchable.Value<*>)?.value
        ).asJsonObject

        val provinceJson = addressJson.getAsJsonObject("province")
        assertEquals("32", provinceJson.get("code").asString)
        assertEquals("Jawa Barat", provinceJson.get("name").asString)

        val cityJson = addressJson.getAsJsonObject("city")
        assertEquals("3204", cityJson.get("code").asString)
        assertEquals("Bandung", cityJson.get("name").asString)

        assertTrue("district should be null (cleared)", addressJson.get("district").isJsonNull)
        assertTrue("village should be null (cleared)", addressJson.get("village").isJsonNull)
    }

    @Test
    fun `no address is sent when address domain is null`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                phone = "628123456789",
                address = null
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertFalse("address key should be absent when domain address is null", json.has("address"))
    }

    @Test
    fun `teacher out-of-scope fields are absent`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.TEACHER,
            profile = UpdateUserProfile.Teacher(
                phone = "628111",
                nationality = "ID"
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertTrue(json.has("phone"))
        assertTrue(json.has("nationality"))
        assertFalse("nisn should be absent for teacher", json.has("nisn"))
        assertFalse("nipd should be absent for teacher", json.has("nipd"))
        assertFalse("hobby should be absent for teacher", json.has("hobby"))
        assertFalse("dream should be absent for teacher", json.has("dream"))
        assertFalse("kpsPkh should be absent for teacher", json.has("kpsPkh"))
    }
}
