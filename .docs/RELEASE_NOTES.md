# Release Notes

Histori nama rilis dan catatan rilis (Play Console) untuk SIMSDIG Android.

---

## 2.0.0 (versionCode 4)

**Nama rilis (Play Console → track release name):**
```
2.0.0 (4) – LMS, Presensi QR & Modul Baru
```

**Catatan rilis untuk penguji ("What's new", ID — muat dalam limit 500 karakter Play Console):**
```
Pembaruan besar SIMSDIG v2.0!

• Modul baru: LMS (tugas & materi + LMS guru), Presensi pelajaran via scan QR, Peminjaman ruangan, Jadwal pelajaran, Kalender sekolah
• Prestasi: fitur Tim (kelompok) aktif kembali
• Surat: perbaikan alur revisi & rentang tanggal
• Login dengan Akun Google, ganti kata sandi sendiri di Profil
• Tampilan baru: mode gelap, halaman login & LMS didesain ulang
• Berbagai perbaikan bug & peningkatan performa

Terima kasih sudah membantu menguji aplikasi ini!
```

**Changelog internal (bukan untuk ditampilkan ke tester):**

Fitur baru:
- LMS: modul siswa (redesain course/detail Classroom-style) + LMS guru baru
- Presensi: scan QR untuk presensi pelajaran + deteksi mock location
- Peminjaman ruangan (room booking) — guru & tendik/staf
- Jadwal pelajaran (view-only, filter kelas)
- Kalender sekolah (libur & event)
- Login native Google Sign-In (Credential Manager)
- Ganti kata sandi mandiri di Profil
- Prestasi: fitur Tim (participant type GROUP) + picker anggota
- Dark mode dengan gradient background

Redesain UI:
- Home screen (menu berbasis Ability/permission)
- Login & school selection (animated sky backdrop)
- LMS course list/detail

Perbaikan:
- Surat: baca beginDate/endDate/isPrinted dari lokasi yang benar, fix alur revisi, cap rentang tanggal 90 hari
- Profile: kirim nickname di object profile (bukan user) saat update
- Announcement: hapus filter category chips, polish empty state
- Timezone datepicker & webview

Refactor arsitektur:
- Modularisasi penuh (core:common, core:network, core:designsystem, per-fitur module)
- CASL-style Ability/Access permission model
- Konsolidasi TimePickerField jadi 1 komponen shared

Rilis ini juga menghapus entry sekolah dev-only ("Malik Localhost") yang sebelumnya
tampil unconditional termasuk di build production, dan menghapus
`android:usesCleartextTraffic="true"` global dari manifest karena seluruh endpoint asli
sudah HTTPS.

Commit range: `7e1e1c7..4389332`
