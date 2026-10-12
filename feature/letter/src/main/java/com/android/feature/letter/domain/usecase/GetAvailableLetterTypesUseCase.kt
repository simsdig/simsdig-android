package com.android.feature.letter.domain.usecase

import com.android.feature.letter.domain.model.LetterType

/**
 * Jenis surat terbuka untuk semua peran (siswa, guru, tendik). Tidak ada penyaringan
 * berdasarkan [com.android.core.common.user.model.UserType] — server yang memutuskan
 * apakah pengajuan diterima.
 *
 * [LetterType.EXIT_PERMIT] is left out: Izin Keluar was discontinued (CR-907) and the server
 * rejects it on create. The entry stays in [LetterType] only so old letters still map.
 */
class GetAvailableLetterTypesUseCase {
    operator fun invoke(): List<LetterType> = LetterType.entries - LetterType.EXIT_PERMIT
}
