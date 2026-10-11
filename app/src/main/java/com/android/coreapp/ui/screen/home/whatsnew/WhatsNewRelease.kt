package com.android.coreapp.ui.screen.home.whatsnew

import com.android.coreapp.BuildConfig

/**
 * What one release says for itself when the user first opens the app after taking it.
 *
 * Written by hand and shipped inside the build rather than generated from `CHANGELOG` or fetched
 * from Core. `CHANGELOG` is written for us — one long sentence per ticket, in the vocabulary of the
 * people who wrote the code — and the audience here is students. Bundling also means the modal
 * still appears on a first launch with no network, which is exactly when a user who just updated
 * over school wifi is most likely to open the app.
 */
data class WhatsNewRelease(
    /** The `versionCode` this note belongs to. */
    val versionCode: Int,
    /** The `versionName` shown in the header, e.g. "2.1.1". */
    val versionName: String,
    val title: String,
    val highlights: List<String>
)

/**
 * The releases that have something to announce.
 *
 * **Presence in this map is the marker.** A release with no entry shows no modal, which is what
 * makes "only releases we explicitly mark" work without a second flag to keep in sync: this repo
 * raises `versionCode` on every pull request, so a modal keyed on "the number went up" would greet
 * alpha testers almost daily and teach everyone to dismiss it unread. Adding an entry is a
 * deliberate act, taken when cutting a release that is worth interrupting someone for.
 */
object WhatsNewContent {

    private val releases: Map<Int, WhatsNewRelease> = listOf(
        // The versionCode the 2.1.1 cut will carry, which is not this build's. It has already moved
        // once - AND-143 merged ahead of AND-144 and pushed the whole chain up by one - and it will
        // move again if anything else lands on develop before the cut. Nothing catches it if it is
        // wrong: no entry matches, no modal appears, no error is raised.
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
        // The versionCode of the 2.1.2 cut, added in the cut commit itself so it is this build's
        // own. It still moves if anything else lands on develop before the cut merges - see 171.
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
        // The versionCode that carries 2.2.0 to production, which is not the cut's. Play promotes
        // whatever bundle is active on alpha, so production got 196 named "2.2.0 (212)" and then
        // 213 named "2.2.0 (214)"; neither matched the cut's 212, and every user on 213 already has
        // 213 marked seen (SG-220). Key it on the code Play Console shows under Produksi.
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
        )
    ).associateBy { it.versionCode }

    /** The note for [versionCode], or `null` when that release has nothing to announce. */
    fun forVersion(versionCode: Int): WhatsNewRelease? = releases[versionCode]

    /** The note for the build the user is holding right now. */
    fun current(): WhatsNewRelease? = forVersion(BuildConfig.VERSION_CODE)
}
