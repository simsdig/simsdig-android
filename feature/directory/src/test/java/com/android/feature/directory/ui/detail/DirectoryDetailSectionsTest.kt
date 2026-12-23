package com.android.feature.directory.ui.detail

import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.feature.directory.directoryAccount
import com.android.feature.directory.studentDetail
import com.android.feature.directory.studentProfile
import com.android.feature.directory.teacherDetail
import com.android.feature.directory.teacherProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
class DirectoryDetailSectionsTest {

    // ---- the account block ----

    @Test
    fun `the account block renders what the record actually says`() {
        val sections = buildDetailSections(
            studentDetail(
                account = directoryAccount(name = "Budi", email = "budi@sekolah.id", emailVerified = true),
            ),
        )

        val account = sections.section("Informasi Akun")
        assertEquals("Budi", account["Nama"])
        assertEquals("budi@sekolah.id", account["Email"])
        assertEquals("Ya", account["Email Terverifikasi"])
        assertEquals("Aktif", account["Status Akun"])
        assertNull("nothing was said about a nickname", account["Nama Panggilan"])
    }

    @Test
    fun `an unverified email says so rather than going quiet`() {
        val sections = buildDetailSections(
            studentDetail(account = directoryAccount(emailVerified = false)),
        )

        assertEquals("Belum", sections.section("Informasi Akun")["Email Terverifikasi"])
    }

    @Test
    fun `a forced password change is shown only when it is actually pending`() {
        val pending = buildDetailSections(
            studentDetail(account = directoryAccount().copy(mustChangePassword = true)),
        ).section("Informasi Akun")
        assertEquals("Wajib diganti saat masuk berikutnya", pending["Kata Sandi"])

        val settled = buildDetailSections(
            studentDetail(account = directoryAccount().copy(mustChangePassword = false)),
        ).section("Informasi Akun")
        assertNull("'not pending' is not news", settled["Kata Sandi"])
    }

    @Test
    fun `a deactivated account is named as such`() {
        val sections = buildDetailSections(
            studentDetail(account = directoryAccount().copy(active = false)),
        )

        assertEquals("Nonaktif", sections.section("Informasi Akun")["Status Akun"])
    }

    // ---- empty rows and empty sections ----

    @Test
    fun `a row with nothing in it is dropped, and a section with only such rows disappears`() {
        val sections = buildDetailSections(
            studentDetail(
                profile = studentProfile(hobby = null, phone = null, nationality = null).copy(
                    height = null,
                    weight = null,
                    headCircumference = null,
                ),
            ),
        )

        assertFalse(
            "an empty 'Data Fisik' heading over nothing is worse than no heading",
            sections.any { it.title == "Data Fisik" },
        )
        assertTrue(sections.all { section -> section.rows.none { it.value.isNullOrBlank() } })
    }

    @Test
    fun `an account with no role profile is just the account`() {
        val sections = buildDetailSections(studentDetail(profile = UserProfile.General))

        assertEquals(listOf("Informasi Akun"), sections.map { it.title })
    }

    // ---- siswa ----

    @Test
    fun `a student's identity block carries the rombel and the school-managed numbers`() {
        val sections = buildDetailSections(studentDetail())

        val identity = sections.section("Identitas Siswa")
        assertEquals("X IPA 1", identity["Rombel"])
        assertEquals("10", identity["Tingkat"])
        assertEquals("2026/2027", identity["Tahun Ajaran"])
        assertEquals("0051234567", identity["NISN"])
        assertEquals("1234", identity["NIPD"])
    }

    @Test
    fun `enum columns are rendered as their Indonesian labels`() {
        val sections = buildDetailSections(
            studentDetail(
                profile = studentProfile().copy(
                    gender = "MALE",
                    bloodType = "O",
                    specialNeeds = listOf("VISUAL_IMPAIRMENT", "HEARING_IMPAIRMENT"),
                ),
            ),
        )

        val personal = sections.section("Data Pribadi")
        assertEquals("Laki-laki", personal["Jenis Kelamin"])
        assertEquals("Islam", personal["Agama & Kepercayaan"])
        assertEquals("O", personal["Golongan Darah"])
        assertEquals(
            "Tunanetra (Gangguan Penglihatan), Tunarungu (Gangguan Pendengaran)",
            personal["Kebutuhan Khusus"],
        )
    }

