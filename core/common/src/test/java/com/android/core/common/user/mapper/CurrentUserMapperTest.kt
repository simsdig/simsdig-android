package com.android.core.common.user.mapper

import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.core.common.user.remote.dto.response.Address
import com.android.core.common.user.remote.dto.response.GetCurrentUserResponse
import com.android.core.common.user.remote.dto.response.Guardian
import com.android.core.common.user.remote.dto.response.LocationDto
import com.android.core.common.user.remote.dto.response.Parent
import com.android.core.common.user.remote.dto.response.Profile
import com.android.core.common.user.remote.dto.response.ProfileStaff
import com.android.core.common.user.remote.dto.response.ProfileStudent
import com.android.core.common.user.remote.dto.response.ProfileTeacher
import com.android.core.common.user.remote.dto.response.Result
import com.android.core.common.user.remote.dto.response.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `GET /api/users/me` is the entry point for every profile surface in the app, and the mapper is
 * where a payload the backend is allowed to send becomes something the UI is allowed to render.
 *
 * `toDomainProfile` — the branch the admin directory drives — is already covered from
 * `:feature:directory`; what these pin is the `/users/me` entry itself, the `?: ""` defaults on the
 * identity, and the two places a partial payload is dropped rather than half-rendered.
 */
class CurrentUserMapperTest {

    // region the entry point

    @Test
    fun `a payload with no result at all maps to nothing`() {
        assertNull(CurrentUserMapper.toDomain(GetCurrentUserResponse(success = true, result = null)))
    }

    /**
     * A `result` with no `user` is refused too: the identity is the one thing every profile surface
     * reads, and there is no sensible placeholder for "who am I".
     */
    @Test
    fun `a result with no user maps to nothing`() {
        assertNull(
            CurrentUserMapper.toDomain(
                GetCurrentUserResponse(success = true, result = Result(type = "STUDENT", user = null)),
            ),
        )
    }

    /**
     * A `profile` that is absent is *not* refused — an account with no role profile attached (an
     * admin, say) is a real account. It becomes [UserProfile.General], which is the branch of
     * `toUserProfile` nothing else reaches.
     */
    @Test
    fun `an account with no role profile is General rather than nothing`() {
        val mapped = CurrentUserMapper.toDomain(
            GetCurrentUserResponse(
                success = true,
                result = Result(type = "GENERAL", user = User(id = "u1", name = "Admin"), profile = null),
            ),
        )

        assertEquals(UserProfile.General, mapped?.profile)
        assertEquals(UserType.GENERAL, mapped?.type)
    }

    @Test
    fun `toDomainProfile answers General for a null profile and maps a present one`() {
        assertEquals(UserProfile.General, CurrentUserMapper.toDomainProfile(null))

        val teacher = CurrentUserMapper.toDomainProfile(
            Profile.Teacher(ProfileTeacher(id = "t1", userId = "u1", rank = "PENATA_MUDA")),
        )

        assertTrue(teacher is UserProfile.Teacher)
        assertEquals("PENATA_MUDA", (teacher as UserProfile.Teacher).rank)
    }

    /**
     * All three role profiles reach the app through this one entry point — a tendik signing in hits
     * `/users/me` exactly as a student does — so each branch of `toUserProfile` is walked from the
     * response shape the endpoint actually returns rather than from the profile alone.
     */
    @Test
    fun `each role profile is recognised from the same users-me payload`() {
        val student = CurrentUserMapper.toDomain(
            usersMe("STUDENT", Profile.Student(ProfileStudent(id = "s1", userId = "u1", nisn = "0051234567"))),
        )
        assertTrue(student?.profile is UserProfile.Student)
        assertEquals("0051234567", (student?.profile as UserProfile.Student).nisn)
        assertEquals(UserType.STUDENT, student?.type)

        val teacher = CurrentUserMapper.toDomain(
            usersMe("TEACHER", Profile.Teacher(ProfileTeacher(id = "t1", userId = "u1", nip = "197001011990031001"))),
        )
        assertTrue(teacher?.profile is UserProfile.Teacher)
        assertEquals("197001011990031001", (teacher?.profile as UserProfile.Teacher).nip)
        assertEquals(UserType.TEACHER, teacher?.type)

        val staff = CurrentUserMapper.toDomain(
            usersMe(
                "STAFF",
                Profile.Staff(
                    ProfileStaff(
                        id = "k1",
                        userId = "u1",
                        nuptk = "1234567890123456",
                        employmentStatus = "HONORER",
                        address = studentAddress(),
                        specialNeeds = listOf("INDIGO", null),
                        father = Parent(name = "Ahmad"),
                        mother = Parent(name = "Siti"),
                    ),
                ),
            ),
        )
        val staffProfile = staff?.profile as UserProfile.Staff
        assertEquals("k1", staffProfile.id)
        assertEquals("u1", staffProfile.userId)
        assertEquals("1234567890123456", staffProfile.nuptk)
        assertEquals("HONORER", staffProfile.employmentStatus)
        assertEquals("Kalimantan Timur", staffProfile.address?.province?.name)
        assertEquals(listOf("INDIGO"), staffProfile.specialNeeds)
        assertEquals("Ahmad", staffProfile.father?.name)
        assertEquals("Siti", staffProfile.mother?.name)
        assertEquals(UserType.STAFF, staff?.type)
    }

