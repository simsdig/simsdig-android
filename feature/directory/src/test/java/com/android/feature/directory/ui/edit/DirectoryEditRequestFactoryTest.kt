package com.android.feature.directory.ui.edit

import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldIcon
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.android.feature.directory.domain.model.DirectoryKind
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryEditRequestFactoryTest {

    /** Mirrors `NetworkModule`'s Gson: the adapter factory registered, `serializeNulls` off. */
    private val gson = GsonBuilder()
        .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
        .create()

    // ---- nothing touched ----

    @Test
    fun `an untouched form reports no changes and assembles an empty body`() {
        val factory = factory(values = mapOf("hobby" to "Membaca", "nickname" to "Adi"))

        assertFalse(factory.hasChanges())
        assertEquals(emptyList<String>(), factory.changedFieldIds())

        val request = factory.build()
        assertNull("nothing was touched, so there is no user block", request.user)
        assertNull("nothing was touched, so there is no profile block", request.profile)
    }

    @Test
    fun `the discriminator is always present, and is the person's own kind`() {
        val json = factory(kind = DirectoryKind.TEACHER, values = mapOf("hobby" to "Membaca")).json()

        assertTrue("Core discriminates the body on type; omitting it fails the whole parse", json.has("type"))
        assertEquals("TEACHER", json.get("type").asString)
    }

    // ---- one field, and nothing else ----

    @Test
    fun `a single touched leaf sends that field and nothing else`() {
        val factory = factory(
            values = mapOf("hobby" to "Memancing", "nickname" to "Adi", "birthPlace" to "Samarinda"),
            baseline = mapOf("hobby" to "Membaca", "nickname" to "Adi", "birthPlace" to "Samarinda"),
        )

        assertTrue(factory.hasChanges())
        assertEquals(listOf("hobby"), factory.changedFieldIds())

        val profile = factory.json().getAsJsonObject("profile")
        assertEquals(
            "an admin editing one column must not restate the other forty",
            setOf("hobby"),
            profile.keySet(),
        )
        assertEquals("Memancing", profile.get("hobby").asString)
    }

    @Test
    fun `an untouched account block is absent rather than empty`() {
        val json = factory(
            values = mapOf("hobby" to "Memancing", "name" to "Budi"),
            baseline = mapOf("hobby" to "Membaca", "name" to "Budi"),
        ).json()

        assertFalse("no account field was touched", json.has("user"))
    }

    // ---- the clear case, asserted where it broke before ----

    @Test
    fun `clearing a field survives into the serialised JSON as a literal null`() {
        val factory = factory(
            values = mapOf("hobby" to ""),
            baseline = mapOf("hobby" to "Membaca"),
        )

        assertEquals(Patchable.Null, factory.build().profile?.hobby)

        val profile = factory.json().getAsJsonObject("profile")
        assertTrue("the key must reach the wire — omitting it is 'leave as is', not 'erase'", profile.has("hobby"))
        assertTrue("and it must be a literal null", profile.get("hobby").isJsonNull)
    }

    @Test
    fun `a cleared account field is a null too, and its siblings stay away`() {
        val json = factory(
            values = mapOf("secondaryEmail" to "", "name" to "Budi"),
            baseline = mapOf("secondaryEmail" to "budi@sekolah.id", "name" to "Budi"),
        ).json()

        val user = json.getAsJsonObject("user")
        assertTrue(user.has("secondaryEmail"))
        assertTrue(user.get("secondaryEmail").isJsonNull)
        assertFalse("name did not change", user.has("name"))
    }

    /** The server reads the nickname from `user`, and drops it from `profile` (SG-757). */
    @Test
    fun `a changed nickname is sent in the account block alone`() {
        val json = factory(
            values = mapOf("nickname" to "Adi", "secondaryEmail" to "", "hobby" to "Membaca"),
            baseline = mapOf("nickname" to "Budi", "secondaryEmail" to "", "hobby" to "Membaca"),
        ).json()

        assertEquals(setOf("nickname"), json.getAsJsonObject("user")?.keySet())
        assertEquals("Adi", json.getAsJsonObject("user").get("nickname").asString)
        assertFalse("nothing in the profile changed", json.has("profile"))
    }

    @Test
    fun `a cleared nickname is a null in the account block`() {
        val json = factory(
            values = mapOf("nickname" to ""),
            baseline = mapOf("nickname" to "Budi"),
        ).json()

        assertEquals(setOf("nickname"), json.getAsJsonObject("user")?.keySet())
        assertTrue(json.getAsJsonObject("user").get("nickname").isJsonNull)
        assertFalse(json.has("profile"))
    }

    @Test
    fun `another account field is sent without the nickname nobody touched`() {
        val json = factory(
            values = mapOf("name" to "Budi Santoso", "nickname" to "Budi"),
            baseline = mapOf("name" to "Budi", "nickname" to "Budi"),
        ).json()

        assertEquals(setOf("name"), json.getAsJsonObject("user").keySet())
    }

    /**
     * `name` and `email` are non-null columns server-side, so blanking them is a rejection rather
     * than a clear — the factory withholds the key instead of sending a null Core would refuse.
     */
    @Test
    fun `blanking a required account column is withheld, not sent as null`() {
        val json = factory(
            values = mapOf("name" to "", "email" to "", "hobby" to "Memancing"),
            baseline = mapOf("name" to "Budi", "email" to "budi@sekolah.id", "hobby" to "Membaca"),
        ).json()

        val user = json.getAsJsonObject("user")
        assertFalse("blanking name is a rejection server-side, not a clear", user.has("name"))
        assertFalse("blanking email is a rejection server-side, not a clear", user.has("email"))
    }

    @Test
    fun `an edited name reaches the account block`() {
        val json = factory(
            values = mapOf("name" to "Budi Santoso", "emailVerified" to "true"),
            baseline = mapOf("name" to "Budi", "emailVerified" to "false"),
        ).json()

        val user = json.getAsJsonObject("user")
        assertEquals("Budi Santoso", user.get("name").asString)
        assertEquals(true, user.get("emailVerified").asBoolean)
    }

    // ---- derived fields ----

    @Test
    fun `the two code-backed fields are derived and never count as typed edits`() {
        val factory = factory(values = mapOf("hobby" to "Membaca"))

        assertTrue(factory.isDerivedField("nationality"))
        assertTrue(factory.isDerivedField("address_country"))
        assertFalse(factory.isDerivedField("hobby"))
        assertFalse(factory.isDerivedField("nickname"))
        assertFalse(factory.isDerivedField("address_street"))
    }

    /**
     * Both render a *name* resolved from a code, and that name appears on its own the moment the
     * country list finishes loading — a rebuild, not an edit.
     */
    @Test
    fun `a country name resolving after load is not a change`() {
        val factory = factory(
            values = mapOf("nationality" to "Indonesia", "address_country" to "Indonesia"),
            baseline = mapOf("nationality" to "", "address_country" to ""),
            nationality = LocationItem(code = "id", name = "Indonesia"),
            nationalityBaselineCode = "ID",
        )

        assertEquals(emptyList<String>(), factory.changedFieldIds())
        assertFalse("resolving a stored code to its name is not an edit", factory.hasChanges())
    }

    @Test
    fun `picking a different country sends the ISO code, upper-cased`() {
        val factory = factory(
            values = mapOf("nationality" to "Malaysia"),
            baseline = mapOf("nationality" to "Indonesia"),
            nationality = LocationItem(code = "my", name = "Malaysia"),
            nationalityBaselineCode = "ID",
        )

        assertTrue(factory.hasChanges())
        val profile = factory.json().getAsJsonObject("profile")
        assertEquals("MY", profile.get("nationality").asString)
    }

    // ---- changedFieldIds ----

    @Test
    fun `changedFieldIds names exactly what was touched`() {
        val factory = factory(
            values = mapOf(
                "hobby" to "Memancing",
                "dream" to "Pilot",
                "nickname" to "Adi",
                "birthPlace" to "Samarinda",
            ),
            baseline = mapOf(
                "hobby" to "Membaca",
                "dream" to "",
                "nickname" to "Adi",
                "birthPlace" to "Samarinda",
            ),
        )

        assertEquals(setOf("hobby", "dream"), factory.changedFieldIds().toSet())
    }

    /** The editor writes "-" into a read-only empty value; nobody typed it, so it is not an edit. */
    @Test
    fun `the placeholder dash reads as empty, not as a typed character`() {
        val factory = factory(
            values = mapOf("phone" to "-"),
            baseline = mapOf("phone" to ""),
        )

        assertEquals(emptyList<String>(), factory.changedFieldIds())
        assertFalse(factory.hasChanges())
    }

    // ---- typed conversions ----

    @Test
    fun `a phone is stored back in the local form the column holds`() {
        val profile = factory(
            values = mapOf("phone" to "628123456789"),
            baseline = mapOf("phone" to ""),
        ).json().getAsJsonObject("profile")

        assertEquals("08123456789", profile.get("phone").asString)
    }

    @Test
    fun `numbers parse, a cleared number nulls, and unparseable input is withheld`() {
        val cleared = factory(values = mapOf("height" to ""), baseline = mapOf("height" to "170"))
        assertEquals(Patchable.Null, cleared.build().profile?.height)

        val set = factory(values = mapOf("height" to "172"), baseline = mapOf("height" to "170"))
        assertEquals(172, set.json().getAsJsonObject("profile").get("height").asInt)

        // Nothing sensible to send, and the operator's typo must not erase a stored height.
        val junk = factory(
            values = mapOf("height" to "seratus", "hobby" to "Memancing"),
            baseline = mapOf("height" to "170", "hobby" to "Membaca"),
        )
        assertEquals(Patchable.Unset, junk.build().profile?.height)
        assertFalse(
            "an unparseable number is withheld, not sent as a null that would erase the column",
            junk.json().getAsJsonObject("profile").has("height"),
        )
    }

    @Test
    fun `a cleared yes-no answer nulls the column instead of answering no`() {
        val json = factory(values = mapOf("kip" to ""), baseline = mapOf("kip" to "true")).json()

        val profile = json.getAsJsonObject("profile")
        assertTrue(profile.has("kip"))
        assertTrue("'not recorded' and 'recorded as no' are different answers", profile.get("kip").isJsonNull)
    }

    @Test
    fun `a multi-select travels as an array, and emptying it nulls the column`() {
        val filled = factory(
            values = mapOf("specialNeeds" to "TUNANETRA,TUNARUNGU"),
            baseline = mapOf("specialNeeds" to ""),
        ).json().getAsJsonObject("profile")
        assertEquals(
            listOf("TUNANETRA", "TUNARUNGU"),
            filled.getAsJsonArray("specialNeeds").map { it.asString },
        )

        val emptied = factory(
            values = mapOf("specialNeeds" to ""),
            baseline = mapOf("specialNeeds" to "TUNANETRA"),
        ).json().getAsJsonObject("profile")
        assertTrue(emptied.get("specialNeeds").isJsonNull)
    }

    /** Core keeps both columns and rejects them disagreeing; the form shows one input. */
    @Test
    fun `the sibling count is written to both columns Core keeps`() {
        val profile = factory(
            values = mapOf("siblings" to "3"),
            baseline = mapOf("siblings" to "2"),
        ).json().getAsJsonObject("profile")

        assertEquals(3, profile.get("siblings").asInt)
        assertEquals(3, profile.get("numberOfSiblings").asInt)
    }

    // ---- parent partials ----

    @Test
    fun `editing a father's phone does not restate his NIK`() {
        val profile = factory(
            values = mapOf(
                "father_phone" to "628111111111",
                "father_nik" to "6472010101010001",
                "mother_name" to "Siti",
            ),
            baseline = mapOf(
                "father_phone" to "",
                "father_nik" to "6472010101010001",
                "mother_name" to "Siti",
            ),
        ).json().getAsJsonObject("profile")

        assertFalse("ibu was not touched at all", profile.has("mother"))
        val father = profile.getAsJsonObject("father")
        assertEquals(setOf("phone"), father.keySet())
        assertEquals("08111111111", father.get("phone").asString)
    }

    /** Core fills a list missing from a parent block with an empty one, so leaving it out erases it. */
    @Test
    fun `changing one field of a parent restates the Kebutuhan Khusus it holds`() {
        PARENTS.forEach { parent ->
            val block = parentFactory(parent, "phone" to "628111111111").json()
                .getAsJsonObject("profile").getAsJsonObject(parent)

            assertEquals("$parent sends no other untouched field", setOf("phone", "specialNeeds"), block.keySet())
            assertEquals("08111111111", block.get("phone").asString)
            assertEquals(parent, listOf("HEARING_IMPAIRMENT", "AUTISM"), block.stringList("specialNeeds"))
        }
    }

    @Test
    fun `changing the Kebutuhan Khusus of a parent sends the new list alone`() {
        PARENTS.forEach { parent ->
            val block = parentFactory(parent, "specialNeeds" to "AUTISM").json()
                .getAsJsonObject("profile").getAsJsonObject(parent)

            assertEquals(parent, setOf("specialNeeds"), block.keySet())
            assertEquals(parent, listOf("AUTISM"), block.stringList("specialNeeds"))
        }
    }

    @Test
    fun `clearing the Kebutuhan Khusus of a parent is a null, also next to another change`() {
        PARENTS.forEach { parent ->
            val block = parentFactory(parent, "specialNeeds" to "", "phone" to "628111111111").json()
                .getAsJsonObject("profile").getAsJsonObject(parent)

            assertTrue(parent, block.has("specialNeeds"))
            assertTrue("the stored list must not come back", block.get("specialNeeds").isJsonNull)
        }
    }

    @Test
    fun `a parent nobody touched is not sent, whatever Kebutuhan Khusus it holds`() {
        PARENTS.forEach { parent ->
            assertFalse(parent, parentFactory(parent).hasChanges())
            assertNull(parent, parentFactory(parent).build().profile)
        }

        val stored = PARENTS.associate { "${it}_specialNeeds" to "AUTISM" } + ("father_phone" to "")
        val profile = factory(
            values = stored + ("father_phone" to "628111111111"),
            baseline = stored,
            guardianEnabled = true,
            guardianEnabledBaseline = true,
        ).json().getAsJsonObject("profile")
        assertEquals(setOf("father"), profile.keySet())
    }

    @Test
    fun `the father of a teacher keeps his Kebutuhan Khusus too`() {
        val father = parentFactory("father", "phone" to "628111111111", kind = DirectoryKind.TEACHER).json()
            .getAsJsonObject("profile").getAsJsonObject("father")

        assertEquals(listOf("HEARING_IMPAIRMENT", "AUTISM"), father.stringList("specialNeeds"))
    }

    // ---- the wali switch ----

    @Test
    fun `switching the wali off clears the relation with a null object`() {
        val factory = factory(
            values = mapOf("guardian_name" to "Pak Karim"),
            guardianEnabled = false,
            guardianEnabledBaseline = true,
        )

        assertTrue(factory.hasChanges())
        assertEquals(Patchable.Null, factory.build().profile?.guardian)

        val profile = factory.json().getAsJsonObject("profile")
        assertTrue(profile.has("guardian"))
        assertTrue("turning the switch off erases the block, it does not blank its leaves", profile.get("guardian").isJsonNull)
    }

    @Test
    fun `switching the wali on sends the block even before a leaf is edited`() {
        val factory = factory(
            values = mapOf("guardian_name" to "Pak Karim"),
            baseline = mapOf("guardian_name" to "Pak Karim"),
            guardianEnabled = true,
            guardianEnabledBaseline = false,
        )

        assertTrue(factory.hasChanges())
        assertTrue(factory.json().getAsJsonObject("profile").has("guardian"))
    }

    /** A stored wali without a name opens with the switch off, and its list is still there. */
    @Test
    fun `switching the wali on keeps the Kebutuhan Khusus already stored`() {
        val guardian = factory(
            values = mapOf("guardian_name" to "", "guardian_specialNeeds" to "AUTISM"),
            guardianEnabled = true,
            guardianEnabledBaseline = false,
        ).json().getAsJsonObject("profile").getAsJsonObject("guardian")

        assertEquals(listOf("AUTISM"), guardian.stringList("specialNeeds"))
    }

    @Test
    fun `a wali left as it was is not sent`() {
        val factory = factory(
            values = mapOf("guardian_name" to "Pak Karim"),
            guardianEnabled = true,
            guardianEnabledBaseline = true,
        )

        assertFalse(factory.hasChanges())
        assertNull("an untouched wali leaves nothing to send at all", factory.build().profile)
        assertFalse(factory.json().has("profile"))
    }

    // ---- the address, which travels whole ----

    @Test
    fun `a cascade pick re-sends the whole address, zero-padding RT and RW`() {
        val address = UserAddress(
            province = LocationItem(code = "64", name = "Kalimantan Timur"),
            regency = LocationItem(code = "6472", name = "Samarinda"),
            country = LocationItem(code = "ID", name = "Indonesia"),
        )
        val factory = factory(
            values = mapOf(
                "address_street" to "Jl. Melati",
                "address_rt" to "7",
                "address_rw" to "12",
                "address_postal_code" to "75123",
            ),
            address = address,
            addressDirty = true,
        )

        assertTrue("a picked province is a change even with no field typed into", factory.hasChanges())

        val addressJson = factory.json().getAsJsonObject("profile").getAsJsonObject("address")
        assertEquals("Jl. Melati", addressJson.get("street").asString)
        assertEquals("Core stores RT zero-padded; '7' and '007' must not read as a change", "007", addressJson.get("rt").asString)
        assertEquals("012", addressJson.get("rw").asString)
        assertEquals("64", addressJson.getAsJsonObject("province").get("code").asString)
        assertEquals("6472", addressJson.getAsJsonObject("regency").get("code").asString)
        assertTrue("nothing below kabupaten was picked", addressJson.get("district").isJsonNull)
        assertTrue(addressJson.get("village").isJsonNull)
        assertFalse("this form has no map picker to set a coordinate from", addressJson.has("location"))
    }

    @Test
    fun `typing into a street alone is enough to re-send the address`() {
        val factory = factory(
            values = mapOf("address_street" to "Jl. Melati No. 9"),
            baseline = mapOf("address_street" to "Jl. Melati"),
            address = UserAddress(street = "Jl. Melati"),
        )

        assertTrue(factory.hasChanges())
        val addressJson = factory.json().getAsJsonObject("profile").getAsJsonObject("address")
        assertEquals("Jl. Melati No. 9", addressJson.get("street").asString)
    }

    // ---- helpers ----

    private fun DirectoryEditRequestFactory.json(): JsonObject =
        JsonParser.parseString(gson.toJson(build())).asJsonObject

    private fun JsonObject.stringList(key: String): List<String> = getAsJsonArray(key).map { it.asString }

    /** A [parent] stored with a NIK, a phone and two Kebutuhan Khusus; [edits] is what the admin changed, by leaf. */
    private fun parentFactory(
        parent: String,
        vararg edits: Pair<String, String>,
        kind: DirectoryKind = DirectoryKind.STUDENT,
    ): DirectoryEditRequestFactory {
        val stored = mapOf(
            "${parent}_nik" to "6472010101010001",
            "${parent}_phone" to "08123456789",
            "${parent}_specialNeeds" to "HEARING_IMPAIRMENT,AUTISM",
        )
        return factory(
            kind = kind,
            values = stored + edits.associate { (leaf, value) -> "${parent}_$leaf" to value },
            baseline = stored,
            guardianEnabled = true,
            guardianEnabledBaseline = true,
        )
    }

    /**
     * [values] is what the form shows now; [baseline] what it was loaded with. Leaving [baseline]
     * out means "nothing has been touched", which is the state the screen opens in.
     */
    private fun factory(
        kind: DirectoryKind = DirectoryKind.STUDENT,
        values: Map<String, String>,
        baseline: Map<String, String> = values,
        address: UserAddress? = null,
        addressDirty: Boolean = false,
        nationality: LocationItem? = null,
        nationalityBaselineCode: String? = null,
        addressCountry: LocationItem? = null,
        guardianEnabled: Boolean? = null,
        guardianEnabledBaseline: Boolean? = null,
    ) = DirectoryEditRequestFactory(
        kind = kind,
        fields = values.map { (id, value) ->
            EditProfileField(id = id, label = id, value = value, icon = FieldIcon.PERSON)
        },
        baseline = baseline,
        address = address,
        addressDirty = addressDirty,
        nationality = nationality,
        nationalityBaselineCode = nationalityBaselineCode,
        addressCountry = addressCountry,
        guardianEnabled = guardianEnabled,
        guardianEnabledBaseline = guardianEnabledBaseline,
    )

    private companion object {
        val PARENTS = listOf("father", "mother", "guardian")
    }
}
