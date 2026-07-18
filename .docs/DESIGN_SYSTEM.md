# Design System — Aplikasi Android

## SMA Negeri 1 Samarinda / SMANSA

**Versi:** 1.0
**Tanggal:** 6 Juli 2026
**Status:** Draft awal
**Acuan utama:** Figma SIMSDIG Design System
**Gaya visual:** Clean Glassmorphism
**Konteks:** Aplikasi profil sekolah interaktif dan informatif
**Basis teknis:** Material 3 (Material You) + Jetpack Compose

---

## 1. Tujuan Design System

Design system ini menjadi panduan visual dan komponen untuk membangun aplikasi Android SMA Negeri 1 Samarinda / SMANSA agar tampilan konsisten, modern, mudah dibaca, adaptif di berbagai ukuran layar, dan sesuai struktur komponen SIMSDIG.

Dokumen ini tidak menggantikan Figma SIMSDIG. Figma tetap menjadi sumber utama. Dokumen ini menjadi jembatan agar implementasi aplikasi tidak berubah menjadi parade kreativitas liar developer yang merasa setiap tombol perlu punya kepribadian sendiri.

---

## 2. Prinsip Desain

### 2.1 Clean
- Whitespace cukup, hindari kepadatan berlebih di layar kecil.
- Efek dekoratif secukupnya.
- Teks pendek dan jelas.
- Layar mudah dipindai dengan satu ibu jari.

### 2.2 Informative
- Informasi penting di atas.
- Gunakan card, badge, dan visual hierarchy.
- Hindari paragraf panjang di layar beranda.
- Detail panjang ditempatkan di screen terpisah.

### 2.3 Interactive
- Gunakan ripple, gesture swipe, pull-to-refresh, dan transisi halus.
- Animasi ringan dan hormat pengaturan reduce motion.
- Interaksi harus punya fungsi, bukan pamer.

### 2.4 Consistent
- Gunakan token warna, tipografi, radius, spacing, dan elevation dari design system ini.
- Jangan membuat komponen baru jika sudah tersedia di Material 3 atau daftar komponen di sini.

### 2.5 Accessible
- Kontras teks memenuhi WCAG AA (rasio ≥ 4.5:1 teks normal).
- Ukuran font memakai `sp` dan hormat pengaturan ukuran teks sistem.
- Touch target minimal 48dp × 48dp.
- Dukung TalkBack, content description, dan navigasi fokus.

---

## 3. Arah Visual Utama

```text
Clean Glassmorphism + Modern School Profile + Light Interface
```

Karakter visual:
- Background light.
- Aksen biru dari SIMSDIG.
- Glass card transparan halus.
- Border lembut.
- Elevation ringan.
- Gradient tipis.
- Rounded corner modern.
- Micro-interaction native (ripple, state layer).

Hindari:
- Tema gelap cyberpunk.
- Blur berlebihan (mahal untuk GPU mobile, boros baterai).
- Terlalu banyak gradient.
- Card transparan dengan teks sulit dibaca.
- Animasi berat / parallax berlebihan.

---

## 4. Source of Truth

### 4.1 Figma SIMSDIG
Sumber utama untuk color token, typography, spacing, radius, border, elevation, icon style, button, card, input, navigasi, dan komponen lain yang sudah tersedia.

### 4.2 Aturan Implementasi
Jika token/komponen sudah ada di Figma → gunakan token/komponen dari Figma.
Jika belum ada → buat token sementara → dokumentasikan → sinkronkan kembali ke Figma.

---

## 5. Design Tokens

> Catatan: nilai token final mengikuti Figma SIMSDIG. Nilai di bawah adalah struktur dan contoh implementasi, bukan pengganti token final.

Token didefinisikan dalam dua bentuk:
- **Jetpack Compose** (`Color`, `Dp`, `TextStyle`) — direkomendasikan.
- **XML resources** (`colors.xml`, `dimens.xml`) — untuk View system / interop.

---

## 6. Color System

Warna dipetakan ke skema Material 3 (`ColorScheme`). Nilai hex adalah placeholder; ganti dengan token final Figma.

### 6.1 Brand Color

```text
color.brand.primary
color.brand.primary-pressed
color.brand.primary-active
color.brand.primary-soft
color.brand.secondary
color.brand.accent
```

| Token | Penggunaan | Slot Material 3 |
|---|---|---|
| brand.primary | CTA utama, link aktif, highlight | `primary` |
| brand.primary-soft | background lembut section | `primaryContainer` |
| brand.secondary | aksen pendukung | `secondary` |
| brand.accent | badge prestasi, highlight penting | `tertiary` |

### 6.2 Neutral Color

```text
color.neutral.0
color.neutral.50
color.neutral.100
color.neutral.200
color.neutral.300
color.neutral.500
color.neutral.700
color.neutral.900
```

| Token | Penggunaan | Slot Material 3 |
|---|---|---|
| neutral.0 | surface tertinggi / putih | `surface` / `surfaceBright` |
| neutral.50 | background layar | `surfaceContainerLowest` |
| neutral.100 | surface card | `surfaceContainer` |
| neutral.300 | border / divider | `outlineVariant` |
| neutral.700 | body text | `onSurfaceVariant` |
| neutral.900 | heading | `onSurface` |

