package com.android.coreapp.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.coreapp.BuildConfig
import com.android.coreapp.ui.components.BottomBarLayout
import com.android.coreapp.ui.screen.letter.create.LetterCreateScreen
import com.android.coreapp.ui.screen.letter.detail.LetterDetailScreen
import com.android.coreapp.ui.screen.letter.list.LetterListScreen
import com.android.coreapp.ui.screen.login.LoginScreen
import com.android.coreapp.ui.screen.splash.SplashScreen
import com.android.coreapp.ui.screen.school.SchoolSelectionScreen
import com.android.coreapp.ui.screen.announcement.detail.AnnouncementDetailScreen
import com.android.coreapp.ui.screen.announcement.list.AnnouncementListScreen
import com.android.coreapp.ui.screen.attendance.AttendanceScreen
import com.android.coreapp.ui.screen.attendance.history.AttendanceHistoryScreen
import com.android.coreapp.ui.screen.letter.revise.LetterReviseScreen
import com.android.coreapp.ui.screen.profile.legal.LegalScreen
import com.android.coreapp.ui.components.clearSessionCookies
import com.android.domain.common.SchoolProvider
import com.android.domain.common.SessionExpiredEvent

@Composable
fun NavigationGraph(startDestination: String) {
    val navController = rememberNavController()

    LaunchedEffect(Unit) {
        SessionExpiredEvent.sessionExpired.collect {
            clearSessionCookies()
            if (BuildConfig.IS_DEVELOPMENT) {
                SchoolProvider.setCurrentBaseUrl(BuildConfig.STAGING_BASE_URL)
                navController.navigate(Screen.Login.route + "?message=Sesi telah berakhir, silakan login kembali") {
                    popUpTo(0) { inclusive = true }
                }
            } else {
                navController.navigate(Screen.SchoolSelection.route + "?message=Sesi telah berakhir, silakan login kembali") {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        authNavigation(navController = navController)
        dashboardNavigation(navController = navController)
        letterNavigation(navController = navController)
        attendanceNavigation(navController = navController)
        profileNavigation(navController = navController)
        announcementNavigation(navController = navController)
    }
}

private fun NavGraphBuilder.announcementNavigation(navController: NavController) {
    composable(
        route = Screen.AnnouncementList.route,
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) {
        AnnouncementListScreen(navController = navController)
    }

    composable(
        route = Screen.AnnouncementDetail.route,
        arguments = listOf(
            navArgument("announcementId") { type = NavType.IntType }
        ),
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getInt("announcementId") ?: 0
        AnnouncementDetailScreen(
            navController = navController,
            announcementId = id
        )
    }
}

private fun NavGraphBuilder.authNavigation(navController: NavController) {
    composable(
        route = Screen.Splash.route,
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        SplashScreen(navController = navController)
    }

    composable(
        route = Screen.Login.route + "?message={message}",
        arguments = listOf(
            navArgument("message") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) { backStackEntry ->
        val message = backStackEntry.arguments?.getString("message")
        LoginScreen(navController = navController, message = message)
    }

    composable(
        route = Screen.SchoolSelection.route + "?message={message}",
        arguments = listOf(
            navArgument("message") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) { backStackEntry ->
        val message = backStackEntry.arguments?.getString("message")
        SchoolSelectionScreen(navController = navController, message = message)
    }
}

private fun NavGraphBuilder.dashboardNavigation(navController: NavHostController) {
    composable(
        route = "main_screen?tab={tab}",
        arguments = listOf(
            navArgument("tab") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        ),
        enterTransition = {
            fadeIn(animationSpec = tween(100))
        },
    ) { backStackEntry ->
        val initialTab = backStackEntry.arguments?.getString("tab")
        BottomBarLayout(rootNavController = navController, initialTab = initialTab)
    }
}

private fun NavGraphBuilder.letterNavigation(navController: NavController) {
    composable(
        route = Screen.LetterList.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterListScreen(navController = navController)
    }

    composable(
        route = Screen.LetterCreate.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterCreateScreen(
            navController = navController
        )
    }

    composable(
        route = Screen.LetterDetail.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterDetailScreen(
            navController = navController
        )
    }

    composable(
        route = Screen.LetterRevise.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        LetterReviseScreen(
            navController = navController
        )
    }
}

private fun NavGraphBuilder.attendanceNavigation(navController: NavController) {
    composable(
        route = Screen.Attendance.route,
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) {
        AttendanceScreen(navController = navController)
    }

    composable(
        route = Screen.AttendanceHistory.route,
        enterTransition = { fadeIn(animationSpec = tween(400)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) }
    ) {
        AttendanceHistoryScreen(navController = navController)
    }
}

private fun NavGraphBuilder.profileNavigation(navController: NavController) {
    composable(
        route = Screen.EditProfile.route,
        enterTransition = {
            fadeIn(animationSpec = tween(400))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300))
        }
    ) {
        com.android.coreapp.ui.screen.profile.edit.EditProfileScreen(
            navController = navController
        )
    }

    composable(Screen.PrivacyPolicy.route) {
        LegalScreen(
            title = "Kebijakan Privasi",
            content = """
                Terakhir Diperbarui: 10 Februari 2026

                Kebijakan Privasi ini menjelaskan bagaimana SMANSA ("kami", atau "kita") mengumpulkan, menggunakan, dan membagikan informasi Anda saat Anda menggunakan aplikasi seluler kami ("Aplikasi"). Kami berkomitmen untuk melindungi data pribadi dan privasi Anda sesuai dengan standar global dan peraturan lokal.

                1. Informasi yang Kami Kumpulkan
                Kami mengumpulkan beberapa jenis informasi untuk menyediakan layanan pendidikan, administrasi sekolah, dan pengalaman pengguna yang aman.
                Penting: Semua data pribadi yang tercantum di bawah ini awalnya dikumpulkan secara offline oleh administrasi sekolah selama proses pendaftaran resmi. Aplikasi ini berfungsi sebagai antarmuka digital untuk melihat dan memperbarui data yang ada — aplikasi ini tidak mengumpulkan informasi pribadi baru secara independen dari pengguna.

                A. Data Pribadi & Identitas (Sangat Sensitif)
                • Identifikasi Resmi: NIK, nomor Kartu Keluarga (KK), nomor Akta Kelahiran, NISN, NIPD, NIP (ID Pegawai), dan NPWP.
                • Demografi: Nama lengkap, jenis kelamin, agama, golongan darah, tempat dan tanggal lahir, kewarganegaraan, dan status perkawinan.
                • Info Fisik: Tinggi badan, berat badan, lingkar kepala, dan kebutuhan khusus (kondisi disabilitas).

                B. Akun & Otentikasi
                • Info Profil: Email, email sekunder, foto profil (avatar), dan izin peran.
                • Otentikasi: Password yang di-hash dan kode verifikasi. Otentikasi ditangani melalui alur login berbasis web yang aman.
                • Data Sesi: Alamat IP, user agent, riwayat login (negara, jenis browser, model perangkat, arsitektur CPU, versi OS), dan timestamp.

                C. Keluarga & Bantuan Sosial
                • Info Orang Tua/Wali: Nama, NIK, pendidikan, pekerjaan, penghasilan, dan rincian kontak.
                • Dukungan Sosial: Status kelayakan KPS/PKH, KIP, dan PIP termasuk alasan persetujuan atau penolakan.
                • Rumah Tangga: Alamat rumah (RT/RW, kelurahan, kota, kode pos), jenis tempat tinggal, dan jumlah saudara kandung.

                D. Akademik & Administratif
                • Catatan Sekolah: Nama kelas, tingkat kelas, tahun akademik, dan data wali kelas.
                • Surat & Dokumen: Subjek, jenis surat, status, lampiran, dan riwayat pemrosesan dokumen.
                • Data Staf: Status perkawinan staf, nama pasangan/NIP/pekerjaan.

                E. Pengidentifikasi Nasional & Regional
                • Negara/Wilayah: Kode negara dan pengidentifikasi regional yang digunakan untuk klasifikasi administratif (misalnya, provinsi, kota, kecamatan). Aplikasi tidak mengumpulkan data lokasi GPS yang tepat.
                • Info Perjalanan: Jarak ke sekolah, waktu tempuh, dan moda transportasi (dilaporkan sendiri oleh sekolah).

                2. Bagaimana Kami Menggunakan Informasi Anda
                Kami menggunakan data yang dikumpulkan untuk tujuan berikut:
                • Administrasi Pendidikan: Mengelola catatan siswa dan staf (siap Dapodik).
                • Penyampaian Layanan: Memproses surat resmi sekolah, dokumen, dan pelacakan akademik.
                • Keamanan & Otentikasi: Melindungi akun Anda dari akses yang tidak sah melalui pemantauan riwayat login dan sesi yang aman.
                • Logistik Sekolah: Klasifikasi administratif untuk zonasi sekolah atau perencanaan transportasi.
                • Komunikasi: Mengirimkan pemberitahuan penting terkait kegiatan sekolah atau status administrasi.

                3. Berbagi Data dan Layanan Pihak Ketiga
                Kami tidak menjual data pribadi Anda kepada pihak ketiga. Data dibagikan hanya dalam kondisi berikut:
                • Otoritas Sekolah: Guru dan administrator yang berwenang memiliki akses ke data yang relevan untuk tujuan pendidikan.
                • Penyedia Infrastruktur: Aplikasi menggunakan Cloudflare untuk keamanan, kinerja, dan pengiriman konten. Cloudflare dapat memproses data teknis terbatas (alamat IP, header permintaan) sebagai bagian dari layanannya.
                • Tanpa Analitik atau Iklan: Aplikasi tidak mengintegrasikan SDK analitik, iklan, atau pelacakan pihak ketiga mana pun.
                • Kepatuhan Hukum: Jika diwajibkan oleh hukum, peraturan pemerintah (misalnya, Kementerian Pendidikan/Dapodik), atau proses hukum.

                4. Keamanan Data
                Mengingat sifat data yang sangat sensitif (seperti NIK dan nomor Kartu Keluarga), kami menerapkan langkah-langkah keamanan yang ketat:
                • Enkripsi: Pengidentifikasi sensitif dan password dienkripsi atau di-hash.
                • Kontrol Akses: Akses data dibatasi berdasarkan peran pengguna (Izin).
                • Pemantauan: Setiap upaya login dicatat untuk mendeteksi dan mencegah aktivitas mencurigakan.

                5. Cookie dan Otentikasi
                Aplikasi menggunakan cookie sesi semata-mata untuk tujuan otentikasi — untuk menjaga Anda tetap masuk saat menggunakan Aplikasi. Cookie ini:
                • Tidak digunakan untuk iklan, pelacakan, atau analitik.
                • Disimpan secara lokal di perangkat Anda dan kedaluwarsa saat Anda keluar.
                • Tidak mengumpulkan atau mengirimkan data ke pihak ketiga.

                6. Retensi dan Penghapusan Data
                Masa Retensi: Data pribadi Anda disimpan di server sekolah sendiri yang berlokasi di Indonesia dan disimpan selama masa pendaftaran Anda di sekolah (biasanya 3 tahun untuk SMP/SMA). Pengembang aplikasi tidak secara independen menyimpan atau mengontrol data ini — sekolah adalah pengontrol data.

                Penonaktifan Akun: Anda dapat meminta penonaktifan akun melalui pengaturan Aplikasi. Setelah penonaktifan:
                • Kredensial login Anda dinonaktifkan dan Anda tidak lagi dapat mengakses Aplikasi.
                • Profil Anda tidak lagi terlihat oleh pengguna lain di dalam Aplikasi.

                Batasan Penghapusan Data: Catatan siswa, guru, dan staf adalah bagian dari sistem data pendidikan nasional (Dapodik) yang dikelola oleh Kementerian Pendidikan RI. Karena persyaratan peraturan, data tertentu (seperti NISN, NIP, dan catatan pendaftaran) tidak dapat dihapus secara permanen dari sistem sekolah, karena hal itu akan mempengaruhi integritas catatan pendidikan nasional.

                7. Privasi Anak
                Aplikasi ini dirancang untuk siswa (biasanya berusia 12 tahun ke atas). Kami mengumpulkan data sensitif anak di bawah umur secara ketat untuk administrasi sekolah resmi. Dengan menggunakan Aplikasi ini, orang tua atau wali diakui telah memberikan persetujuan melalui proses pendaftaran resmi sekolah.
                Data anak di bawah umur dikelola oleh sekolah sesuai dengan peraturan pendidikan Indonesia (Dapodik).

                8. Lokasi Penyimpanan Data
                Semua data disimpan di server yang berlokasi di Indonesia. Aplikasi tidak mentransfer data pribadi ke server di luar Indonesia.

                9. Informasi Kontak
                Jika Anda memiliki pertanyaan atau kekhawatiran mengenai Kebijakan Privasi ini, silakan hubungi kami:
                Kontak: Muhammad Fauzan Gifari Dzul Fahmi (fauzan.gifari30@gmail.com) atau Akhmad Qasim (aqas513@icloud.com).
            """.trimIndent(),
            navController = navController
        )
    }

    composable(Screen.TermsConditions.route) {
        LegalScreen(
            title = "Syarat & Ketentuan",
            content = """
                Dengan menggunakan aplikasi ini, Anda setuju untuk terikat oleh syarat dan ketentuan berikut:
                
                1. Penggunaan Layanan
                Aplikasi ini disediakan untuk mendukung kegiatan administrasi dan informasi di lingkungan SMAN 1 Samarinda. Penggunaan di luar tujuan tersebut dilarang.
                
                2. Tanggung Jawab Akun
                Anda bertanggung jawab penuh untuk menjaga kerahasiaan akun dan password Anda. Segala aktivitas yang terjadi di bawah akun Anda adalah tanggung jawab Anda.
                
                3. Perubahan Ketentuan
                Kami berhak mengubah syarat dan ketentuan ini sewaktu-waktu. Perubahan akan diinformasikan melalui aplikasi.
            """.trimIndent(),
            navController = navController
        )
    }
}

