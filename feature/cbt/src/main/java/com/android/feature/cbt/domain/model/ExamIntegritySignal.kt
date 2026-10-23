package com.android.feature.cbt.domain.model

enum class ExamIntegritySignal(
    val message: String,
    val recoverable: Boolean,
) {
    EMULATOR(
        message = "Ujian tidak bisa dijalankan di emulator. Gunakan HP Android asli.",
        recoverable = false,
    ),

    ROOT(
        message = "Perangkat terdeteksi sudah di-root, jadi ujian tidak bisa dijalankan di sini.",
        recoverable = false,
    ),

    DEBUGGING(
        message = "Matikan dulu Opsi Pengembang dan USB/Wireless Debugging di Setelan, lalu coba lagi.",
        recoverable = true,
    ),

    ACCESSIBILITY_SERVICE(
        message = "Ada aplikasi kendali jarak jauh yang aktif. Matikan dulu di Setelan > Aksesibilitas, lalu coba lagi.",
        recoverable = true,
    ),

    EXTERNAL_DISPLAY(
        message = "Cabut kabel HDMI atau matikan screen mirroring sebelum mulai ujian.",
        recoverable = true,
    ),

    SCREEN_RECORDING(
        message = "Perekaman layar terdeteksi. Hentikan perekaman layar dulu, lalu coba lagi.",
        recoverable = true,
    ),
}

data class ExamIntegrityFinding(
    val signal: ExamIntegritySignal,
    val detail: String? = null,
)

data class ExamIntegrityViolationResult(
    val recorded: Boolean,
    val violationCount: Int,
)
