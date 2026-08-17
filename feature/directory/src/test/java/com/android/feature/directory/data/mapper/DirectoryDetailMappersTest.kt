package com.android.feature.directory.data.mapper

import com.android.core.common.user.model.UserProfile
import com.android.feature.directory.data.remote.dto.DirectoryAccountDto
import com.android.feature.directory.data.remote.dto.DirectoryClassDetailDto
import com.android.feature.directory.data.remote.dto.DirectoryRoleDto
import com.android.feature.directory.domain.model.DirectoryKind
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
class DirectoryDetailMappersTest {

    private val gson = Gson()

    // ---- the account ----

    @Test
    fun `an account that never arrived falls back to the id the route already knew`() {
        val account = (null as DirectoryAccountDto?).toDomain(fallbackId = "user-9")

        assertEquals("user-9", account.id)
        assertEquals("", account.name)
        assertNull(account.email)
        assertNull(account.emailVerified)
        assertTrue(
            "'not told' must not be rendered as 'nonaktif' — that would be worse than useless",
            account.active,
        )
    }

    @Test
    fun `a blank id falls back too, and blank strings read as absent`() {
        val account = DirectoryAccountDto(
            id = "  ",
            name = "Budi",
            nickname = "",
            email = "",
            secondaryEmail = "  ",
            image = "",
        ).toDomain(fallbackId = "user-9")

        assertEquals("user-9", account.id)
        assertEquals("Budi", account.name)
        assertNull(account.nickname)
        assertNull(account.email)
        assertNull(account.secondaryEmail)
        assertNull(account.image)
    }

    @Test
    fun `an account that says it is deactivated is reported as such`() {
        val account = DirectoryAccountDto(id = "user-1", name = "Budi", active = false, emailVerified = true)
            .toDomain(fallbackId = "user-9")

        assertFalse(account.active)
        assertEquals(true, account.emailVerified)
        assertEquals("user-1", account.id)
    }

    // ---- roles ----

    @Test
    fun `a role without an id is dropped, since nothing can be done with it`() {
        assertNull(DirectoryRoleDto(id = null, name = "Operator").toDomain())
        assertNull(DirectoryRoleDto(id = "  ", name = "Operator").toDomain())
    }

    @Test
    fun `a role without a name still renders, under a stand-in`() {
        val role = DirectoryRoleDto(id = "role-1", name = "", color = "  ", icon = "").toDomain()

        assertEquals("role-1", role?.id)
        assertEquals("Tanpa nama", role?.name)
        assertNull("a blank web colour is not a colour to parse", role?.color)
        assertNull(role?.icon)
    }

    @Test
    fun `a complete role keeps its web colour and icon id`() {
        val role = DirectoryRoleDto(id = "role-1", name = "Operator", color = "#3B82F6", icon = "tabler-user").toDomain()

        assertEquals("Operator", role?.name)
        assertEquals("#3B82F6", role?.color)
        assertEquals("tabler-user", role?.icon)
    }

    // ---- the rombel ----

    @Test
    fun `a missing rombel is null, not an empty class`() {
        assertNull((null as DirectoryClassDetailDto?).toDomain())
        assertNull(DirectoryClassDetailDto(id = "").toDomain())
    }

    @Test
    fun `a rombel without a name renders a dash rather than an empty row`() {
        val schoolClass = DirectoryClassDetailDto(id = "class-1", name = "", grade = null, academicYear = " ").toDomain()

        assertEquals("class-1", schoolClass?.id)
        assertEquals("-", schoolClass?.name)
        assertNull(schoolClass?.grade)
        assertNull(schoolClass?.academicYear)
    }

    // ---- the type discriminator ----

    @Test
    fun `the type string resolves whatever case it arrives in`() {
        assertEquals(DirectoryKind.STUDENT, directoryKindOf("STUDENT"))
        assertEquals(DirectoryKind.TEACHER, directoryKindOf("teacher"))
        assertEquals(DirectoryKind.STAFF, directoryKindOf("Staff"))
    }

    /** There is no `type` column — Core derives it from which profile row exists, so null is real. */
    @Test
    fun `an account with no role profile has no kind`() {
        assertNull(directoryKindOf(null))
        assertNull(directoryKindOf(""))
        assertNull(directoryKindOf("GENERAL"))
    }

    // ---- the raw profile object ----

    @Test
    fun `a student profile is read through the shared mapper`() {
        val json = json(
            """
            {
              "id": "stu-1",
              "userId": "user-1",
              "nisn": "0051234567",
              "hobby": "Membaca",
              "height": 170,
              "nationality": "ID"
            }
            """,
        )

        val profile = gson.toUserProfile(DirectoryKind.STUDENT, json)

        assertTrue(profile is UserProfile.Student)
        val student = profile as UserProfile.Student
        assertEquals("stu-1", student.id)
        assertEquals("0051234567", student.nisn)
        assertEquals("Membaca", student.hobby)
        assertEquals(170, student.height)
        assertEquals("ID", student.nationality)
    }

    @Test
    fun `a teacher and a staff profile are read as their own shapes`() {
        val json = json("""{ "id": "p-1", "userId": "user-1", "nip": "1985", "employmentStatus": "PNS" }""")

        val teacher = gson.toUserProfile(DirectoryKind.TEACHER, json)
        assertTrue(teacher is UserProfile.Teacher)
        assertEquals("1985", (teacher as UserProfile.Teacher).nip)

        val staff = gson.toUserProfile(DirectoryKind.STAFF, json)
        assertTrue(staff is UserProfile.Staff)
        assertEquals("PNS", (staff as UserProfile.Staff).employmentStatus)
    }

    @Test
    fun `nothing to read means a general profile, not a failed screen`() {
        assertEquals(UserProfile.General, gson.toUserProfile(DirectoryKind.STUDENT, null))
        assertEquals(
            "the account section above the profile is still worth showing",
            UserProfile.General,
            gson.toUserProfile(null, json("""{ "id": "stu-1" }""")),
        )
    }

    /** A field arriving as the wrong JSON type is the realistic malformation, and it must not throw. */
    @Test
    fun `a profile the mapper cannot read degrades to general`() {
        val json = json("""{ "id": "stu-1", "height": { "unexpected": "object" } }""")

        assertEquals(UserProfile.General, gson.toUserProfile(DirectoryKind.STUDENT, json))
    }

    private fun json(raw: String): JsonObject = JsonParser.parseString(raw.trimIndent()).asJsonObject
}
