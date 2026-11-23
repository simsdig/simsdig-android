package com.android.feature.letter.domain.model.outgoing

// Every enum keeps the server's constant as `name`, so `name` is also the wire value of a request.
// `UNKNOWN` absorbs a value a newer server adds, so an old build still renders the row.

enum class OutgoingLetterStatus(val label: String) {
    DRAFT("Draf"),
    AWAITING_REVIEW("Menunggu pemeriksaan"),
    RETURNED_BY_COORDINATOR("Dikembalikan koordinator"),
    AWAITING_APPROVAL("Menunggu persetujuan"),
    RETURNED_BY_PRINCIPAL("Dikembalikan kepsek"),
    REJECTED("Ditolak kepsek"),
    APPROVED("Disetujui"),
    AWAITING_SIGNATURE("Menunggu tanda tangan"),
    COMPLETED("Selesai"),
    CANCELLED("Batal"),
    UNKNOWN("Tidak diketahui");

    val isReturned: Boolean
        get() = this == RETURNED_BY_COORDINATOR || this == RETURNED_BY_PRINCIPAL

    companion object {
        fun from(raw: String?): OutgoingLetterStatus = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class OutgoingSource(val label: String) {
    SERVICE_REQUEST("Pengajuan layanan"),
    DISPOSITION_REPLY("Balasan disposisi"),
    SCHOOL_INITIATIVE("Inisiatif sekolah"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): OutgoingSource = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class VersionReason(val label: String) {
    SUBMITTED("Diajukan"),
    COORDINATOR_NOTE("Catatan koordinator"),
    COORDINATOR_CORRECTION("Koreksi koordinator"),
    PRINCIPAL_NOTE("Catatan kepsek"),
    UNKNOWN("Tidak diketahui");

    /** Whether the version stores a return, so its note is what the author has to act on. */
    val isReturn: Boolean
        get() = this == COORDINATOR_NOTE || this == COORDINATOR_CORRECTION || this == PRINCIPAL_NOTE

    companion object {
        fun from(raw: String?): VersionReason = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class OutgoingEventKind(val label: String) {
    CREATED("Dibuat"),
    SUBMITTED("Diajukan"),
    FORWARDED("Diteruskan ke kepsek"),
    RETURNED("Dikembalikan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak"),
    NUMBERED("Diberi nomor"),
    SIGNATURE_CHANGED("Cara tanda tangan diubah"),
    COMPLETED("Selesai"),
    SHARED("Dibagikan"),
    CANCELLED("Dibatalkan"),
    INVALIDATED("Dinyatakan tidak berlaku"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): OutgoingEventKind = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}