### 6.3 Semantic Color

```text
color.success
color.warning
color.danger
color.info
```

| Token | Penggunaan | Slot Material 3 |
|---|---|---|
| success | status berhasil, prestasi, valid | custom `success` |
| warning | pengumuman penting | custom `warning` |
| danger | error, peringatan kritis | `error` / `onError` |
| info | informasi umum | custom `info` |

### 6.4 Contoh ColorScheme (Compose)

```kotlin
// Placeholder — ganti dengan token final Figma SIMSDIG
val SmansaLightColors = lightColorScheme(
    primary            = Color(0xFF1D4ED8),  // brand.primary
    onPrimary          = Color(0xFFFFFFFF),
    primaryContainer   = Color(0xFFDBEAFE),  // brand.primary-soft
    onPrimaryContainer = Color(0xFF0F172A),
    secondary          = Color(0xFF0EA5E9),  // brand.secondary
    tertiary           = Color(0xFFF59E0B),  // brand.accent
    background         = Color(0xFFF8FAFC),  // neutral.50
    onBackground       = Color(0xFF0F172A),  // neutral.900
    surface            = Color(0xFFFFFFFF),  // neutral.0
    onSurface          = Color(0xFF0F172A),  // neutral.900
    onSurfaceVariant   = Color(0xFF334155),  // neutral.700
    outlineVariant     = Color(0xFFCBD5E1),  // neutral.300
    error              = Color(0xFFDC2626),  // danger
    onError            = Color(0xFFFFFFFF),
)

// Warna semantic tambahan (di luar ColorScheme standar M3)
object SmansaSemantic {
    val success = Color(0xFF16A34A)
    val warning = Color(0xFFD97706)
    val info    = Color(0xFF2563EB)
}
```

---

## 7. Glassmorphism

Glassmorphism dibuat sebagai utility agar konsisten. Gunakan salah satu pendekatan:

1. **Blur asli** — `Modifier.blur` / `RenderEffect.createBlurEffect()` untuk mem-blur konten di belakang (Android 12 / API 31+).
2. **Fallback semi-solid** — untuk API < 31 atau perangkat lemah, pakai surface semi-transparan solid tanpa blur.

> Aturan penting: blur mahal secara GPU dan baterai. Batasi glass pada elemen kecil/menonjol (app bar, hero card, floating element, modal). Jangan mem-blur seluruh layar yang scroll.

### 7.1 Glass Tokens

```kotlin
object GlassTokens {
    val bgDefault     = Color.White.copy(alpha = 0.68f)
    val borderDefault = Color.White.copy(alpha = 0.38f)
    val blurDefault   = 20.dp

    val bgStrong      = Color.White.copy(alpha = 0.82f)
    val borderStrong  = Color.White.copy(alpha = 0.48f)
    val blurStrong    = 28.dp

    val bgSoft        = Color.White.copy(alpha = 0.52f)
    val borderSoft    = Color.White.copy(alpha = 0.28f)
    val blurSoft      = 14.dp
}
```

### 7.2 Glass Modifier (API 31+ dengan fallback)

```kotlin
fun Modifier.glassSurface(
    background: Color = GlassTokens.bgDefault,
    border: Color = GlassTokens.borderDefault,
    blur: Dp = GlassTokens.blurDefault,
    shape: Shape = RoundedCornerShape(24.dp),
): Modifier = this
    .clip(shape)
    .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Modifier.blur(radius = blur, edgeTreatment = BlurredEdgeTreatment(shape))
        else Modifier // fallback: tanpa blur, andalkan surface semi-solid
    )
    .background(background, shape)
    .border(1.dp, border, shape)
    .shadow(elevation = 8.dp, shape = shape, clip = false)
```

### 7.3 Level Glass

| Token | Alpha BG | Blur | Penggunaan |
|---|---:|---:|---|
| glass.surface | 0.68 | 20dp | Card highlight umum |
| glass.surface-strong | 0.82 | 28dp | App bar, modal, bottom sheet |
| glass.surface-soft | 0.52 | 14dp | Overlay ringan, chip di atas gambar |

### 7.4 Glass Usage Rules

Gunakan glass untuk:
- Top App Bar (glass strong).
- Hero card.
- Floating menu / FAB container.
- Stat card.
- Card kepala sekolah & pejabat.
- Card prestasi unggulan.
- Program card.
- Overlay teks pada gambar fasilitas.
- Bottom sheet / modal / dialog.

Jangan gunakan glass berat untuk:
- Artikel panjang (screen detail berita).
- List / tabel panjang.
- Form panjang.
- Konten yang butuh keterbacaan tinggi.
- Latar seluruh layar yang scroll cepat.

---

## 8. Typography

Font mengikuti Figma SIMSDIG. Jika belum final:

```text
Primary font: Plus Jakarta Sans
Fallback: Inter, Roboto, sans-serif
```