    @Test
    fun `a phone is shown in the local form, not the one the column stores`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile(phone = "628123456789").copy(landline = "62541123456")),
        )

        assertEquals("08123456789", sections.section("Data Pribadi")["No. Telepon"])
        assertEquals("0541123456", sections.section("Kehidupan Siswa")["Telepon di Rumah"])
    }

    @Test
    fun `measurements carry their units`() {
        val sections = buildDetailSections(
            studentDetail(
                profile = studentProfile().copy(
                    height = 170,
                    weight = 58,
                    headCircumference = 55,
                    distance = 5,
                    travelTime = 20,
                ),
            ),
        )

        val physical = sections.section("Data Fisik")
        assertEquals("170 cm", physical["Tinggi Badan"])
        assertEquals("58 kg", physical["Berat Badan"])
        assertEquals("55 cm", physical["Lingkar Kepala"])

        val life = sections.section("Kehidupan Siswa")
        assertEquals("5 km", life["Jarak ke Sekolah"])
        assertEquals("20 menit", life["Waktu Tempuh"])
    }

    /** "Recorded as no" and "not recorded" are different answers, and only the second is a blank. */
    @Test
    fun `a welfare flag set to false is an answer, not an absence`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile().copy(kpsPkh = true, kip = false, pip = null)),
        )

        val welfare = sections.section("Bantuan & Kesejahteraan")
        assertEquals("Ya", welfare["Penerima KPS/PKH"])
        assertEquals("Tidak", welfare["Penerima KIP"])
        assertNull(welfare["Penerima PIP"])
    }

    /** Core keeps two sibling columns; the screen shows one number and prefers the newer one. */
    @Test
    fun `the sibling count falls back to the second column Core keeps`() {
        val preferred = buildDetailSections(
            studentDetail(profile = studentProfile().copy(siblings = 2, numberOfSiblings = 9)),
        ).section("Data Keluarga")
        assertEquals("2", preferred["Jumlah Saudara Kandung"])

        val fallback = buildDetailSections(
            studentDetail(profile = studentProfile().copy(siblings = null, numberOfSiblings = 3)),
        ).section("Data Keluarga")
        assertEquals("3", fallback["Jumlah Saudara Kandung"])
    }

    @Test
    fun `a parent block that does not exist contributes no rows at all`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile().copy(father = parent("Pak Adi"), mother = null)),
        )

        val family = sections.section("Data Keluarga")
        assertEquals("Pak Adi", family["Nama Ayah"])
        assertNull("an absent ibu is absent, not an empty row", family["Nama Ibu"])
    }

    @Test
    fun `a wali is rendered through the same rows under its own prefix`() {
        val sections = buildDetailSections(
            studentDetail(
                profile = studentProfile().copy(
                    guardian = GuardianInfo(
                        name = "Pak Karim",
                        nik = "6472010101010001",
                        birthPlace = "Samarinda",
                        birthDate = "1970-01-02",
                        education = null,
                        occupation = null,
                        income = null,
                        phone = "628222222222",
                        specialNeeds = null,
                    ),
                ),
            ),
        )

        val family = sections.section("Data Keluarga")
        assertEquals("Pak Karim", family["Nama Wali"])
        assertEquals("6472010101010001", family["NIK Wali"])
        assertEquals("02-01-1970", family["Tanggal Lahir Wali"])
        assertEquals("08222222222", family["No. Telepon Wali"])
    }

    // ---- guru & tendik ----

    @Test
    fun `a guru gets the employment block and never a student's columns`() {
        val sections = buildDetailSections(teacherDetail())

        assertEquals("198503022010012001", sections.section("Informasi Pekerjaan")["NIP"])
        assertEquals("PNS", sections.section("Informasi Pekerjaan")["Status Kepegawaian"])
        assertFalse("a guru has no rombel to show", sections.any { it.title == "Identitas Siswa" })
        assertFalse(sections.any { it.title == "Kehidupan Siswa" })
        assertFalse(sections.any { it.title == "Bantuan & Kesejahteraan" })
    }

    @Test
    fun `a student never gets the personnel blocks`() {
        val sections = buildDetailSections(studentDetail())

        assertFalse(sections.any { it.title == "Informasi Pekerjaan" })
        assertNull(sections.sectionOrNull("Identitas")?.get("NIK"))
    }

    @Test
    fun `a tendik is rendered exactly as a guru is`() {
        val staffProfile = staffFrom(teacherProfile(nip = "1990", employmentStatus = "SCHOOL_STAFF_HONOR"))
        val sections = buildDetailSections(teacherDetail(profile = staffProfile))

        val work = sections.section("Informasi Pekerjaan")
        assertEquals("1990", work["NIP"])
        assertEquals("Honor Sekolah (Staf)", work["Status Kepegawaian"])
    }

    @Test
    fun `the marital block reads its enums too`() {
        val sections = buildDetailSections(
            teacherDetail(
                profile = teacherProfile().copy(
                    maritalStatus = "MARRIED",
                    spouseName = "Bapak Andi",
                    spouseNip = "1988",
                ),
            ),
        )

        val family = sections.section("Data Keluarga")
        assertEquals("Menikah", family["Status Pernikahan"])
        assertEquals("Bapak Andi", family["Nama Pasangan"])
        assertEquals("1988", family["NIP Pasangan"])
    }

    // ---- the address ----

    @Test
    fun `the address renders the cascade it was given, RT and RW on one row`() {
        val sections = buildDetailSections(
            studentDetail(
                profile = studentProfile(
                    address = UserAddress(
                        province = LocationItem("64", "Kalimantan Timur"),
                        regency = LocationItem("6472", "Samarinda"),
                        district = LocationItem("647201", "Samarinda Ulu"),
                        village = LocationItem("6472011001", "Air Putih"),
                        street = "Jl. Melati",
                        rt = "007",
                        rw = "012",
                        country = LocationItem("ID", "Indonesia"),
                        postalCode = "75123",
                    ),
                ),
            ),
        )

        val address = sections.section("Alamat")
        assertEquals("Jl. Melati", address["Jalan"])
        assertEquals("007 / 012", address["RT / RW"])
        assertEquals("Air Putih", address["Desa/Kelurahan"])
        assertEquals("Samarinda Ulu", address["Kecamatan"])
        assertEquals("Samarinda", address["Kabupaten/Kota"])
        assertEquals("Kalimantan Timur", address["Provinsi"])
        assertEquals("Indonesia", address["Negara"])
        assertEquals("75123", address["Kode Pos"])
    }

    @Test
    fun `an RT with no RW is not rendered with a dangling separator`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile(address = UserAddress(rt = "007"))),
        )

        assertEquals("007", sections.section("Alamat")["RT / RW"])
    }

    @Test
    fun `a record with no address at all has no address block`() {
        val sections = buildDetailSections(studentDetail(profile = studentProfile(address = null)))

        assertFalse(sections.any { it.title == "Alamat" })
    }

    // ---- dates ----

    @Test
    fun `an ISO timestamp is shown the way it is read out loud`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile().copy(birthDate = "2008-05-17T00:00:00.000Z")),
        )

        assertEquals("17-05-2008", sections.section("Data Pribadi")["Tanggal Lahir"])
    }

    @Test
    fun `a date-only string is read the same way`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile().copy(birthDate = "2008-05-17")),
        )

        assertEquals("17-05-2008", sections.section("Data Pribadi")["Tanggal Lahir"])
    }

    /** Enrollment writes some dates by hand; a raw string beats a blank row. */
    @Test
    fun `something that is not a date at all is left exactly as it arrived`() {
        val sections = buildDetailSections(
            studentDetail(profile = studentProfile().copy(birthDate = "17 Mei 2008")),
        )

        assertEquals("17 Mei 2008", sections.section("Data Pribadi")["Tanggal Lahir"])
    }

    // ---- helpers ----

    private fun List<DetailSection>.section(title: String): Map<String, String?> =
        sectionOrNull(title) ?: error("no section titled \"$title\" in ${map { it.title }}")

    private fun List<DetailSection>.sectionOrNull(title: String): Map<String, String?>? =
        firstOrNull { it.title == title }?.rows?.associate { it.label to it.value }

    private fun parent(name: String) = ParentInfo(
        name = name,
        nik = null,
        birthPlace = null,
        birthDate = null,
        education = null,
        occupation = null,
        income = null,
        phone = null,
        specialNeeds = null,
    )

    /** The same columns under the other role, so the shared builder can be shown to serve both. */
    private fun staffFrom(teacher: UserProfile.Teacher) = UserProfile.Staff(
        id = teacher.id,
        userId = teacher.userId,
        nuptk = teacher.nuptk,
        nik = teacher.nik,
        nip = teacher.nip,
        taxNumber = teacher.taxNumber,
        npwp = teacher.npwp,
        gender = teacher.gender,
        birthPlace = teacher.birthPlace,
        birthDate = teacher.birthDate,
        bloodType = teacher.bloodType,
        religion = teacher.religion,
        phone = teacher.phone,
        landline = teacher.landline,
        address = teacher.address,
        familyCardNumber = teacher.familyCardNumber,
        ptkType = teacher.ptkType,
        ptkPosition = teacher.ptkPosition,
        ptkStatus = teacher.ptkStatus,
        assignmentDate = teacher.assignmentDate,
        taxName = teacher.taxName,
        employmentStatus = teacher.employmentStatus,
        rank = teacher.rank,
        maritalStatus = teacher.maritalStatus,
        spouseName = teacher.spouseName,
        spouseNip = teacher.spouseNip,
        spouseOccupation = teacher.spouseOccupation,
        nationality = teacher.nationality,
        specialNeeds = teacher.specialNeeds,
        father = teacher.father,
        mother = teacher.mother,
    )
}
