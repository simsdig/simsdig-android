package com.android.core.common.user.mapper

import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.UpdateCurrentUserRequest
import com.android.core.common.user.model.UpdateGuardianInfo
import com.android.core.common.user.model.UpdateParentInfo
import com.android.core.common.user.model.UpdateUserAddress
import com.android.core.common.user.model.UpdateUserInfo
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
                height = 170
            )
        )

        val dto = UpdateCurrentUserMapper.toRequest(request)
        val json = gson.toJsonTree(dto.profile).asJsonObject

        assertEquals("628123456789", json.get("phone").asString)
        assertEquals("Membaca", json.get("hobby").asString)
        assertEquals(170, json.get("height").asInt)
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

    // region The nested blocks — where Unset and Null part company

    /**
     * The asymmetry the whole PATCH turns on, in one test and under the **production** Gson config,
     * which is the one that catches a key vanishing.
     *
     * A wilayah column is cleared by sending a literal null, so `province = null` reaches the wire as
     * `"province": null` and the column is emptied. A parent block is not: `father = null` keeps its
     * `Patchable.Unset` default and the key is omitted entirely, which the backend reads as "leave
     * this alone" — and the same goes for `address` itself and for `location` inside it. A parent
     * block is cleared by sending it with every column null.
     */
    @Test
    fun `a cleared wilayah column is a literal null while a cleared block is simply absent`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                father = null,
                mother = null,
                guardian = null,
                address = UpdateUserAddress(
                    street = "Jl. Melati No. 12",
                    province = null,
                    city = null,
                    district = null,
                    village = null,
                    country = null,
                    location = null
                )
            )
        )

        val profileJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile")

        assertFalse("father must be absent so the block is left alone", profileJson.has("father"))
        assertFalse("mother must be absent so the block is left alone", profileJson.has("mother"))
        assertFalse("guardian must be absent so the block is left alone", profileJson.has("guardian"))

        val addressJson = profileJson.getAsJsonObject("address")
        listOf("province", "regency", "district", "village", "country").forEach { column ->
            assertTrue("$column must be present", addressJson.has(column))
            assertTrue("$column must be a literal null so the column is cleared", addressJson.get(column).isJsonNull)
        }
        assertFalse("location must be absent, not null", addressJson.has("location"))
        assertEquals("Jl. Melati No. 12", addressJson.get("street").asString)
    }

    /** The same thing said the other way round: with no address at all, the key never appears. */
    @Test
    fun `an absent address omits its key rather than clearing the address`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(phone = "628123456789", address = null)
        )

        val profileJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile")

        assertFalse(profileJson.has("address"))
        assertEquals("628123456789", profileJson.get("phone").asString)
    }

    @Test
    fun `a father block is sent whole, every column of it`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                father = UpdateParentInfo(
                    name = "Ahmad",
                    nik = "6472010103050001",
                    birthPlace = "Samarinda",
                    birthDate = "1980-03-01",
                    education = "S1",
                    occupation = "TEACHER",
                    income = "3000000",
                    phone = "0812345678",
                    specialNeeds = listOf("VISUAL_IMPAIRMENT")
                )
            )
        )

        val fatherJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("father")

        assertEquals("Ahmad", fatherJson.get("name").asString)
        assertEquals("6472010103050001", fatherJson.get("nik").asString)
        assertEquals("Samarinda", fatherJson.get("birthPlace").asString)
        assertEquals("1980-03-01", fatherJson.get("birthDate").asString)
        assertEquals("S1", fatherJson.get("education").asString)
        assertEquals("TEACHER", fatherJson.get("occupation").asString)
        assertEquals("3000000", fatherJson.get("income").asString)
        assertEquals("0812345678", fatherJson.get("phone").asString)
        assertEquals(1, fatherJson.getAsJsonArray("specialNeeds").size())
        assertEquals("VISUAL_IMPAIRMENT", fatherJson.getAsJsonArray("specialNeeds")[0].asString)
    }

    /**
     * A block that *is* sent carries a null for every column the reader emptied, down to a block
     * with nothing left in it.
     */
    @Test
    fun `a populated block sends a literal null for the columns left empty inside it`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                mother = UpdateParentInfo(name = "Siti", nik = null, phone = null)
            )
        )

        val motherJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("mother")

        assertEquals("Siti", motherJson.get("name").asString)
        assertTrue("nik must be present", motherJson.has("nik"))
        assertTrue("nik must be a literal null so the column is cleared", motherJson.get("nik").isJsonNull)
        assertTrue("phone must be a literal null so the column is cleared", motherJson.get("phone").isJsonNull)
    }

    @Test
    fun `an emptied parent block sends every column as a literal null`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(father = UpdateParentInfo(), guardian = UpdateGuardianInfo())
        )

        val profileJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile")

        listOf("father", "guardian").forEach { block ->
            val json = profileJson.getAsJsonObject(block)
            assertEquals(block, 9, json.size())
            assertTrue(block, json.entrySet().all { it.value.isJsonNull })
        }
    }

    @Test
    fun `the guardian block travels the same way as the parents`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                guardian = UpdateGuardianInfo(
                    name = "Wali",
                    nik = "6472010103050002",
                    education = "SMA/SMK",
                    occupation = "TRADER",
                    income = null
                )
            )
        )

        val guardianJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("guardian")

        assertEquals("Wali", guardianJson.get("name").asString)
        assertEquals("6472010103050002", guardianJson.get("nik").asString)
        assertEquals("SMA/SMK", guardianJson.get("education").asString)
        assertEquals("TRADER", guardianJson.get("occupation").asString)
        assertTrue("income must be a literal null so the column is cleared", guardianJson.get("income").isJsonNull)
    }

    @Test
    fun `a coordinate is sent as latitude and longitude inside the address`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                address = UpdateUserAddress(
                    street = "Jl. Melati No. 12",
                    location = UpdateUserLocation(latitude = -0.502106, longitude = 117.153709)
                )
            )
        )

        val locationJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("address").getAsJsonObject("location")

        assertEquals(-0.502106, locationJson.get("latitude").asDouble, 0.0)
        assertEquals(117.153709, locationJson.get("longitude").asDouble, 0.0)
    }

    /**
     * A half-filled coordinate is sent half-filled: `LocationRequest` holds plain nullable doubles
     * rather than `Patchable`, so a null one is dropped by the serializer's "omit non-Patchable
     * null" rule and only the half that was set arrives.
     */
    @Test
    fun `a half-filled coordinate sends only the half that was set`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                address = UpdateUserAddress(location = UpdateUserLocation(latitude = -0.502106, longitude = null))
            )
        )

        val locationJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("address").getAsJsonObject("location")

        assertEquals(-0.502106, locationJson.get("latitude").asDouble, 0.0)
        assertFalse("a null coordinate half is omitted, not sent as null", locationJson.has("longitude"))
    }

    /**
     * Under the `serializeNulls()` Gson as well, so the two configurations agree — the flag the
     * serializer flips per write is what makes the cleared column survive either way.
     */
    @Test
    fun `both Gson configurations agree on the cleared column and the absent block`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                father = null,
                address = UpdateUserAddress(province = null)
            )
        )
        val dto = UpdateCurrentUserMapper.toRequest(request)

        listOf(gson, prodGson).forEach { serializer ->
            val profileJson = serializer.toJsonTree(dto).asJsonObject.getAsJsonObject("profile")

            assertFalse(profileJson.has("father"))
            assertTrue(profileJson.getAsJsonObject("address").get("province").isJsonNull)
        }
    }

    /**
     * Pinned as it behaves, not as a fix: `UpdateUserProfile.Teacher` and `.Staff` both carry
     * `father` and `mother`, but the teacher and staff mappers never read them, so a parent block
     * set on a tendik profile is silently dropped rather than sent. Only the student PATCH carries
     * parents.
     */
    @Test
    fun `a parent block set on a teacher profile never reaches the wire`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.TEACHER,
            profile = UpdateUserProfile.Teacher(
                phone = "628123456789",
                father = UpdateParentInfo(name = "Ahmad"),
                mother = UpdateParentInfo(name = "Siti")
            )
        )

        val profileJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile")

        assertEquals("628123456789", profileJson.get("phone").asString)
        assertFalse("the teacher mapper does not map father", profileJson.has("father"))
        assertFalse("the teacher mapper does not map mother", profileJson.has("mother"))
    }

    @Test
    fun `every wilayah level is sent as an object when it is set`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            profile = UpdateUserProfile.Student(
                address = UpdateUserAddress(
                    province = LocationItem(code = "64", name = "Kalimantan Timur"),
                    city = LocationItem(code = "6472", name = "Samarinda"),
                    district = LocationItem(code = "647201", name = "Palaran"),
                    village = LocationItem(code = "6472011001", name = "Rawa Makmur"),
                    country = LocationItem(code = "ID", name = "Indonesia")
                )
            )
        )

        val addressJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("profile").getAsJsonObject("address")

        // `city` is `regency` on the wire — the domain name and the API name differ here.
        listOf(
            "province" to ("64" to "Kalimantan Timur"),
            "regency" to ("6472" to "Samarinda"),
            "district" to ("647201" to "Palaran"),
            "village" to ("6472011001" to "Rawa Makmur"),
            "country" to ("ID" to "Indonesia")
        ).forEach { (key, expected) ->
            val level = addressJson.getAsJsonObject(key)
            assertEquals(key, expected.first, level.get("code").asString)
            assertEquals(key, expected.second, level.get("name").asString)
        }
    }

    @Test
    fun `a teacher and a staff address travel the same way as a student one`() {
        val address = UpdateUserAddress(
            street = "Jl. Melati No. 12",
            province = LocationItem(code = "64", name = "Kalimantan Timur"),
            village = null
        )

        listOf(
            UserType.TEACHER to UpdateUserProfile.Teacher(address = address),
            UserType.STAFF to UpdateUserProfile.Staff(address = address)
        ).forEach { (type, profile) ->
            val addressJson = prodGson
                .toJsonTree(UpdateCurrentUserMapper.toRequest(UpdateCurrentUserRequest(type = type, profile = profile)))
                .asJsonObject.getAsJsonObject("profile").getAsJsonObject("address")

            assertEquals(type.name, "Jl. Melati No. 12", addressJson.get("street").asString)
            assertEquals(type.name, "64", addressJson.getAsJsonObject("province").get("code").asString)
            assertTrue(type.name, addressJson.get("village").isJsonNull)
        }
    }

    // endregion

    // region The `user` object

    /**
     * `image` is absent on purpose: the photo has its own endpoint, and resending the one that was
     * loaded would put an older photo back.
     */
    @Test
    fun `the user object carries secondaryEmail and nickname, and never the image`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            user = UpdateUserInfo(secondaryEmail = "budi.pribadi@gmail.com", nickname = "Budi"),
            profile = UpdateUserProfile.Student()
        )

        val json = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
        val userJson = json.getAsJsonObject("user")

        assertEquals("budi.pribadi@gmail.com", userJson.get("secondaryEmail").asString)
        assertEquals("Budi", userJson.get("nickname").asString)
        assertFalse("the photo is not part of this save", userJson.has("image"))
        assertFalse("nickname is sent in user, not in profile", json.getAsJsonObject("profile").has("nickname"))
    }

    @Test
    fun `an empty nickname is a literal null, and one that was not touched is left out`() {
        fun userJson(nickname: String?) = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            user = UpdateUserInfo(nickname = nickname),
            profile = UpdateUserProfile.Student()
        ).let { prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(it)).asJsonObject.getAsJsonObject("user") }

        assertTrue("a null clears the column", userJson("").get("nickname").isJsonNull)
        assertFalse("an absent key leaves the column alone", userJson(null).has("nickname"))
    }

    @Test
    fun `a cleared secondaryEmail is a literal null`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            user = UpdateUserInfo(secondaryEmail = null),
            profile = UpdateUserProfile.Student()
        )

        val userJson = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject
            .getAsJsonObject("user")

        assertTrue("secondaryEmail must be present", userJson.has("secondaryEmail"))
        assertTrue("secondaryEmail must be a literal null so the column is cleared", userJson.get("secondaryEmail").isJsonNull)
    }

    @Test
    fun `no user object is sent at all when there is nothing to change on it`() {
        val request = UpdateCurrentUserRequest(
            type = UserType.STUDENT,
            user = null,
            profile = UpdateUserProfile.Student(phone = "628123456789")
        )

        val json = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject

        assertFalse(json.has("user"))
    }

    /**
     * An account with no role profile still has to send `type` as a literal null for the backend's
     * oneOf discriminator, and it sends an empty `profile` object rather than omitting it — the
     * request is well-formed with nothing in it to change.
     */
    @Test
    fun `a request with no type at all still sends type as a literal null`() {
        val request = UpdateCurrentUserRequest(type = null, profile = UpdateUserProfile.General)

        val json = prodGson.toJsonTree(UpdateCurrentUserMapper.toRequest(request)).asJsonObject

        assertTrue("type key must be present", json.has("type"))
        assertTrue("type must be a literal null", json.get("type").isJsonNull)
        assertEquals(0, json.getAsJsonObject("profile").size())
    }

    // endregion
}