> Daftarkan font sebagai `FontFamily` (Compose) atau font resource (XML). Sertakan Roboto sebagai fallback aman karena selalu tersedia.

### 8.1 Type Scale

Ukuran memakai `sp`.

| Peran | Slot M3 | Ukuran (sp) | Line height | Penggunaan |
|---|---|---:|---:|---|
| Display | displayLarge | 40 | 48 | Hero title |
| H1 | headlineLarge | 32 | 40 | Judul screen |
| H2 | headlineMedium | 28 | 36 | Judul section |
| H3 | headlineSmall | 22 | 28 | Judul card besar |
| H4 | titleLarge | 20 | 26 | Judul card |
| Body Large | bodyLarge | 16 | 26 | Deskripsi penting |
| Body | bodyMedium | 16 | 24 | Teks umum |
| Body Small | bodySmall | 14 | 20 | Meta, tanggal, caption |
| Caption | labelSmall | 12 | 16 | Label kecil |
| Button | labelLarge | 14–16 | 20 | Teks tombol |

> Pada tablet/foldable (Expanded), Display boleh dinaikkan ke 48–56sp.

### 8.2 Font Weight

| Weight | Penggunaan |
|---|---|
| 400 Regular | Body |
| 500 Medium | Menu, label |
| 600 SemiBold | Card title, button |
| 700 Bold | Heading |
| 800 ExtraBold | Hero title |

### 8.3 Line Height

| Elemen | Line Height |
|---|---|
| Heading | 110% – 120% |
| Body | 150% – 170% |
| Caption | 140% |

### 8.4 Contoh Typography (Compose)

```kotlin
val SmansaTypography = Typography(
    displayLarge  = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 48.sp),
    headlineLarge = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.Bold,      fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium= TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.Bold,      fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold,  fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge    = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold,  fontSize = 20.sp, lineHeight = 26.sp),
    bodyLarge     = TextStyle(fontFamily = Inter,       fontWeight = FontWeight.Normal,    fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium    = TextStyle(fontFamily = Inter,       fontWeight = FontWeight.Normal,    fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall     = TextStyle(fontFamily = Inter,       fontWeight = FontWeight.Normal,    fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge    = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold,  fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall    = TextStyle(fontFamily = Inter,       fontWeight = FontWeight.Medium,    fontSize = 12.sp, lineHeight = 16.sp),
)
```

---

## 9. Spacing System

Skala spacing memakai `dp`.

| Token | Value | Penggunaan |
|---|---:|---|
| space.1 | 4dp | jarak sangat kecil |
| space.2 | 8dp | jarak icon-label |
| space.3 | 12dp | jarak elemen kecil |
| space.4 | 16dp | padding standar / edge margin layar |
| space.5 | 20dp | padding card kecil |
| space.6 | 24dp | gap antar card |
| space.8 | 32dp | padding section kecil |
| space.10 | 40dp | gap section |
| space.12 | 48dp | padding section |
| space.16 | 64dp | jarak antar section besar |
| space.20 | 80dp | section besar (tablet) |
| space.24 | 96dp | hero besar (expanded) |

> Edge margin layar: 16dp (Compact), 24dp (Medium), 24–32dp (Expanded).

```kotlin
object Spacing {
    val s1 = 4.dp;  val s2 = 8.dp;  val s3 = 12.dp; val s4 = 16.dp
    val s5 = 20.dp; val s6 = 24.dp; val s8 = 32.dp;  val s10 = 40.dp
    val s12 = 48.dp; val s16 = 64.dp; val s20 = 80.dp; val s24 = 96.dp
}
```

---

## 10. Radius System

| Token | Value | Penggunaan | Shape M3 |
|---|---:|---|---|
| radius.sm | 8dp | badge, chip kecil, input kecil | extraSmall |
| radius.md | 12dp | button, input, text field | small |
| radius.lg | 16dp | card kecil | medium |
| radius.xl | 24dp | card besar, glass card | large |
| radius.2xl | 32dp | hero card, bottom sheet, modal | extraLarge |
| radius.full | 999dp | pill, avatar, FAB, chip | CircleShape |

```kotlin
val SmansaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small      = RoundedCornerShape(12.dp),
    medium     = RoundedCornerShape(16.dp),
    large      = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
```

---

## 11. Elevation System

Android memakai elevation (tonal elevation + shadow).

| Token | Elevation | Penggunaan | Level M3 |
|---|---:|---|---|
| elevation.sm | 1dp | card ringan | Level 1 |
| elevation.md | 3dp | card pressed | Level 2 |
| elevation.lg | 6dp | glass card besar | Level 3 |
| elevation.xl | 8–12dp | modal, floating menu, bottom sheet | Level 4–5 |

```kotlin
object Elevation {
    val sm = 1.dp
    val md = 3.dp
    val lg = 6.dp
    val xl = 8.dp
}
```

> Untuk glass card, kombinasikan elevation rendah + drop shadow lembut via `spotColor`/`ambientColor`.

---

## 12. Layout & Adaptive System

Gunakan **WindowSizeClass** untuk layout adaptif.

### 12.1 Window Size Class

