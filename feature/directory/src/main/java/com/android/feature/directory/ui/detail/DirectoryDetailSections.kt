package com.android.feature.directory.ui.detail

import com.android.core.common.user.editor.ProfileOptions
import com.android.core.common.user.editor.formatPhoneForDisplay
import com.android.core.common.user.model.GuardianInfo
import com.android.core.common.user.model.ParentInfo
import com.android.core.common.user.model.UserAddress
import com.android.core.common.user.model.UserProfile
import com.android.feature.directory.domain.model.DirectoryUserDetail

/** One label/value pair in the detail screen. Values are already formatted for display. */
data class DetailRow(val label: String, val value: String?)

/** A titled block of [DetailRow]s. Sections with nothing filled in are dropped before rendering. */
data class DetailSection(val title: String, val rows: List<DetailRow>)

/**
 * Turns a [DirectoryUserDetail] into the sections the screen renders.
 *
 * Section titles follow the ones the profile editor already uses (`FieldSection`), and field
 * ownership follows Core's schema: identity numbers and rombel belong to a student, employment and
 * marital data to guru/tendik, and the rest is common. A field the person's type does not own is
 * never rendered — not even empty.
 */
fun buildDetailSections(detail: DirectoryUserDetail): List<DetailSection> {
    val sections = mutableListOf<DetailSection>()

    sections += DetailSection(
        title = "Informasi Akun",
        rows = listOfNotNull(
            DetailRow("Nama", detail.account.name),
            DetailRow("Nama Panggilan", detail.account.nickname),
            DetailRow("Email", detail.account.email),
            DetailRow("Email Sekunder", detail.account.secondaryEmail),
            DetailRow("Email Terverifikasi", detail.account.emailVerified?.let { if (it) "Ya" else "Belum" }),
            DetailRow("Status Akun", if (detail.account.active) "Aktif" else "Nonaktif"),
            detail.account.mustChangePassword?.takeIf { it }?.let {
                DetailRow("Kata Sandi", "Wajib diganti saat masuk berikutnya")
            },
            DetailRow("Terdaftar", detail.account.createdAt?.let(::formatDate)),
        ),
    )

    when (val profile = detail.profile) {
        is UserProfile.Student -> sections += studentSections(detail, profile)
        is UserProfile.Teacher -> sections += personnelSections(
            nik = profile.nik,
            nip = profile.nip,
            nuptk = profile.nuptk,
            taxNumber = profile.taxNumber,
            taxName = profile.taxName,
            employmentStatus = profile.employmentStatus,
            rank = profile.rank,
            gender = profile.gender,
            birthPlace = profile.birthPlace,
            birthDate = profile.birthDate,
            religion = profile.religion,
            bloodType = profile.bloodType,
            phone = profile.phone,
            landline = profile.landline,
            nationality = profile.nationality,
            specialNeeds = profile.specialNeeds,
            familyCardNumber = profile.familyCardNumber,
            address = profile.address,
            maritalStatus = profile.maritalStatus,
            spouseName = profile.spouseName,
            spouseNip = profile.spouseNip,
            spouseOccupation = profile.spouseOccupation,
            father = profile.father,
            mother = profile.mother,
        )

        is UserProfile.Staff -> sections += personnelSections(
            nik = profile.nik,
            nip = profile.nip,
            nuptk = profile.nuptk,
            taxNumber = profile.taxNumber,
            taxName = profile.taxName,
            employmentStatus = profile.employmentStatus,
            rank = profile.rank,
            gender = profile.gender,
            birthPlace = profile.birthPlace,
            birthDate = profile.birthDate,
            religion = profile.religion,
            bloodType = profile.bloodType,
            phone = profile.phone,
            landline = profile.landline,
            nationality = profile.nationality,
            specialNeeds = profile.specialNeeds,
            familyCardNumber = profile.familyCardNumber,
            address = profile.address,
            maritalStatus = profile.maritalStatus,
            spouseName = profile.spouseName,
            spouseNip = profile.spouseNip,
            spouseOccupation = profile.spouseOccupation,
            father = profile.father,
            mother = profile.mother,
        )

        // No role profile attached to the account. The account section above is all there is.
        UserProfile.General -> Unit
    }

    return sections.mapNotNull { section ->
        section.rows.filter { !it.value.isNullOrBlank() }.takeIf { it.isNotEmpty() }
            ?.let { section.copy(rows = it) }
    }
}

