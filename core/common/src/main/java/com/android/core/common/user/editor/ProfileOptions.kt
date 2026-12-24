package com.android.core.common.user.editor

data class ProfileOption(val value: String, val label: String)

/** Enum option tables shared by every profile surface. An unrecognised value is never dropped: [labelFor] returns the raw value. */
object ProfileOptions {

    val gender = listOf(
        ProfileOption("MALE", "Laki-laki"),
        ProfileOption("FEMALE", "Perempuan"),
    )

    val yesNo = listOf(
        ProfileOption("true", "Ya"),
        ProfileOption("false", "Tidak"),
    )

    val religion = listOf(
        ProfileOption("ISLAM", "Islam"),
        ProfileOption("CHRISTIAN", "Kristen"),
        ProfileOption("CATHOLIC", "Katolik"),
        ProfileOption("HINDU", "Hindu"),
        ProfileOption("BUDDHIST", "Buddha"),
        ProfileOption("CONFUCIAN", "Konghucu"),
        ProfileOption("OTHERS", "Lainnya"),
    )

    val bloodType = listOf("A", "B", "AB", "O").map { ProfileOption(it, it) }

    val specialNeeds = listOf(
        ProfileOption("VISUAL_IMPAIRMENT", "Tunanetra (Gangguan Penglihatan)"),
        ProfileOption("HEARING_IMPAIRMENT", "Tunarungu (Gangguan Pendengaran)"),
        ProfileOption("MILD_INTELLECTUAL", "Tunagrahita Ringan (Intelektual di Bawah Rata-rata)"),
        ProfileOption("MODERATE_INTELLECTUAL", "Tunagrahita Sedang (Intelektual Jauh di Bawah Rata-rata)"),
        ProfileOption("MILD_PHYSICAL", "Tunadaksa Ringan (Gangguan Fisik Ringan)"),
        ProfileOption("BEHAVIORAL", "Tunalaras (Gangguan Emosi dan Perilaku)"),
        ProfileOption("SPEECH_IMPAIRMENT", "Tunawicara (Gangguan Bicara)"),
        ProfileOption("HYPERACTIVE", "Hiperaktif"),
        ProfileOption("GIFTED_INTELLIGENCE", "Cerdas Istimewa"),
        ProfileOption("GIFTED_TALENT", "Bakat Istimewa"),
        ProfileOption("LEARNING_DIFFICULTY", "Kesulitan Belajar"),
        ProfileOption("SUBSTANCE_ABUSE", "Narkoba"),
        ProfileOption("INDIGO", "Indigo (Persepsi dan Intuisi di Luar Kebiasaan)"),
        ProfileOption("DOWN_SYNDROME", "Down Syndrome"),
        ProfileOption("AUTISM", "Autis"),
    )

    val residenceType = listOf(
        ProfileOption("WITH_PARENTS", "Bersama Orang Tua"),
        ProfileOption("WITH_GUARDIAN", "Bersama Wali"),
        ProfileOption("BOARDING_HOUSE", "Kos"),
        ProfileOption("DORMITORY", "Asrama"),
        ProfileOption("ORPHANAGE", "Panti Asuhan"),
        ProfileOption("ISLAMIC_BOARDING", "Pesantren"),
        ProfileOption("OTHER", "Lainnya"),
    )

    val transportationMode = listOf(
        ProfileOption("WALKING", "Jalan Kaki"),
        ProfileOption("PUBLIC_TRANSPORT", "Angkutan Umum"),
        ProfileOption("SCHOOL_BUS", "Antar Jemput (Bus Sekolah)"),
        ProfileOption("TRAIN", "Kereta"),
        ProfileOption("MOTORCYCLE_TAXI", "Ojek Online"),
        ProfileOption("TRADITIONAL_TRANSPORT", "Transportasi Tradisional"),
        ProfileOption("BOAT", "Perahu"),
        ProfileOption("HORSE", "Kuda"),
        ProfileOption("BICYCLE", "Sepeda"),
        ProfileOption("MOTORCYCLE", "Sepeda Motor"),
        ProfileOption("PRIVATE_CAR", "Mobil Pribadi"),
        ProfileOption("OTHER", "Lainnya"),
    )

    val familyStatus = listOf(
        ProfileOption("BOTH_PARENTS", "Orang Tua Lengkap"),
        ProfileOption("ORPHAN_BOTH", "Yatim Piatu"),
        ProfileOption("ORPHAN_FATHER", "Yatim"),
        ProfileOption("ORPHAN_MOTHER", "Piatu"),
    )

    val registrationType = listOf(
        ProfileOption("NEW", "Baru"),
        ProfileOption("TRANSFER", "Pindahan"),
        ProfileOption("RETURNING", "Kembali"),
    )