| Size Class | Lebar (dp) | Perangkat umum | Layout |
|---|---|---|---|
| Compact | < 600dp | Ponsel portrait | 1 kolom, bottom nav |
| Medium | 600–840dp | Foldable, landscape, tablet kecil | 2 kolom, nav rail |
| Expanded | ≥ 840dp | Tablet, foldable terbuka | 2–3 kolom, nav rail/drawer permanen |

### 12.2 Content Max Width

| Size Class | Max content width |
|---|---:|
| Compact | 100% - 32dp (margin 16dp) |
| Medium | ~600dp konten utama |
| Expanded | ~840–1040dp, terpusat |

### 12.3 Grid

| Size Class | Kolom | Gutter |
|---|---:|---:|
| Compact | 1 (list) / 2 (grid card) | 16dp |
| Medium | 2 | 20dp |
| Expanded | 3 | 24dp |

### 12.4 Section Padding Vertikal

| Size Class | Padding Y |
|---|---:|
| Compact | 32–40dp |
| Medium | 48dp |
| Expanded | 56–64dp |

### 12.5 Breakpoint Referensi

```text
compact-min : 360dp
compact-max : 599dp
medium-min  : 600dp
medium-max  : 839dp
expanded-min: 840dp
```

Grid adaptif:
```kotlin
LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 160.dp)) { /* card */ }
```

---

## 13. Iconography

Ikon mengikuti style SIMSDIG.

Aturan:
- Style konsisten, jangan campur outline & filled acak.
- Ukuran default: 24dp (aksi utama), 20dp (inline/kecil), area sentuh 48dp.
- Ikon mendukung label, bukan mengganti informasi penting.
- Sediakan `contentDescription` untuk ikon fungsional; `null` untuk dekoratif.

Rekomendasi library:
- Material Symbols / Material Icons (paling native, `Icons.*`).
- Lucide (via drawable vector) jika ingin selaras dengan brand.

---

## 14. Component System

Komponen mengikuti Material 3, diberi karakter glass sesuai token SMANSA.

| Kebutuhan | Komponen Android |
|---|---|
| Navigasi | TopAppBar + NavigationBar + NavigationDrawer |
| Tombol | Button / FilledTonalButton / OutlinedButton / TextButton / FAB |
| Card | Card / ElevatedCard / OutlinedCard + GlassCard |
| Hero | Hero header + Quick Action Grid/Chips |
| Section header | Composable `SectionHeader` |
| Statistik | `StatCard` |
| Profil | `ProfileCard` |
| Carousel | HorizontalPager / LazyRow |
| Berita | `NewsCard` |
| Prestasi | `AchievementCard` |
| Fasilitas | `FacilityCard` (image + overlay) |
| Input & search | TextField / SearchBar |
| Badge & chips | Badge / AssistChip / FilterChip |
| Modal | ModalBottomSheet / Dialog |
| Info kontak | Info section / screen |

---

## 15. Navigation

### 15.1 Struktur Navigasi

```text
TopAppBar        : Logo/nama + Search + aksi
NavigationBar    : 3–5 destinasi utama (bottom nav)
NavigationDrawer : menu lengkap (semua item)
CTA SPMB         : item menonjol / FAB
```

### 15.2 Menu Lengkap (Drawer)

```text
Beranda
Tentang
Berita
Program
Ekstrakurikuler
Prestasi
Alumni
Sarana & Prasarana
Kompetisi
E-Learning
SPMB
```

### 15.3 Bottom Navigation (Compact)

Pilih 4–5 destinasi paling sering diakses; sisanya ke drawer:

```text
[Beranda]  [Berita]  [Prestasi]  [SPMB]  [Menu]
```

- `Beranda`, `Berita`, `Prestasi` = destinasi inti.
- `SPMB` = CTA utama (warna primary / badge).
- `Menu` = buka Navigation Drawer.

### 15.4 TopAppBar (glass)

- Gunakan glass strong.
- Pinned atau collapse via `TopAppBarScrollBehavior`.
- Logo/nama sekolah kiri, ikon search & aksi kanan.
- Active state pada nav bar jelas (indikator pill).

### 15.5 Adaptive Navigation

| Size Class | Pola navigasi |
|---|---|
| Compact | NavigationBar (bottom) + Drawer |
| Medium | NavigationRail |
| Expanded | NavigationRail / Drawer permanen |

### 15.6 Behavior

- Item aktif punya indikator jelas (warna + label).
- Drawer submenu bisa expand/collapse.
- SPMB selalu mudah ditemukan.
- Dukung tombol Back sistem & prediktif back gesture.

---

## 16. Button

### 16.1 Variant

| Variant | Komponen M3 | Penggunaan |
|---|---|---|
| Primary | `Button` (Filled) | CTA utama |
| Secondary | `FilledTonalButton` | CTA pendukung |
| Outline | `OutlinedButton` | Aksi ringan |
| Ghost | `TextButton` | Menu & aksi minor |
| Glass | `Button` + `glassSurface` | CTA di atas hero/gambar |
| Danger | `Button` warna `error` | Aksi destruktif |