    /**
     * The two identity fields fall back to empty rather than staying null on every role, because the
     * edit form addresses a profile by its id and an absent one would post to nowhere.
     */
    @Test
    fun `a role profile with no id of its own still maps to an empty string`() {
        val teacher = CurrentUserMapper.toDomainProfile(Profile.Teacher(ProfileTeacher())) as UserProfile.Teacher
        assertEquals("", teacher.id)
        assertEquals("", teacher.userId)

        val staff = CurrentUserMapper.toDomainProfile(Profile.Staff(ProfileStaff())) as UserProfile.Staff
        assertEquals("", staff.id)
        assertEquals("", staff.userId)

        val student = CurrentUserMapper.toDomainProfile(Profile.Student(ProfileStudent())) as UserProfile.Student
        assertEquals("", student.id)
        assertEquals("", student.userId)
        assertNull("a blank rombel is not a rombel", student.classId)
    }

    // endregion

    // region the identity

    /**
     * The identity is rendered directly into the header, so the string fields fall back to empty
     * rather than staying null. The two flags fall back to `false`: an account whose `active` the
     * payload omitted is treated as not active, which is the safe direction.
     */
    @Test
    fun `a user with nothing filled in still maps to renderable defaults`() {
        val mapped = requireNotNull(
            CurrentUserMapper.toDomain(
                GetCurrentUserResponse(success = true, result = Result(type = "STUDENT", user = User())),
            ),
        )

        assertEquals("", mapped.user.id)
        assertEquals("", mapped.user.name)
        assertEquals("", mapped.user.email)
        assertEquals(false, mapped.user.emailVerified)
        assertEquals(false, mapped.user.active)
        assertNull(mapped.user.nickname)
        assertNull(mapped.user.image)
        assertNull(mapped.user.secondaryEmail)
        assertNull(mapped.user.createdAt)
        assertNull(mapped.user.updatedAt)
    }

    @Test
    fun `a fully populated user is carried across field by field`() {
        val mapped = requireNotNull(
            CurrentUserMapper.toDomain(
                GetCurrentUserResponse(
                    success = true,
                    result = Result(
                        type = "TEACHER",
                        user = User(
                            id = "u1",
                            name = "Budi Santoso",
                            nickname = "Budi",
                            email = "budi@sman1samarinda.sch.id",
                            image = "core/avatars/u1.jpg",
                            emailVerified = true,
                            active = true,
                            secondaryEmail = "budi.pribadi@gmail.com",
                            createdAt = "2026-01-01T00:00:00Z",
                            updatedAt = "2026-08-01T00:00:00Z",
                        ),
                    ),
                ),
            ),
        )

        assertEquals("u1", mapped.user.id)
        assertEquals("Budi Santoso", mapped.user.name)
        assertEquals("Budi", mapped.user.nickname)
        assertEquals("budi@sman1samarinda.sch.id", mapped.user.email)
        assertEquals("core/avatars/u1.jpg", mapped.user.image)
        assertEquals(true, mapped.user.emailVerified)
        assertEquals(true, mapped.user.active)
        assertEquals("budi.pribadi@gmail.com", mapped.user.secondaryEmail)
        assertEquals("2026-01-01T00:00:00Z", mapped.user.createdAt)
        assertEquals("2026-08-01T00:00:00Z", mapped.user.updatedAt)
        assertEquals(UserType.TEACHER, mapped.type)
    }

    // endregion

    // region the address

    @Test
    fun `an address is carried across, wilayah rows included`() {
        val address = requireNotNull(student(address = studentAddress()).address)

        assertEquals("64", address.province?.code)
        assertEquals("Kalimantan Timur", address.province?.name)
        assertEquals("Samarinda", address.regency?.name)
        assertEquals("Palaran", address.district?.name)
        assertEquals("Rawa Makmur", address.village?.name)
        assertEquals("Indonesia", address.country?.name)
        assertEquals("Jl. Melati No. 12", address.street)
        assertEquals("001", address.rt)
        assertEquals("002", address.rw)
        assertEquals("75131", address.postalCode)
    }

    /**
     * A wilayah row missing either half is dropped whole. A province rendered as a code with no name
     * — or a name with no code, which the address form would then fail to re-select — is worse than
     * an address that simply does not show a province.
     */
    @Test
    fun `a half-filled wilayah row drops the whole level rather than showing part of it`() {
        val address = requireNotNull(
            student(
                address = Address(
                    province = LocationDto(code = "64", name = null),
                    regency = LocationDto(code = null, name = "Samarinda"),
                    district = LocationDto(code = "647201", name = "Palaran"),
                    street = "Jl. Melati No. 12",
                ),
            ).address,
        )

        assertNull(address.province)
        assertNull(address.regency)
        assertEquals("647201", address.district?.code)
        assertEquals("Jl. Melati No. 12", address.street)
    }

