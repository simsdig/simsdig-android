package com.android.core.common.user.mapper

import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateUserAddress
import com.android.core.common.user.model.UpdateUserLocation
import com.android.core.common.user.model.UpdateUserProfile
import com.android.core.common.user.model.UserType
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCurrentUserMapperTest {

    private val gson = GsonBuilder()
        .serializeNulls()
        .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
        .create()

    // Mirrors the REAL production Gson (`core:network` `NetworkModule`), which does NOT call
    // `.serializeNulls()`. The tests above use a separate `.serializeNulls()` Gson and would not
    // have caught the "type" field silently vanishing in actual network requests.
    private val prodGson = GsonBuilder()
        .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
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
            (dto.profile?.address as? com.android.core.common.user.remote.dto.request.Patchable.Value<*>)?.value
        ).asJsonObject

        assertTrue("province should be present", addressJson.has("province"))
        assertTrue("province should be null", addressJson.get("province").isJsonNull)
        assertTrue("regency should be present", addressJson.has("regency"))
        assertTrue("regency should be null", addressJson.get("regency").isJsonNull)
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
            (dto.profile?.address as? com.android.core.common.user.remote.dto.request.Patchable.Value<*>)?.value
        ).asJsonObject

        val provinceJson = addressJson.getAsJsonObject("province")
        assertEquals("32", provinceJson.get("code").asString)
        assertEquals("Jawa Barat", provinceJson.get("name").asString)

        val cityJson = addressJson.getAsJsonObject("regency")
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

    @Test
    fun `GENERAL role sends type as literal null, not omitted, under the production Gson config`() {
        val request = UpdateCurrentUserRequest(type = UserType.GENERAL)

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = prodGson.toJsonTree(dto).asJsonObject

        assertTrue("type key must be present so the backend's oneOf discriminator can match the " +
            "Basic-profile branch", json.has("type"))
        assertTrue("type must be JSON null for GENERAL", json.get("type").isJsonNull)
        assertFalse("profile must be absent for GENERAL (no student/teacher/staff profile)", json.has("profile"))
    }

    @Test
    fun `STUDENT TEACHER STAFF still send their literal type string under the production Gson config`() {
        listOf(UserType.STUDENT to "STUDENT", UserType.TEACHER to "TEACHER", UserType.STAFF to "STAFF")
            .forEach { (type, expected) ->
                val request = UpdateCurrentUserRequest(
                    type = type,
                    profile = when (type) {
                        UserType.STUDENT -> UpdateUserProfile.Student()
                        UserType.TEACHER -> UpdateUserProfile.Teacher()
                        else -> UpdateUserProfile.Staff()
                    }
                )

                val dto = UpdateCurrentUserMapper.toRequest(request)
                val json = prodGson.toJsonTree(dto).asJsonObject

                assertEquals(expected, json.get("type").asString)
            }
    }
}