### 16.2 Size

| Size | Tinggi | Catatan |
|---|---:|---|
| Small | 40dp | Tetap ≥ 48dp touch target |
| Medium | 48dp | Default, aman untuk touch |
| Large | 56dp | CTA utama menonjol |

> Apa pun tinggi visual tombol, area sentuh minimal 48dp.

### 16.3 State

- Enabled (default)
- Pressed (ripple + state layer)
- Focused (keyboard/D-pad/aksesibilitas)
- Disabled (alpha diturunkan)
- Loading (indikator + aksi disabled sementara)

---

## 17. Card

### 17.1 Variant

| Variant | Komponen | Penggunaan |
|---|---|---|
| Default Card | `Card` / `OutlinedCard` | Konten umum |
| Glass Card | `Card` + `glassSurface` | Konten highlight |
| Image Card | `Card` + `AsyncImage` | Berita, fasilitas, prestasi |
| Profile Card | `Card` | Guru, pejabat, alumni |
| Stat Card | `Card` | Statistik sekolah |
| Program Card | `Card` | Program sekolah |

### 17.2 Card Rules

- Hierarchy jelas.
- Judul maksimal 2 baris (`maxLines = 2`, `TextOverflow.Ellipsis`).
- Deskripsi maksimal 3 baris di beranda.
- Rasio gambar konsisten (lihat §33).
- Pressed state naik sedikit (elevation md), bukan melompat.
- Seluruh card clickable → `Modifier.clickable` + ripple + `role = Button`.

---

## 18. Hero Header

### 18.1 Deskripsi

Header dengan judul "SMANSA", subtitle, CTA, dan Quick Action Grid/Chips sebagai navigasi cepat ke section penting.

### 18.2 Elemen

```text
Title : SMANSA
Subtitle
CTA buttons (Primary + Glass)
Quick action chips / grid (2x3)
Background gradient tipis
Glass highlight card (opsional)
```

### 18.3 Quick Actions

Grid 2×3 atau chip horizontal:

```text
Profil    Prestasi   Guru
Fasilitas  Alumni    SPMB
```

### 18.4 Interaction

- Pressed: scale down halus (0.97) + ripple.
- Tap: navigasi ke screen terkait.
- Compact: chips horizontal scroll atau grid quick action.
- Expanded: grid lebih kaya (opsional, tetap ringan).

---

## 19. Section Header

### 19.1 Elemen

```text
Eyebrow label (labelSmall, warna primary)
Title (headlineMedium)
Description (bodyMedium, onSurfaceVariant)
Optional action ("Lihat semua" → TextButton)
```

### 19.2 Contoh

```text
PRESTASI SMANSA
Jejak prestasi siswa SMA Negeri 1 Samarinda
Berbagai pencapaian akademik dan non-akademik dari tingkat kota hingga nasional.
```

---

## 20. Stat Card

### 20.1 Elemen

```text
Icon (24dp)
Number (headlineMedium/Large)
Label (bodySmall)
Short description (opsional)
```

### 20.2 Rules

- Angka valid, tidak palsu di production.
- Counter animation ringan (`animateIntAsState`) saat pertama tampil.
- Gunakan glass surface untuk stat highlight.

---

## 21. Profile Card

Digunakan untuk: kepala sekolah, wakil kepala sekolah, guru, tenaga kependidikan, alumni.

### 21.1 Elemen

```text
Photo (rasio konsisten)
Name (titleLarge)
Role / position (bodySmall, onSurfaceVariant)
Short description (opsional)
Action detail (opsional → buka bottom sheet/screen)
```

### 21.2 Image Ratio

| Jenis | Ratio |
|---|---|
| Kepala sekolah | 4:5 |
| Guru / Tendik | 1:1 atau 4:5 |
| Alumni | 1:1 atau 4:5 |

---

## 22. Carousel (HorizontalPager / LazyRow)

Digunakan untuk: pejabat, prestasi, alumni, fasilitas.

### 22.1 Rules

- Compact: swipe native (HorizontalPager), tak perlu tombol next/prev.
- Medium/Expanded: boleh tampilkan tombol next/prev.
- Indikator dot bila relevan.
- Autoplay opsional, jangan terlalu cepat, berhenti saat disentuh.
- Item pertama boleh "peek" item berikutnya (contentPadding) agar terlihat bisa di-swipe.

---

## 23. News Card

### 23.1 Elemen

```text
Featured image (16:9)
Category badge
Title (max 2 baris)
Excerpt (max 3 baris)
Date (bodySmall)
Tap → screen detail berita
```

### 23.2 Rules

- Gambar via Coil (`AsyncImage`) dengan placeholder & crossfade.
- Judul `maxLines = 2`, excerpt `maxLines = 3`.
- Seluruh card clickable.

---

## 24. Achievement Card

### 24.1 Elemen

```text
Image / icon
Achievement title
Category (badge)
Level
Year
Short description
```

### 24.2 Category

Akademik, Non-Akademik, Olahraga, Seni, Organisasi, Keagamaan.

### 24.3 Filter