    @Test
    fun `an account with no address at all keeps a null address`() {
        assertNull(student(address = null).address)
    }

    // endregion

    // region parents and guardian

    @Test
    fun `a parent block is carried across field by field`() {
        val father = requireNotNull(
            student(
                father = Parent(
                    name = "Ahmad",
                    nik = "6472010103050001",
                    birthPlace = "Samarinda",
                    birthDate = "1980-03-01",
                    education = "S1",
                    occupation = "TEACHER",
                    income = "3000000",
                    phone = "0812345678",
                    specialNeeds = listOf("VISUAL_IMPAIRMENT"),
                ),
            ).father,
        )

        assertEquals("Ahmad", father.name)
        assertEquals("6472010103050001", father.nik)
        assertEquals("Samarinda", father.birthPlace)
        assertEquals("1980-03-01", father.birthDate)
        assertEquals("S1", father.education)
        assertEquals("TEACHER", father.occupation)
        assertEquals("3000000", father.income)
        assertEquals("0812345678", father.phone)
        assertEquals(listOf("VISUAL_IMPAIRMENT"), father.specialNeeds)
    }

    /**
     * `specialNeeds` arrives as `List<String?>` because the column has held nulls, and the mapper
     * filters them out — a null rendered into the chip row would read as a blank need.
     */
    @Test
    fun `a null inside specialNeeds is filtered out rather than rendered`() {
        val mapped = student(
            specialNeeds = listOf("AUTISM", null, "HYPERACTIVE"),
            mother = Parent(name = "Siti", specialNeeds = listOf(null, "INDIGO")),
            guardian = Guardian(name = "Wali", specialNeeds = listOf(null)),
        )

        assertEquals(listOf("AUTISM", "HYPERACTIVE"), mapped.specialNeeds)
        assertEquals(listOf("INDIGO"), mapped.mother?.specialNeeds)
        assertEquals(emptyList<String>(), mapped.guardian?.specialNeeds)
    }

    @Test
    fun `a guardian block is carried across and stays null when there is none`() {
        val guardian = requireNotNull(
            student(guardian = Guardian(name = "Wali", nik = "6472010103050002", phone = "0812345679")).guardian,
        )

        assertEquals("Wali", guardian.name)
        assertEquals("6472010103050002", guardian.nik)
        assertEquals("0812345679", guardian.phone)

        assertNull(student().guardian)
        assertNull(student().father)
        assertNull(student().mother)
    }

    // endregion

    // region UserType

    /**
     * Anything the app does not recognise is `GENERAL` — including a null and a lower-case spelling,
     * both of which the backend has sent.
     */
    @Test
    fun `every known type is recognised, in either case`() {
        assertEquals(UserType.STUDENT, UserType.fromString("STUDENT"))
        assertEquals(UserType.TEACHER, UserType.fromString("TEACHER"))
        assertEquals(UserType.STAFF, UserType.fromString("STAFF"))
        assertEquals(UserType.GENERAL, UserType.fromString("GENERAL"))
        assertEquals(UserType.STUDENT, UserType.fromString("student"))
        assertEquals(UserType.TEACHER, UserType.fromString("Teacher"))
    }

    @Test
    fun `an unknown type and a missing one are both GENERAL`() {
        assertEquals(UserType.GENERAL, UserType.fromString(null))
        assertEquals(UserType.GENERAL, UserType.fromString(""))
        assertEquals(UserType.GENERAL, UserType.fromString("ALUMNI"))
        assertEquals(UserType.GENERAL, UserType.fromString("  student  "))
    }

    // endregion

    /** Maps a `/users/me` payload carrying a student profile and returns the mapped profile. */
    private fun student(
        address: Address? = null,
        father: Parent? = null,
        mother: Parent? = null,
        guardian: Guardian? = null,
        specialNeeds: List<String?>? = null,
    ): UserProfile.Student {
        val mapped = requireNotNull(
            CurrentUserMapper.toDomain(
                GetCurrentUserResponse(
                    success = true,
                    result = Result(
                        type = "STUDENT",
                        user = User(id = "u1", name = "Ani"),
                        profile = Profile.Student(
                            ProfileStudent(
                                id = "s1",
                                userId = "u1",
                                address = address,
                                father = father,
                                mother = mother,
                                guardian = guardian,
                                specialNeeds = specialNeeds,
                            ),
                        ),
                    ),
                ),
            ),
        )

        return mapped.profile as UserProfile.Student
    }

    private fun usersMe(type: String, profile: Profile) = GetCurrentUserResponse(
        success = true,
        result = Result(type = type, user = User(id = "u1", name = "Budi"), profile = profile),
    )

    private fun studentAddress() = Address(
        province = LocationDto(code = "64", name = "Kalimantan Timur"),
        regency = LocationDto(code = "6472", name = "Samarinda"),
        district = LocationDto(code = "647201", name = "Palaran"),
        village = LocationDto(code = "6472011001", name = "Rawa Makmur"),
        country = LocationDto(code = "ID", name = "Indonesia"),
        street = "Jl. Melati No. 12",
        rt = "001",
        rw = "002",
        postalCode = "75131",
    )
}