    val parentEducation = listOf(
        ProfileOption("NONE", "Tidak/Belum Sekolah"),
        ProfileOption("DROPPED_OUT_ELEMENTARY", "Putus SD"),
        ProfileOption("KINDERGARTEN", "TK"),
        ProfileOption("EARLY_CHILDHOOD", "PAUD"),
        ProfileOption("ELEMENTARY", "SD"),
        ProfileOption("JUNIOR_HIGH", "SMP"),
        ProfileOption("SENIOR_HIGH", "SMA/SMK"),
        ProfileOption("PACKAGE_A", "Paket A"),
        ProfileOption("PACKAGE_B", "Paket B"),
        ProfileOption("PACKAGE_C", "Paket C"),
        ProfileOption("D1", "D1"),
        ProfileOption("D2", "D2"),
        ProfileOption("D3", "D3"),
        ProfileOption("D4", "D4"),
        ProfileOption("S1", "S1"),
        ProfileOption("S2", "S2"),
        ProfileOption("S2_APPLIED", "S2 Terapan"),
        ProfileOption("S3", "S3"),
        ProfileOption("S3_APPLIED", "S3 Terapan"),
        ProfileOption("SP1", "Sp1"),
        ProfileOption("SP2", "Sp2"),
        ProfileOption("PROFESSION", "Profesi"),
        ProfileOption("INFORMAL", "Informal"),
        ProfileOption("NON_FORMAL", "Non Formal"),
        ProfileOption("OTHER", "Lainnya"),
    )

    val parentOccupation = listOf(
        ProfileOption("UNEMPLOYED", "Tidak Bekerja"),
        ProfileOption("FISHERMAN", "Nelayan"),
        ProfileOption("FARMER", "Petani"),
        ProfileOption("RANCHER", "Peternak"),
        ProfileOption("GOVERNMENT_OFFICIAL", "PNS/ASN"),
        ProfileOption("PRIVATE_EMPLOYEE", "Karyawan Swasta"),
        ProfileOption("SMALL_TRADER", "Pedagang Kecil"),
        ProfileOption("LARGE_TRADER", "Pedagang Besar"),
        ProfileOption("SELF_EMPLOYED", "Wiraswasta"),
        ProfileOption("ENTREPRENEUR", "Pengusaha"),
        ProfileOption("LABORER", "Buruh"),
        ProfileOption("RETIRED", "Pensiun"),
        ProfileOption("MIGRANT_WORKER", "TKI/TKW"),
        ProfileOption("SOE_EMPLOYEE", "Karyawan BUMN"),
        ProfileOption("NOT_APPLICABLE", "Tidak Berlaku"),
        ProfileOption("DECEASED", "Almarhum/Almarhumah"),
        ProfileOption("OTHER", "Lainnya"),
    )

    val parentIncome = listOf(
        ProfileOption("NO_INCOME", "Tidak ada"),
        ProfileOption("BELOW_500K", "Di bawah Rp500.000"),
        ProfileOption("RANGE_500K_1M", "Rp500.000 – Rp1.000.000"),
        ProfileOption("RANGE_1M_2M", "Rp1.000.000 – Rp2.000.000"),
        ProfileOption("RANGE_2M_5M", "Rp2.000.000 – Rp5.000.000"),
        ProfileOption("RANGE_5M_20M", "Rp5.000.000 – Rp20.000.000"),
        ProfileOption("ABOVE_20M", "Di atas Rp20.000.000"),
    )

    val maritalStatus = listOf(
        ProfileOption("SINGLE", "Belum Menikah"),
        ProfileOption("MARRIED", "Menikah"),
        ProfileOption("DIVORCED", "Cerai Hidup"),
        ProfileOption("WIDOWED", "Cerai Mati"),
    )