private fun studentSections(
    detail: DirectoryUserDetail,
    profile: UserProfile.Student,
): List<DetailSection> = listOf(
    DetailSection(
        title = "Identitas Siswa",
        rows = listOf(
            DetailRow("Rombel", detail.schoolClass?.name),
            DetailRow("Tingkat", detail.schoolClass?.grade?.toString()),
            DetailRow("Tahun Ajaran", detail.schoolClass?.academicYear),
            DetailRow("NISN", profile.nisn),
            DetailRow("NIPD", profile.nipd),
            DetailRow("NIK", profile.nik),
            DetailRow("No. Kartu Keluarga", profile.familyCardNumber),
            DetailRow("No. Akta Kelahiran", profile.birthCertificateNumber),
            DetailRow("SKHUN", profile.skhun),
        ),
    ),
    DetailSection(
        title = "Data Pribadi",
        rows = listOf(
            DetailRow("Jenis Kelamin", ProfileOptions.labelFor(ProfileOptions.gender, profile.gender)),
            DetailRow("Tempat Lahir", profile.birthPlace),
            DetailRow("Tanggal Lahir", profile.birthDate?.let(::formatDate)),
            DetailRow("Agama & Kepercayaan", ProfileOptions.labelFor(ProfileOptions.religion, profile.religion)),
            DetailRow("Golongan Darah", ProfileOptions.labelFor(ProfileOptions.bloodType, profile.bloodType)),
            DetailRow("No. Telepon", profile.phone?.let(::formatPhoneForDisplay)),
            DetailRow("Kewarganegaraan", profile.nationality),
            DetailRow("Kebutuhan Khusus", ProfileOptions.labelsFor(ProfileOptions.specialNeeds, profile.specialNeeds)),
        ),
    ),
    addressSection(profile.address),
    DetailSection(
        title = "Data Fisik",
        rows = listOf(
            DetailRow("Tinggi Badan", profile.height?.let { "$it cm" }),
            DetailRow("Berat Badan", profile.weight?.let { "$it kg" }),
            DetailRow("Lingkar Kepala", profile.headCircumference?.let { "$it cm" }),
        ),
    ),
    DetailSection(
        title = "Kehidupan Siswa",
        rows = listOf(
            DetailRow("Tempat Tinggal", ProfileOptions.labelFor(ProfileOptions.residenceType, profile.residenceType)),
            DetailRow(
                "Transportasi ke Sekolah",
                ProfileOptions.labelFor(ProfileOptions.transportationMode, profile.transportationMode),
            ),
            DetailRow("Jarak ke Sekolah", profile.distance?.let { "$it km" }),
            DetailRow("Waktu Tempuh", profile.travelTime?.let { "$it menit" }),
            DetailRow("Telepon di Rumah", profile.landline?.let(::formatPhoneForDisplay)),
            DetailRow("Bahasa di Rumah", profile.languageAtHome),
            DetailRow("Hobi", profile.hobby),
            DetailRow("Cita-cita", profile.dream),
        ),
    ),
    DetailSection(
        title = "Bantuan & Kesejahteraan",
        rows = listOf(
            DetailRow("Penerima KPS/PKH", profile.kpsPkh.asYesNo()),
            DetailRow("Penerima KIP", profile.kip.asYesNo()),
            DetailRow("Penerima PIP", profile.pip.asYesNo()),
        ),
    ),
    DetailSection(
        title = "Data Keluarga",
        rows = buildList {
            add(DetailRow("Status Keluarga", ProfileOptions.labelFor(ProfileOptions.familyStatus, profile.familyStatus)))
            add(DetailRow("Anak ke-", profile.birthOrder?.toString()))
            add(DetailRow("Jumlah Saudara Kandung", (profile.siblings ?: profile.numberOfSiblings)?.toString()))
            add(DetailRow("Jumlah Saudara Tiri", profile.stepSiblings?.toString()))
            add(DetailRow("Jumlah Saudara Angkat", profile.adoptedSiblings?.toString()))
            addAll(parentRows("Ayah", profile.father))
            addAll(parentRows("Ibu", profile.mother))
            addAll(guardianRows(profile.guardian))
        },
    ),
    DetailSection(
        title = "Akademik",
        rows = listOf(
            DetailRow(
                "Jenis Pendaftaran",
                ProfileOptions.labelFor(ProfileOptions.registrationType, profile.registrationType),
            ),
            DetailRow("Tanggal Masuk", profile.entryDate?.let(::formatDate)),
            DetailRow("PAUD Formal", profile.hasFormalPaud.asYesNo()),
            DetailRow("PAUD Non-Formal", profile.hasNonFormalPaud.asYesNo()),
            DetailRow("Asal SD", profile.elementarySchool),
            DetailRow("Asal SMP", profile.juniorHighSchool),
            DetailRow("Asal SMA", profile.seniorHighSchool),
        ),
    ),
)