Gunakan `FilterChip` horizontal scroll untuk memfilter kategori.

---

## 25. Facility Card

### 25.1 Elemen

```text
Photo
Glass overlay (gradient scrim bawah)
Facility name
Short description
Tap → detail (bottom sheet / screen)
```

### 25.2 Rules

- Overlay tidak menurunkan keterbacaan → gunakan gradient scrim (`Brush.verticalGradient`) transparan→gelap di bawah.
- Teks putih di atas scrim.
- Detail fasilitas di screen terpisah atau ModalBottomSheet.

---

## 26. Input & Search

### 26.1 Variant

- `OutlinedTextField` / `TextField` (default input).
- `SearchBar` / `DockedSearchBar` (search dengan suggestion).
- `ExposedDropdownMenuBox` (select dropdown).
- `FilterChip` row (filter chips).

### 26.2 Rules

- Placeholder jelas.
- Focus state terlihat (indikator warna primary).
- Error state tersedia (`isError`, `supportingText`).
- Search punya empty state (ilustrasi + teks "Tidak ada hasil").
- `imeAction` sesuai (Search/Done) + `keyboardOptions`.

---

## 27. Badge & Chips

Digunakan untuk: kategori berita, kategori prestasi, status program, filter ekskul.

Variant: Primary, Neutral, Success, Warning, Info, Glass.

Komponen M3: `AssistChip`, `FilterChip`, `SuggestionChip`, `Badge`.

---

## 28. Modal → Bottom Sheet & Dialog

Digunakan untuk: detail pejabat, detail guru, detail prestasi, preview fasilitas, konfirmasi.

Rules:
- **Detail konten** → `ModalBottomSheet` (glass strong / surface solid, drag handle di atas).
- **Konfirmasi / peringatan** → `AlertDialog`.
- Scrim tidak terlalu gelap.
- Ada tombol/gesture tutup (swipe down, tombol close, tombol back).
- Hormati inset & scroll; jangan sampai keyboard menutupi input.

---

## 29. Info & Kontak Section

Isi (di bagian bawah Beranda dan/atau screen "Tentang & Kontak"):
- Logo / nama sekolah
- Alamat
- Kontak (tap nomor → dial, tap email → email)
- Jam operasional
- Link menu penting
- Link kemitraan
- Social media (tap → buka app/browser)
- Copyright

> Jangan pakai glass blur berat di sini; utamakan keterbacaan.

---

## 30. Screen Pattern

### 30.1 Beranda
```text
Hero header + Quick action grid
Ringkasan Tentang (card)
Stat cards (glass)
Featured berita
Featured prestasi
CTA SPMB
```

### 30.2 Tentang
```text
Text summary
Identity card
Foto sekolah (carousel/grid)
```

### 30.3 Mengapa Memilih SMANSA
```text
Section header
Grid 6 benefit card (2 kolom Compact)
```
Benefit: Prestasi akademik, Tenaga pendidik profesional, Fasilitas lengkap, Lingkungan kondusif, Ekstrakurikuler beragam, Alumni berprestasi.

### 30.4 Kepemimpinan
```text
Compact : Card kepala sekolah (besar) → Carousel pejabat (HorizontalPager)
Expanded: Kiri card kepala sekolah, kanan grid pejabat
```

### 30.5 Program
```text
3 program card (Bilingual, Kemitraan, Kokurikuler)
Compact: vertical list / carousel
```

### 30.6 Prestasi
```text
Featured achievement (glass card)
FilterChip kategori (horizontal scroll)
Grid / list achievement
```

### 30.7 Fasilitas
```text
Grid facility card (image + glass overlay)
Tap → detail bottom sheet
```

### 30.8 Berita
```text
Featured news (card besar)
List berita terbaru
CTA "Lihat semua berita"
Pull-to-refresh
```

---

## 31. Motion System

### 31.1 Prinsip
Animasi harus ringan, cepat, natural, tidak mengganggu baca, tidak menggeser layout ekstrem. Hormati reduce motion sistem.

### 31.2 Duration

| Motion | Duration | Token M3 |
|---|---:|---|
| Pressed / ripple feedback | 100–150ms | short |
| Item reveal | 300–500ms | medium |
| Bottom sheet / modal open | 200–300ms | medium |
| Carousel / pager slide | 300–500ms | medium |
| Screen transition | 300–400ms | medium |

### 31.3 Easing

```text
Emphasized / ease-out  → enter (masuk)
Accelerate / ease-in   → exit (keluar)
Standard / ease-in-out → transisi umum
```

Compose: `MotionScheme`, `EaseOut`, `EaseInOut`, atau `FastOutSlowInEasing`.

### 31.4 Motion Rules

- Fade + slide-up halus untuk item reveal (`AnimatedVisibility`).
- Scale kecil (0.97) untuk pressed card.
- Hindari parallax berat & animasi infinite (boros baterai).
- Gunakan shared element / container transform untuk navigasi detail bila memungkinkan.
- Cek reduce motion → matikan animasi non-esensial.

---

## 32. Adaptive Rules

