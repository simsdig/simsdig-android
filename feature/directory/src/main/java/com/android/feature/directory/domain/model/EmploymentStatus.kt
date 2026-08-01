package com.android.feature.directory.domain.model

/**
 * Kepegawaian codes for guru and tendik, mirroring Core's `EMPLOYMENT_STATUS_LABELS`.
 *
 * The column is a plain `String?` in Prisma, so this enum is a label/option table rather than a
 * closed contract — [DirectoryPerson.employmentStatusLabel] falls back to the raw code when the
 * server sends something not listed here.
 */
enum class EmploymentStatus(val apiValue: String, val label: String) {
    PNS("PNS", "PNS"),
    PNS_SECONDED("PNS_SECONDED", "PNS Diperbantukan"),
    PNS_DEPAG("PNS_DEPAG", "PNS Depag"),
    GTY_PTY("GTY_PTY", "GTY/PTY"),
    PROVINCIAL_HONOR("PROVINCIAL_HONOR", "Honor Daerah TK.I Provinsi"),
    DISTRICT_HONOR("DISTRICT_HONOR", "Honor Daerah TK.II Kab/Kota"),
    SCHOOL_TEACHER_HONOR("SCHOOL_TEACHER_HONOR", "Guru Honor Sekolah"),
    SCHOOL_STAFF_HONOR("SCHOOL_STAFF_HONOR", "Tenaga Honor Sekolah"),
    CPNS("CPNS", "CPNS"),
    PPPK("PPPK", "PPPK"),
    PPNPN("PPNPN", "PPNPN"),
    SUBSTITUTE_TEACHER("SUBSTITUTE_TEACHER", "Guru Pengganti"),
    FOREIGN_WORKER_CONTRACT("FOREIGN_WORKER_CONTRACT", "Kontrak Kerja WNA"),
    BOARD_OF_DIRECTORS("BOARD_OF_DIRECTORS", "Direksi"),
    PRESIDENT_DIRECTOR("PRESIDENT_DIRECTOR", "Direktur Utama"),
    DIRECTOR("DIRECTOR", "Direktur"),
    MANAGER("MANAGER", "Manajer"),
    ADMINISTRATION_WAREHOUSE("ADMINISTRATION_WAREHOUSE", "Administrasi dan Pergudangan"),
    TECHNICIAN("TECHNICIAN", "Teknisi"),
    DIVISION_HEAD("DIVISION_HEAD", "Kepala Divisi"),
    SUPERVISOR("SUPERVISOR", "Supervisor"),
    WORKSHOP_HEAD("WORKSHOP_HEAD", "Kepala Bengkel"),
    SECRETARY("SECRETARY", "Sekretaris"),
    TREASURER("TREASURER", "Bendahara"),
    MARKETING("MARKETING", "Marketing"),
    EMPLOYEE("EMPLOYEE", "Karyawan"),
    OWNER("OWNER", "Owner"),
    FINANCE("FINANCE", "Keuangan"),
    PRODUCTION("PRODUCTION", "Produksi");

    companion object {
        fun fromApi(value: String?): EmploymentStatus? =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}