/** Guru and tendik carry the same columns, so one builder serves both. */
@Suppress("LongParameterList")
private fun personnelSections(
    nik: String?,
    nip: String?,
    nuptk: String?,
    taxNumber: String?,
    taxName: String?,
    employmentStatus: String?,
    rank: String?,
    gender: String?,
    birthPlace: String?,
    birthDate: String?,
    religion: String?,
    bloodType: String?,
    phone: String?,
    landline: String?,
    nationality: String?,
    specialNeeds: List<String>?,
    familyCardNumber: String?,
    address: UserAddress?,
    maritalStatus: String?,
    spouseName: String?,
    spouseNip: String?,
    spouseOccupation: String?,
    father: ParentInfo?,
    mother: ParentInfo?,
): List<DetailSection> = listOf(
    DetailSection(
        title = "Identitas",
        rows = listOf(
            DetailRow("NIK", nik),
            DetailRow("No. Kartu Keluarga", familyCardNumber),
        ),
    ),
    DetailSection(
        title = "Data Pribadi",
        rows = listOf(
            DetailRow("Jenis Kelamin", ProfileOptions.labelFor(ProfileOptions.gender, gender)),
            DetailRow("Tempat Lahir", birthPlace),
            DetailRow("Tanggal Lahir", birthDate?.let(::formatDate)),
            DetailRow("Agama & Kepercayaan", ProfileOptions.labelFor(ProfileOptions.religion, religion)),
            DetailRow("Golongan Darah", ProfileOptions.labelFor(ProfileOptions.bloodType, bloodType)),
            DetailRow("No. Telepon", phone?.let(::formatPhoneForDisplay)),
            DetailRow("Telepon Rumah", landline?.let(::formatPhoneForDisplay)),
            DetailRow("Kewarganegaraan", nationality),
            DetailRow("Kebutuhan Khusus", ProfileOptions.labelsFor(ProfileOptions.specialNeeds, specialNeeds)),
        ),
    ),
    addressSection(address),
    DetailSection(
        title = "Informasi Pekerjaan",
        rows = listOf(
            DetailRow("NIP", nip),
            DetailRow("NUPTK", nuptk),
            DetailRow(
                "Status Kepegawaian",
                ProfileOptions.labelFor(ProfileOptions.employmentStatus, employmentStatus),
            ),
            DetailRow("Pangkat/Golongan", ProfileOptions.labelFor(ProfileOptions.rank, rank)),
            DetailRow("NPWP", taxNumber),
            DetailRow("Nama Wajib Pajak", taxName),
        ),
    ),
    DetailSection(
        title = "Data Keluarga",
        rows = buildList {
            add(DetailRow("Status Pernikahan", ProfileOptions.labelFor(ProfileOptions.maritalStatus, maritalStatus)))
            add(DetailRow("Nama Pasangan", spouseName))
            add(DetailRow("NIP Pasangan", spouseNip))
            add(
                DetailRow(
                    "Pekerjaan Pasangan",
                    ProfileOptions.labelFor(ProfileOptions.parentOccupation, spouseOccupation),
                ),
            )
            addAll(parentRows("Ayah", father))
            addAll(parentRows("Ibu", mother))
        },
    ),
)

private fun addressSection(address: UserAddress?): DetailSection = DetailSection(
    title = "Alamat",
    rows = listOf(
        DetailRow("Jalan", address?.street),
        DetailRow("RT / RW", listOfNotNull(address?.rt, address?.rw).takeIf { it.isNotEmpty() }?.joinToString(" / ")),
        DetailRow("Desa/Kelurahan", address?.village?.name),
        DetailRow("Kecamatan", address?.district?.name),
        DetailRow("Kabupaten/Kota", address?.regency?.name),
        DetailRow("Provinsi", address?.province?.name),
        DetailRow("Negara", address?.country?.name),
        DetailRow("Kode Pos", address?.postalCode),
    ),
)

private fun parentRows(prefix: String, parent: ParentInfo?): List<DetailRow> {
    if (parent == null) return emptyList()
    return listOf(
        DetailRow("Nama $prefix", parent.name),
        DetailRow("NIK $prefix", parent.nik),
        DetailRow("Tempat Lahir $prefix", parent.birthPlace),
        DetailRow("Tanggal Lahir $prefix", parent.birthDate?.let(::formatDate)),
        DetailRow("Pendidikan $prefix", ProfileOptions.labelFor(ProfileOptions.parentEducation, parent.education)),
        DetailRow("Pekerjaan $prefix", ProfileOptions.labelFor(ProfileOptions.parentOccupation, parent.occupation)),
        DetailRow("Penghasilan $prefix", ProfileOptions.labelFor(ProfileOptions.parentIncome, parent.income)),
        DetailRow("No. Telepon $prefix", parent.phone?.let(::formatPhoneForDisplay)),
    )
}

private fun guardianRows(guardian: GuardianInfo?): List<DetailRow> {
    if (guardian == null) return emptyList()
    return parentRows(
        prefix = "Wali",
        parent = ParentInfo(
            name = guardian.name,
            nik = guardian.nik,
            birthPlace = guardian.birthPlace,
            birthDate = guardian.birthDate,
            education = guardian.education,
            occupation = guardian.occupation,
            income = guardian.income,
            phone = guardian.phone,
            specialNeeds = guardian.specialNeeds,
        ),
    )
}

private fun Boolean?.asYesNo(): String? = this?.let { if (it) "Ya" else "Tidak" }

/**
 * Renders an ISO timestamp as `dd-MM-yyyy`, leaving anything unparseable as-is — enrollment writes
 * some dates as date-only strings, and a raw date beats a blank row.
 */
private fun formatDate(raw: String): String {
    val datePart = raw.substringBefore('T').takeIf { it.length == 10 } ?: return raw
    val parts = datePart.split("-")
    if (parts.size != 3) return raw
    return "${parts[2]}-${parts[1]}-${parts[0]}"
}
