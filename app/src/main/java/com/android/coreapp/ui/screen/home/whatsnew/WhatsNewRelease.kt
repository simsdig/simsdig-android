package com.android.coreapp.ui.screen.home.whatsnew

import com.android.coreapp.BuildConfig

data class WhatsNewRelease(
    val versionCode: Int,
    val versionName: String,
    val title: String,
    val highlights: List<String>
)

object WhatsNewContent {

    private val releases: Map<Int, WhatsNewRelease> = listOf(
        // Must equal the versionCode the cut carries, not this build's; nothing catches a wrong value (no entry matches, no modal).
        WhatsNewRelease(
            versionCode = 171,
            versionName = "2.1.1",
            title = "Ada yang baru di SIMSDIG",
            highlights = listOf(
                "Kartu Pelajar bisa dilihat langsung di Beranda, dibuka layar penuh, dan diunduh sebagai PDF.",
                "Notifikasi punya halamannya sendiri — bisa digulir, ditarik untuk menyegarkan, dan dikosongkan.",
                "Prestasi bisa disunting dari halaman detailnya.",
                "Tampilan menu di Beranda dirapikan, dan mode gelap jadi lebih enak dibaca."
            )
        ),
        WhatsNewRelease(
            versionCode = 187,
            versionName = "2.1.2",
            title = "Ada yang baru di SIMSDIG",
            highlights = listOf(
                "Masuk kini lewat browser HP: satu tombol Masuk untuk kata sandi, Google, Apple, dan passkey.",
                "Sesi diperbarui otomatis, jadi tidak lagi terputus di tengah pekerjaan.",
                "Sekolah yang dipilih tetap diingat setelah keluar dari akun.",
                "Surat: nama Anda otomatis terisi pertama pada \"Nama dalam Surat\"."
            )
        ),
        // Key on the code Play Console shows under Produksi: Play promotes whatever bundle is active on alpha, so it differs from the cut's (SG-220).
        WhatsNewRelease(
            versionCode = 215,
            versionName = "2.2.0",
            title = "Ada yang baru di SIMSDIG",
            highlights = listOf(
                "Presensi tampil baru: peta sekolah, foto langsung dari kamera aplikasi, dan riwayat per bulan.",
                "Tidak bisa hadir? Ajukan Izin atau Sakit langsung dari halaman Presensi.",
                "Presensi dan riwayatnya tetap bisa dibuka tanpa internet, dan presensi offline dikirim otomatis.",
                "Kalender sekolah menampilkan libur dan kegiatan yang berlangsung beberapa hari; ketuk tanggal untuk melihat detailnya.",
                "Ikon aplikasi dan halaman masuk tampil baru."
            )
        ),
        WhatsNewRelease(
            versionCode = 242,
            versionName = "2.3.0",
            title = "Ada yang baru di SIMSDIG",
            highlights = listOf(
                "Tugas dan kuis kelompok: lihat anggota kelompok, siapa yang sedang mengerjakan, dan nilai kelompok.",
                "Kuis ketat kini bisa dikerjakan di aplikasi, layar penuh dengan peringatan setiap kali keluar.",
                "Tugas yang dikembalikan guru bisa diperbaiki dan dikirim ulang, meski sudah lewat tenggat.",
                "Menu Keamanan Akun di Profil: lihat perangkat yang masuk, kelola passkey, dan baca Riwayat Masuk.",
                "Presensi: lampirkan PDF pada laporan Tidak Bisa Hadir dan unduh riwayat sebulan."
            )
        )
    ).associateBy { it.versionCode }

    fun forVersion(versionCode: Int): WhatsNewRelease? = releases[versionCode]

    fun current(): WhatsNewRelease? = forVersion(BuildConfig.VERSION_CODE)
}
