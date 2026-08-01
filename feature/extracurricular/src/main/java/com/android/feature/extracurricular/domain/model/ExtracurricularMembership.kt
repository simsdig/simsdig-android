package com.android.feature.extracurricular.domain.model

/**
 * Satu keanggotaan milik siswa yang sedang login, dari `GET api/extracurriculars/me`.
 *
 * Ini sumber kebenaran status keanggotaan: catatan lokal di
 * [com.android.feature.extracurricular.data.local.ExtracurricularJoinPreferences] cuma
 * penambal saat endpoint ini belum/gagal terbaca.
 */
data class ExtracurricularMembership(
    /** Id ekskulnya, bukan id baris keanggotaan — ini yang dipakai buat mencocokkan kartu. */
    val extracurricularId: String,
    val status: MemberStatus,
    /** Alasan penolakan dari pembina, kalau [status] REJECTED dan pembina mengisinya. */
    val rejectionNote: String?,
)