### 32.1 Compact (ponsel)
- Bottom NavigationBar + Drawer.
- 1 kolom (list) / 2 kolom (grid card).
- Carousel via swipe.
- Hero = judul + quick action chips/grid.
- CTA mudah ditekan (≥ 48dp).
- Jarak antar section tetap lega.

### 32.2 Medium (foldable / tablet kecil / landscape)
- NavigationRail.
- 2 kolom.
- Card tetap readable.

### 32.3 Expanded (tablet / foldable terbuka)
- NavigationRail / Drawer permanen.
- 2–3 kolom (list-detail pattern bila cocok).
- Batasi lebar konten teks.
- Hero boleh lebih kaya.

> Uji: rotasi layar, split-screen, foldable posture, font besar, dark theme (bila didukung).

---

## 33. Accessibility Rules

Checklist:
- Kontras teks WCAG AA (≥ 4.5:1 teks normal, ≥ 3:1 teks besar).
- `contentDescription` untuk gambar/ikon informatif; `null` untuk dekoratif.
- Semua tombol punya label yang terbaca TalkBack.
- Touch target minimal 48dp × 48dp.
- Focus/selected state terlihat (keyboard/D-pad/switch access).
- Heading hierarchy jelas (`semantics { heading() }`).
- Dukung font scaling (`sp`) hingga ukuran besar tanpa layout rusak.
- Dukung reduce motion.
- Warna bukan satu-satunya penanda status (tambah ikon/teks).
- Dukung tombol Back & prediktif back gesture.

---

## 34. Image Guidelines

### 34.1 Jenis Gambar
Foto sekolah, guru, kegiatan, fasilitas, prestasi, alumni.

### 34.2 Aturan
- Gunakan gambar asli sekolah bila memungkinkan; hindari stock generik.
- Muat via **Coil** (`AsyncImage`) dengan placeholder, crossfade, dan error state.
- Sediakan versi terkompresi (WebP) dari server; cache otomatis.
- Rasio konsisten; jangan pakai gambar blur kecuali background dekoratif.
- Lazy-load gambar dalam list.

### 34.3 Ratio

| Konten | Ratio |
|---|---|
| Hero image | 16:9 atau 4:3 |
| News card | 16:9 |
| Facility card | 4:3 |
| Profile card | 4:5 |
| Alumni card | 1:1 atau 4:5 |

---

## 35. Copywriting Guidelines

Tone: formal ringan, informatif, profesional, ramah, tidak berlebihan.

Hindari: klaim bombastis tanpa data, kalimat terlalu panjang, promosi terlalu keras, istilah teknis tak perlu.

Contoh headline:
```text
Mengenal SMA Negeri 1 Samarinda
Ruang Belajar untuk Prestasi dan Karakter
Jejak Prestasi Siswa SMANSA
Fasilitas yang Mendukung Pembelajaran Modern
```

> Teks pendek lebih baik di layar sempit. Manfaatkan `maxLines` + ellipsis, sisanya di screen detail.

---

## 36. Implementation Token Example

### 36.1 Compose Theme

```kotlin
@Composable
fun SmansaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmansaLightColors,
        typography  = SmansaTypography,
        shapes      = SmansaShapes,
        content     = content
    )
}
```

### 36.2 XML Resources (interop)

`res/values/colors.xml`
```xml
<resources>
    <color name="brand_primary">#1D4ED8</color>
    <color name="brand_primary_soft">#DBEAFE</color>
    <color name="brand_secondary">#0EA5E9</color>
    <color name="brand_accent">#F59E0B</color>
    <color name="neutral_0">#FFFFFF</color>
    <color name="neutral_50">#F8FAFC</color>
    <color name="neutral_300">#CBD5E1</color>
    <color name="neutral_700">#334155</color>
    <color name="neutral_900">#0F172A</color>
    <color name="success">#16A34A</color>
    <color name="warning">#D97706</color>
    <color name="danger">#DC2626</color>
    <color name="info">#2563EB</color>
</resources>
```

`res/values/dimens.xml`
```xml
<resources>
    <dimen name="space_1">4dp</dimen>
    <dimen name="space_2">8dp</dimen>
    <dimen name="space_3">12dp</dimen>
    <dimen name="space_4">16dp</dimen>
    <dimen name="space_6">24dp</dimen>
    <dimen name="space_8">32dp</dimen>
    <dimen name="space_12">48dp</dimen>
    <dimen name="space_16">64dp</dimen>

    <dimen name="radius_sm">8dp</dimen>
    <dimen name="radius_md">12dp</dimen>
    <dimen name="radius_lg">16dp</dimen>
    <dimen name="radius_xl">24dp</dimen>
    <dimen name="radius_2xl">32dp</dimen>

    <dimen name="touch_target_min">48dp</dimen>
</resources>
```

---

## 37. Reusable Composable Example

```kotlin
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large, // 24dp
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier
        .glassSurface(shape = shape)     // lihat §7.2
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(20.dp)                  // space.5
    Column(modifier = base, content = content)
}

@Composable
fun SectionHeader(
    eyebrow: String,
    title: String,
    description: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Column {
        Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        if (description != null) {
            Spacer(Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) { Text(actionLabel) }
        }
    }
}
```

