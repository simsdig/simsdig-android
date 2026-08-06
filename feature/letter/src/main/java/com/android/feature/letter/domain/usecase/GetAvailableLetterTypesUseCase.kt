package com.android.feature.letter.domain.usecase

import com.android.feature.letter.domain.model.LetterType

/**
 * Jenis surat terbuka untuk semua peran (siswa, guru, tendik). Tidak ada penyaringan
 * berdasarkan [com.android.core.common.user.model.UserType] — server yang memutuskan
 * apakah pengajuan diterima.
 */
class GetAvailableLetterTypesUseCase {
    operator fun invoke(): List<LetterType> = LetterType.entries
}
