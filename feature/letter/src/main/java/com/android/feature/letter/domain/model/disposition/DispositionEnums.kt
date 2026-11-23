package com.android.feature.letter.domain.model.disposition

// Every enum keeps the server's constant as `name`, so `name` is also the wire value of a request.
// `UNKNOWN` absorbs a value a newer server adds, so an old build still renders the row.

enum class Instruction(val label: String) {
    FOR_INFORMATION("Untuk diketahui"),
    FOLLOW_UP("Tindak lanjuti"),
    PREPARE_REPLY("Siapkan balasan"),
    ATTEND("Hadiri atau wakili"),
    COORDINATE("Koordinasikan"),
    ARCHIVE("Arsipkan"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): Instruction = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class DispositionStatus(val label: String) {
    OPEN("Didisposisi"),
    AWAITING_REPLY("Menunggu surat balasan"),
    AWAITING_MEETING("Menunggu pertemuan"),
    AWAITING_VALIDATION("Menunggu validasi"),
    AWAITING_DATA("Menunggu data"),
    CLOSED("Tertutup"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): DispositionStatus = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class DispositionResult(val label: String) {
    REPLIED("Dibalas"),
    ASSIGNED("Ditugaskan"),
    EXECUTED("Dilaksanakan"),
    ARCHIVED("Diarsip"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): DispositionResult = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

// The web has no label record for a decision; these follow the close form of the plan
// (Diizinkan/Ditolak, and Dilayani/Ditolak for a loan which the UI words itself).
enum class Decision(val label: String) {
    GRANTED("Diizinkan"),
    DECLINED("Ditolak"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): Decision = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class DeadlineState(val label: String) {
    ON_TRACK("Berjalan"),
    OVERDUE("Lewat batas waktu"),
    MET("Tepat waktu"),
    MET_LATE("Terlambat"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): DeadlineState = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class Nature(val label: String) {
    ORDINARY("Biasa"),
    URGENT("Segera"),
    VERY_URGENT("Sangat segera"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): Nature = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class EventKind {
    DISPOSED,
    FORWARDED,
    RECIPIENT_REPLACED,
    DEADLINE_CHANGED,
    POINTS_SENT,
    COMMENTED,
    REPLY_ISSUED,
    CLOSED,
    VALIDATED,
    DATA_PREPARED,
    DATA_DECLINED,
    UNKNOWN;

    companion object {
        fun from(raw: String?): EventKind = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class OutgoingLetterStatus(val label: String) {
    DRAFT("Draf"),
    AWAITING_REVIEW("Menunggu pemeriksaan koordinator"),
    RETURNED_BY_COORDINATOR("Dikembalikan koordinator"),
    AWAITING_APPROVAL("Menunggu persetujuan"),
    RETURNED_BY_PRINCIPAL("Dikembalikan kepala sekolah"),
    REJECTED("Ditolak kepala sekolah"),
    APPROVED("Disetujui, menunggu nomor"),
    AWAITING_SIGNATURE("Menunggu tanda tangan"),
    COMPLETED("Selesai"),
    CANCELLED("Batal"),
    UNKNOWN("Tidak diketahui");

    companion object {
        fun from(raw: String?): OutgoingLetterStatus = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class DispositionFileType {
    PHOTO,
    DOCUMENT;

    companion object {
        // A proof of an unknown kind is still a file, and the server only accepts these two.
        fun from(raw: String?): DispositionFileType = entries.firstOrNull { it.name == raw } ?: DOCUMENT
    }
}

enum class DispositionListView { HELD, INVOLVED, MONITOR }
