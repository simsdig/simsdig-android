package com.android.feature.directory.data.mapper

import com.android.feature.directory.data.remote.dto.DirectoryClassDto
import com.android.feature.directory.data.remote.dto.DirectoryListResponse
import com.android.feature.directory.data.remote.dto.DirectoryMeta
import com.android.feature.directory.data.remote.dto.DirectoryPersonnelDto
import com.android.feature.directory.data.remote.dto.DirectoryStudentDto
import com.android.feature.directory.data.remote.dto.DirectoryUserDto
import com.android.feature.directory.domain.model.DirectoryPerson
import com.android.feature.directory.domain.model.Gender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryMappersTest {

    // ---- siswa ----

    @Test
    fun `a fully populated student row maps across`() {
        val person = DirectoryStudentDto(
            id = "stu-1",
            userId = "user-1",
            user = DirectoryUserDto(name = "Budi", image = "avatars/budi.jpg", email = "ignored@x.id"),
            schoolClass = DirectoryClassDto(id = "class-1", name = "X IPA 1"),
            gender = "MALE",
            nisn = "0051234567",
            nipd = "1234",
            birthPlace = "Samarinda",
            nik = "6472010101010001",
        ).toDomain()

        assertEquals("stu-1", person.id)
        assertEquals("user-1", person.userId)
        assertEquals("Budi", person.name)
        assertEquals("avatars/budi.jpg", person.imageUrl)
        assertEquals("class-1", person.classId)
        assertEquals("X IPA 1", person.className)
        assertEquals(Gender.MALE, person.gender)
        assertEquals("0051234567", person.nisn)
        assertEquals("1234", person.nipd)
        assertEquals("6472010101010001", person.nik)
        assertNull("the student select carries no email", person.email)
        assertNull("a student has no NIP", person.nip)
        assertNull("a student has no employment status", person.employmentStatus)
    }

    @Test
    fun `an empty student row degrades to blanks and nulls rather than throwing`() {
        val person = DirectoryStudentDto().toDomain()

        assertEquals("", person.id)
        assertEquals("", person.userId)
        assertEquals("", person.name)
        assertNull(person.imageUrl)
        assertNull(person.gender)
        assertNull(person.classId)
        assertNull(person.className)
        assertNull(person.nisn)
        assertNull(person.birthPlace)
    }

    @Test
    fun `a blank string is absent, not a value to render`() {
        val person = DirectoryStudentDto(
            user = DirectoryUserDto(name = "Budi", image = "   "),
            schoolClass = DirectoryClassDto(id = "class-1", name = ""),
            nisn = "",
            nipd = "  ",
            nik = "",
            birthPlace = "",
        ).toDomain()

        assertNull("a blank image URL would render as a broken avatar", person.imageUrl)
        assertNull(person.className)
        assertNull(person.nisn)
        assertNull(person.nipd)
        assertNull(person.nik)
        assertNull(person.birthPlace)
        assertEquals("the class id itself is kept even when its name is missing", "class-1", person.classId)
    }

    @Test
    fun `gender is matched case-insensitively, and an unknown value is simply absent`() {
        assertEquals(Gender.FEMALE, DirectoryStudentDto(gender = "female").toDomain().gender)
        assertEquals(Gender.MALE, DirectoryStudentDto(gender = "MALE").toDomain().gender)
        assertNull(DirectoryStudentDto(gender = "OTHER").toDomain().gender)
        assertNull(DirectoryStudentDto(gender = null).toDomain().gender)
    }

    // ---- guru & tendik ----

    @Test
    fun `a personnel row keeps the email and NIP a student row does not have`() {
        val person = DirectoryPersonnelDto(
            id = "tea-1",
            userId = "user-2",
            user = DirectoryUserDto(name = "Ibu Sari", email = "sari@sekolah.id"),
            gender = "FEMALE",
            birthPlace = "Balikpapan",
            birthDate = "1985-03-02",
            employmentStatus = "PNS",
            nip = "198503022010012001",
        ).toDomain()

        assertEquals("sari@sekolah.id", person.email)
        assertEquals("198503022010012001", person.nip)
        assertEquals("PNS", person.employmentStatus)
        assertEquals("1985-03-02", person.birthDate)
        assertNull("a personnel row carries no rombel", person.classId)
        assertNull(person.nisn)
    }

    @Test
    fun `an unrecognised employment status still renders as itself`() {
        val person = DirectoryPersonnelDto(employmentStatus = "SOMETHING_NEW").toDomain()

        assertEquals("SOMETHING_NEW", person.employmentStatus)
        assertEquals(
            "the column is free-form in Prisma; an unknown code must not vanish from the row",
            "SOMETHING_NEW",
            person.employmentStatusLabel,
        )
    }

    @Test
    fun `a known employment status renders its Indonesian label`() {
        assertEquals("PNS", DirectoryPersonnelDto(employmentStatus = "PNS").toDomain().employmentStatusLabel)
        assertNull(DirectoryPersonnelDto(employmentStatus = null).toDomain().employmentStatusLabel)
    }

    // ---- pagination ----

    @Test
    fun `meta decides the page when the server sent one`() {
        val page = DirectoryListResponse(
            result = listOf(DirectoryStudentDto(id = "1"), DirectoryStudentDto(id = "2")),
            meta = DirectoryMeta(page = 3, limit = 25, total = 61),
        ).toPage(requestedPage = 3, requestedLimit = 25) { it.toDomain() }

        assertEquals(3, page.page)
        assertEquals(25, page.limit)
        assertEquals(61, page.total)
        assertEquals(listOf("1", "2"), page.people.map { it.id })
        assertTrue("3 × 25 = 75 is past 61, so this is the last page", !page.hasMore)
    }

    /**
     * A malformed envelope must read as "this is the last page". The alternative — assuming there
     * is more — re-requests page 1 forever.
     */
    @Test
    fun `a missing meta falls back to what was asked for, and stops paging`() {
        val page = DirectoryListResponse(
            result = List(25) { DirectoryStudentDto(id = "$it") },
            meta = null,
        ).toPage(requestedPage = 2, requestedLimit = 25) { it.toDomain() }

        assertEquals(2, page.page)
        assertEquals(25, page.limit)
        assertEquals("one full page behind plus what arrived", 50, page.total)
        assertTrue("2 × 25 = 50 is not less than 50", !page.hasMore)
    }

    @Test
    fun `a null result list is an empty page, not a crash`() {
        val page = DirectoryListResponse<DirectoryStudentDto>(result = null, meta = null)
            .toPage(requestedPage = 1, requestedLimit = 25) { it.toDomain() }

        assertEquals(emptyList<DirectoryPerson>(), page.people)
        assertEquals(0, page.total)
        assertTrue(!page.hasMore)
    }

    @Test
    fun `a first page that fills the limit reports more to come`() {
        val page = DirectoryListResponse(
            result = List(25) { DirectoryStudentDto(id = "$it") },
            meta = DirectoryMeta(page = 1, limit = 25, total = 60),
        ).toPage(requestedPage = 1, requestedLimit = 25) { it.toDomain() }

        assertTrue(page.hasMore)
    }
}