    val employmentStatus = listOf(
        ProfileOption("PNS", "PNS"),
        ProfileOption("PNS_SECONDED", "PNS Dipekerjakan"),
        ProfileOption("PNS_DEPAG", "PNS Depag"),
        ProfileOption("GTY_PTY", "GTY/PTY"),
        ProfileOption("PROVINCIAL_HONOR", "Honor Provinsi"),
        ProfileOption("DISTRICT_HONOR", "Honor Kabupaten/Kota"),
        ProfileOption("SCHOOL_TEACHER_HONOR", "Honor Sekolah (Guru)"),
        ProfileOption("SCHOOL_STAFF_HONOR", "Honor Sekolah (Staf)"),
        ProfileOption("CPNS", "CPNS"),
        ProfileOption("PPPK", "PPPK"),
        ProfileOption("PPNPN", "PPNPN"),
        ProfileOption("SUBSTITUTE_TEACHER", "Guru Pengganti"),
        ProfileOption("FOREIGN_WORKER_CONTRACT", "Tenaga Asing Kontrak"),
        ProfileOption("BOARD_OF_DIRECTORS", "Dewan Direksi"),
        ProfileOption("PRESIDENT_DIRECTOR", "Direktur Utama"),
        ProfileOption("DIRECTOR", "Direktur"),
        ProfileOption("MANAGER", "Manajer"),
        ProfileOption("ADMINISTRATION_WAREHOUSE", "Administrasi/Gudang"),
        ProfileOption("TECHNICIAN", "Teknisi"),
        ProfileOption("DIVISION_HEAD", "Kepala Divisi"),
        ProfileOption("SUPERVISOR", "Supervisor"),
        ProfileOption("WORKSHOP_HEAD", "Kepala Bengkel"),
        ProfileOption("SECRETARY", "Sekretaris"),
        ProfileOption("TREASURER", "Bendahara"),
        ProfileOption("MARKETING", "Marketing"),
        ProfileOption("EMPLOYEE", "Karyawan"),
        ProfileOption("OWNER", "Pemilik"),
        ProfileOption("FINANCE", "Keuangan"),
        ProfileOption("PRODUCTION", "Produksi"),
    )

    /**
     * A closed contract: Core validates the column against the Prisma `Rank` enum, so a value outside this table is rejected.
     * Order is Core's declaration order (seniority, lowest first); the picker shows it unchanged.
     */
    val rank = listOf(
        ProfileOption("JURU_MUDA", "Juru Muda, I/a"),
        ProfileOption("JURU_MUDA_TINGKAT_I", "Juru Muda Tingkat I, I/b"),
        ProfileOption("JURU", "Juru, I/c"),
        ProfileOption("JURU_TINGKAT_I", "Juru Tingkat I, I/d"),
        ProfileOption("PENGATUR_MUDA", "Pengatur Muda, II/a"),
        ProfileOption("PENGATUR_MUDA_TINGKAT_I", "Pengatur Muda Tingkat I, II/b"),
        ProfileOption("PENGATUR", "Pengatur, II/c"),
        ProfileOption("PENGATUR_TINGKAT_I", "Pengatur Tingkat I, II/d"),
        ProfileOption("PENATA_MUDA", "Penata Muda, III/a"),
        ProfileOption("PENATA_MUDA_TINGKAT_I", "Penata Muda Tingkat I, III/b"),
        ProfileOption("PENATA", "Penata, III/c"),
        ProfileOption("PENATA_TINGKAT_I", "Penata Tingkat I, III/d"),
        ProfileOption("PEMBINA", "Pembina, IV/a"),
        ProfileOption("PEMBINA_TINGKAT_I", "Pembina Tingkat I, IV/b"),
        ProfileOption("PEMBINA_UTAMA_MUDA", "Pembina Utama Muda, IV/c"),
        ProfileOption("PEMBINA_UTAMA_MADYA", "Pembina Utama Madya, IV/d"),
        ProfileOption("PEMBINA_UTAMA", "Pembina Utama, IV/e"),
        ProfileOption("PPPK_I", "PPPK Golongan I"),
        ProfileOption("PPPK_II", "PPPK Golongan II"),
        ProfileOption("PPPK_III", "PPPK Golongan III"),
        ProfileOption("PPPK_IV", "PPPK Golongan IV"),
        ProfileOption("PPPK_V", "PPPK Golongan V"),
        ProfileOption("PPPK_VI", "PPPK Golongan VI"),
        ProfileOption("PPPK_VII", "PPPK Golongan VII"),
        ProfileOption("PPPK_VIII", "PPPK Golongan VIII"),
        ProfileOption("PPPK_IX", "PPPK Golongan IX"),
        ProfileOption("PPPK_X", "PPPK Golongan X"),
        ProfileOption("PPPK_XI", "PPPK Golongan XI"),
        ProfileOption("PPPK_XII", "PPPK Golongan XII"),
        ProfileOption("PPPK_XIII", "PPPK Golongan XIII"),
        ProfileOption("PPPK_XIV", "PPPK Golongan XIV"),
        ProfileOption("PPPK_XV", "PPPK Golongan XV"),
        ProfileOption("PPPK_XVI", "PPPK Golongan XVI"),
        ProfileOption("PPPK_XVII", "PPPK Golongan XVII"),
    )

    fun labelFor(options: List<ProfileOption>, value: String?): String? {
        val raw = value?.takeIf { it.isNotBlank() } ?: return null
        return options.firstOrNull { it.value.equals(raw, ignoreCase = true) }?.label ?: raw
    }

    fun labelsFor(options: List<ProfileOption>, values: List<String>?): String? {
        val labels = values.orEmpty().mapNotNull { labelFor(options, it) }
        return labels.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
}