---

## 38. Component Naming Recommendation

```text
SmansaTopBar
SmansaNavigationBar
SmansaNavigationDrawer
HeroHeader
QuickActionGrid
SectionHeader
GlassCard
StatCard
ProfileCard
LeadershipPager
ProgramCard
AchievementCard
FacilityCard
NewsCard
AlumniCard
SmansaSearchBar
FilterChipRow
InfoFooterSection
DetailBottomSheet
```

---

## 39. Design QA Checklist

- [ ] Semua warna mengikuti token SIMSDIG (ColorScheme).
- [ ] Typography mengikuti token (sp, Type scale).
- [ ] Spacing konsisten (skala dp).
- [ ] Radius konsisten (Shapes).
- [ ] Elevation konsisten (bukan shadow acak).
- [ ] Navigasi mengikuti struktur menu SMANSA (bottom nav + drawer).
- [ ] Glass effect tidak mengganggu readability; ada fallback API < 31.
- [ ] Beranda informatif tanpa satu section terlalu panjang.
- [ ] Compact (ponsel) nyaman satu tangan.
- [ ] Medium (foldable/landscape) rapi.
- [ ] Expanded (tablet) rapi & konten tidak terlalu lebar.
- [ ] CTA SPMB mudah ditemukan.
- [ ] Berita terbaru mudah ditemukan + pull-to-refresh.
- [ ] Direktori guru/tendik mudah dicari (search).
- [ ] Prestasi mudah difilter (FilterChip).
- [ ] Fasilitas tampil visual & jelas.
- [ ] Info kontak lengkap & bisa di-tap (dial/email/maps).
- [ ] Animasi ringan & hormat reduce motion.
- [ ] Touch target ≥ 48dp di semua elemen interaktif.
- [ ] Semua komponen punya state pressed/focused/disabled bila relevan.
- [ ] TalkBack & contentDescription diuji.
- [ ] Font scaling besar tidak merusak layout.

---

## 40. Developer Handoff Checklist

- [ ] Token warna diekspor dari Figma → ColorScheme + colors.xml.
- [ ] Token typography diekspor → Typography + font resources.
- [ ] Font Plus Jakarta Sans/Inter tersedia (+ fallback Roboto).
- [ ] Komponen utama final di Figma.
- [ ] WindowSizeClass diintegrasikan (Compact/Medium/Expanded).
- [ ] Semua screen punya desain minimal Compact + Expanded.
- [ ] Asset gambar dikumpulkan + strategi kompres (WebP) & Coil.
- [ ] Data menu final (bottom nav vs drawer).
- [ ] Content model disepakati (berita, prestasi, guru, fasilitas).
- [ ] Animasi utama & transisi screen dijelaskan.
- [ ] Interaksi pager/filter/search dijelaskan.
- [ ] Empty state dibuat.
- [ ] Loading state dibuat (shimmer/skeleton).
- [ ] Error state dibuat (retry).
- [ ] Offline / no-connection state dipertimbangkan.
- [ ] minSdk & fallback glass (API < 31) diputuskan.

---

## 41. Catatan Penting

1. Glassmorphism adalah aksen, bukan alasan mem-blur seluruh layar. Blur mahal untuk GPU & baterai mobile — batasi pada elemen kecil/menonjol dan sediakan fallback.
2. Readability selalu menang dari estetika.
3. Aplikasi sekolah harus cepat, jelas, dan mudah diakses satu tangan.
4. Navigasi mengikuti struktur menu SMANSA berjalan, diadaptasi ke pola native (bottom nav + drawer).
5. Figma SIMSDIG adalah acuan utama.
6. Semua token final disesuaikan dengan Figma sebelum production.
7. Utamakan pola native Android (Material 3): ripple untuk umpan balik sentuh, bottom sheet untuk detail, WindowSizeClass untuk adaptif.

---

## 42. Rekomendasi Teknis (Stack)

| Kebutuhan | Rekomendasi |
|---|---|
| UI toolkit | Jetpack Compose + Material 3 |
| Navigasi | Navigation Compose |
| Adaptif | `material3-adaptive`, WindowSizeClass |
| Gambar | Coil (`AsyncImage`) |
| Blur/glass | `Modifier.blur` / RenderEffect (API 31+) + fallback |
| Font | Downloadable Fonts / font resource (Plus Jakarta Sans, Inter) |
| minSdk saran | 24+ (fallback glass), fitur blur penuh di 31+ |

---

## 43. Referensi

- Figma SIMSDIG Design System: https://www.figma.com/design/lO3H4kYMXEdDvN3SEX0OnD/SIMSDIG?node-id=7115-41337&t=ti6kNpgEapVEDS1V-1
- Website berjalan SMANSA: https://www.sman1samarinda.sch.id/
- Material 3 (Material Design): https://m3.material.io/
- Jetpack Compose: https://developer.android.com/jetpack/compose
- Window Size Classes: https://developer.android.com/guide/topics/large-screens/support-different-screen-sizes