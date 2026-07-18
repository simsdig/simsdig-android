# Color System — Aplikasi Android SMANSA

**Versi:** 1.0
**Tanggal:** 6 Juli 2026
**Basis:** Theme Color SIMSDIG
**Mode:** Light & Dark
**Konteks:** Token warna untuk aplikasi Android (Jetpack Compose + Material 3)

---

## 1. Cara Pakai

Setiap warna punya skala 100–900. Konvensi umum:

- **100–300** → tint terang (background lembut, surface, hover ringan).
- **400** → *light* variant.
- **500** → *main* (warna utama peran tersebut).
- **600** → *dark* variant.
- **700–900** → shade gelap (teks di atas tint, aksen tegas).

Opacity color = warna *main* dengan alpha 8% / 16% / 24% / 32% / 38% (untuk state layer, overlay, disabled).

> Dark mode memakai hue yang sama namun beberapa nilai disesuaikan agar kontras tetap aman di background gelap. Untuk warna brand/semantic, skalanya identik; yang berubah adalah **peran surface, background, teks, dan divider** (kelompok Gray/Extra/Custom).

---

## 2. Primary — Blue

### 2.1 Skala

| Token | Hex | Peran |
|---|---|---|
| primary-100 | `#B0D6FF` | tint paling terang |
| primary-200 | `#8AC2FF` | tint terang |
| primary-300 | `#54A6FF` | tint |
| primary-400 | `#3399FF` | primary light |
| primary-500 | `#007AFF` | **primary main** |
| primary-600 | `#006FE8` | primary dark |
| primary-700 | `#0057B5` | shade |
| primary-800 | `#00438C` | shade gelap |
| primary-900 | `#00336B` | shade paling gelap |

### 2.2 Opacity (base `#007AFF`)

| Token | Alpha |
|---|---|
| primary.o.lighter | 8% |
| primary.o.light | 16% |
| primary.o.main | 24% |
| primary.o.dark | 32% |
| primary.o.darker | 38% |

---

## 3. Secondary — Gray

| Token | Hex | Peran |
|---|---|---|
| secondary-100 | `#EBEBE9` | tint paling terang |
| secondary-200 | `#D0D1D4` | tint terang |
| secondary-300 | `#B9BDBE` | tint |
| secondary-400 | `#A1A4A9` | secondary light |
| secondary-500 | `#8A8D93` | **secondary main** |
| secondary-600 | `#7C7FB4` | secondary dark |
| secondary-700 | `#75787D` | shade |
| secondary-800 | `#6E7176` | shade gelap |
| secondary-900 | `#686A6E` | shade paling gelap |

Opacity (base `#8A8D93`): 8% / 16% / 24% / 32% / 38%.

---

## 4. Info — Blue

| Token | Hex | Peran |
|---|---|---|
| info-100 | `#D0EFFF` | tint paling terang |
| info-200 | `#A2E0FF` | tint terang |
| info-300 | `#73D0FF` | tint |
| info-400 | `#46C1FF` | info light |
| info-500 | `#16B1FF` | **info main** |
| info-600 | `#149FE6` | info dark |
| info-700 | `#1396D9` | shade |
| info-800 | `#128ECC` | shade gelap |
| info-900 | `#1085BF` | shade paling gelap |

Opacity (base `#16B1FF`): 8% / 16% / 24% / 32% / 38%.

---

## 5. Success — Green

| Token | Hex | Peran |
|---|---|---|
| success-100 | `#C0EECC` | tint paling terang |
| success-200 | `#A2E5B3` | tint terang |
| success-300 | `#77D990` | tint |
| success-400 | `#5DD27A` | success light |
| success-500 | `#34C759` | **success main** |
| success-600 | `#2FB551` | success dark |
| success-700 | `#258D3F` | shade |
| success-800 | `#1D6D31` | shade gelap |
| success-900 | `#165425` | shade paling gelap |

Opacity (base `#34C759`): 8% / 16% / 24% / 32% / 38%.

---

## 6. Warning — Yellow

| Token | Hex | Peran |
|---|---|---|
| warning-100 | `#FCEFB0` | tint paling terang |
| warning-200 | `#FAE9AA` | tint terang |
| warning-300 | `#F8DD6A` | tint |
| warning-400 | `#F7D633` | warning light |
| warning-500 | `#F5CC00` | **warning main** |
| warning-600 | `#DFBA00` | warning dark |
| warning-700 | `#AE9100` | shade |
| warning-800 | `#877000` | shade gelap |
| warning-900 | `#675600` | shade paling gelap |

Opacity (base `#F5CC00`): 8% / 16% / 24% / 32% / 38%.

---

## 7. Error — Red

| Token | Hex | Peran |
|---|---|---|
| error-100 | `#FFC2BF` | tint paling terang |
| error-200 | `#FFA5A0` | tint terang |
| error-300 | `#FF7C74` | tint |
| error-400 | `#FF6259` | error light |
| error-500 | `#FF3B30` | **error main** |
| error-600 | `#E8362C` | error dark |
| error-700 | `#B52A22` | shade |
| error-800 | `#8C201A` | shade gelap |
| error-900 | `#681914` | shade paling gelap |

Opacity (base `#FF3B30`): 8% / 16% / 24% / 32% / 38%.

---

## 8. Gray / Black — Peran Aksi & Teks

Kelompok ini yang paling berbeda antara light dan dark mode karena memetakan **teks, aksi, divider, border, dan overlay**.

### 8.1 Light Mode

| Token | Hex | Peran |
|---|---|---|
| action.focus | `#EAE9EC` | state focus |
| action.disabled | `#D5D4D8` | elemen disabled |
| text.disabled | `#C0BECC` | teks disabled |
| — | `#A3AB81` | — |
| action.active | `#9793 9E` → `#97939E` | ikon/aksi aktif |
| text.secondary | `#6D6777` | teks sekunder |
| — | `#5B5164` | — |
| text.primary | `#433C50` | teks utama |

### 8.2 Extra (Light)

| Token | Hex | Peran |
|---|---|---|
| main.color | `#2E263D` | warna dasar teks/brand netral |
| action.hover | `#F2F2F3` | hover ringan |
| action.selected | `#EEEEEF` | item terpilih |
| divider | `#E6E5E8` | garis pembatas |
| outline.border | `#CDCBD0` | border |
| input.border | `#D1CFD4` | border input |
| backdrop.overlay | `#96929E` | overlay modal/scrim |

### 8.3 Gray Opacity (Light, base `#2E263D`)

| Token | Alpha |
|---|---|
| gray.o.lighter | 8% |
| gray.o.light | 16% |
| gray.o.main | 24% |
| gray.o.dark | 32% |
| gray.o.darker | 38% |

### 8.4 Dark Mode

| Token | Hex | Peran |
|---|---|---|
| action.focus | `#433F5D` | state focus |
| action.disabled | `#686A80` | elemen disabled |
| text.disabled | `#6B6480` | teks disabled |
| — | `#7A7692` | — |
| action.active | `#8C86A3` | ikon/aksi aktif |
| text.secondary | `#5763FC` → `#B7B3D0` | teks sekunder |
| — | `#9C9ACC` | — |
| text.primary | `#D5D1EA` | teks utama |

> Catatan: pada dark mode, teks utama menjadi terang (`#D5D1EA`) dan surface menjadi gelap, kebalikan dari light mode.

### 8.5 Extra (Dark)

| Token | Hex | Peran |
|---|---|---|
| main.color | `#E7E3FC` | warna dasar teks/brand netral (terang) |
| action.hover | `#3C3B56` | hover ringan |
| action.selected | `#403C59` | item terpilih |
| divider | `#474360` | garis pembatas |
| outline.border | `#5B5774` | border |
| input.border | `#595572` | border input |
| backdrop.overlay | `#15102B` | overlay modal/scrim |

### 8.6 Gray Opacity (Dark, base `#E7E3FC`)

| Token | Alpha |
|---|---|
| primary.o.lighter | 8% (Default) |
| primary.o.light | 16% (Hover) |
| primary.o.main | 24% (Active) |
| primary.o.dark | 32% (Active) |
| primary.o.darker | 38% (Active) |

---

## 9. Custom Color

### 9.1 Light Mode

| Token | Hex | Peran |
|---|---|---|
| snackbar | `#1A0E33` | background snackbar |
| body.bg | `#F4F5F3` | background body |
| paper.bg | `#FFFFFF` | background kertas/surface |
| table.header | `#F6F7FB` | header tabel |
| chat.bg | `#F7F6FA` | background chat |
| track.bg | `#F0F2F8` | background track (slider/scroll) |
| grey.light | `#FAFAFA` | abu terang |

### 9.2 Dark Mode

| Token | Hex | Peran |
|---|---|---|
| snackbar | `#F7F4FF` | background snackbar |
| body.bg | `#28243D` | background body |
| paper.bg | `#312D4B` | background kertas/surface |
| table.header | `#3D3759` | header tabel |
| chat.bg | `#373452` | background chat |
| track.bg | `#474360` | background track |
| grey.light | `#373350` | abu terang (versi gelap) |

---

## 10. Pemetaan ke Material 3 ColorScheme

| Slot M3 | Light | Dark |
|---|---|---|
| primary | `#007AFF` | `#3399FF` |
| onPrimary | `#FFFFFF` | `#00336B` |
| primaryContainer | `#B0D6FF` | `#00438C` |
| onPrimaryContainer | `#00336B` | `#B0D6FF` |
| secondary | `#8A8D93` | `#A1A4A9` |
| onSecondary | `#FFFFFF` | `#2E263D` |
| tertiary | `#16B1FF` | `#46C1FF` |
| error | `#FF3B30` | `#FF6259` |
| onError | `#FFFFFF` | `#681914` |
| background | `#F4F5F3` | `#28243D` |
| onBackground | `#433C50` | `#D5D1EA` |
| surface | `#FFFFFF` | `#312D4B` |
| onSurface | `#433C50` | `#D5D1EA` |
| onSurfaceVariant | `#6D6777` | `#B7B3D0` |
| outline | `#CDCBD0` | `#5B5774` |
| outlineVariant | `#E6E5E8` | `#474360` |
| scrim | `#96929E` | `#15102B` |

Warna semantic (success/warning/info) di luar slot standar M3 didefinisikan sebagai token custom (lihat §12).

---

## 11. Implementasi Compose — Color.kt

```kotlin
import androidx.compose.ui.graphics.Color

// ---------- PRIMARY (Blue) ----------
val Primary100 = Color(0xFFB0D6FF)
val Primary200 = Color(0xFF8AC2FF)
val Primary300 = Color(0xFF54A6FF)
val Primary400 = Color(0xFF3399FF)
val Primary500 = Color(0xFF007AFF) // main
val Primary600 = Color(0xFF006FE8)
val Primary700 = Color(0xFF0057B5)
val Primary800 = Color(0xFF00438C)
val Primary900 = Color(0xFF00336B)

// ---------- SECONDARY (Gray) ----------
val Secondary100 = Color(0xFFEBEBE9)
val Secondary200 = Color(0xFFD0D1D4)
val Secondary300 = Color(0xFFB9BDBE)
val Secondary400 = Color(0xFFA1A4A9)
val Secondary500 = Color(0xFF8A8D93) // main
val Secondary600 = Color(0xFF7C7FB4)
val Secondary700 = Color(0xFF75787D)
val Secondary800 = Color(0xFF6E7176)
val Secondary900 = Color(0xFF686A6E)

// ---------- INFO (Blue) ----------
val Info100 = Color(0xFFD0EFFF)
val Info200 = Color(0xFFA2E0FF)
val Info300 = Color(0xFF73D0FF)
val Info400 = Color(0xFF46C1FF)
val Info500 = Color(0xFF16B1FF) // main
val Info600 = Color(0xFF149FE6)
val Info700 = Color(0xFF1396D9)
val Info800 = Color(0xFF128ECC)
val Info900 = Color(0xFF1085BF)

// ---------- SUCCESS (Green) ----------
val Success100 = Color(0xFFC0EECC)
val Success200 = Color(0xFFA2E5B3)
val Success300 = Color(0xFF77D990)
val Success400 = Color(0xFF5DD27A)
val Success500 = Color(0xFF34C759) // main
val Success600 = Color(0xFF2FB551)
val Success700 = Color(0xFF258D3F)
val Success800 = Color(0xFF1D6D31)
val Success900 = Color(0xFF165425)

// ---------- WARNING (Yellow) ----------
val Warning100 = Color(0xFFFCEFB0)
val Warning200 = Color(0xFFFAE9AA)
val Warning300 = Color(0xFFF8DD6A)
val Warning400 = Color(0xFFF7D633)
val Warning500 = Color(0xFFF5CC00) // main
val Warning600 = Color(0xFFDFBA00)
val Warning700 = Color(0xFFAE9100)
val Warning800 = Color(0xFF877000)
val Warning900 = Color(0xFF675600)

// ---------- ERROR (Red) ----------
val Error100 = Color(0xFFFFC2BF)
val Error200 = Color(0xFFFFA5A0)
val Error300 = Color(0xFFFF7C74)
val Error400 = Color(0xFFFF6259)
val Error500 = Color(0xFFFF3B30) // main
val Error600 = Color(0xFFE8362C)
val Error700 = Color(0xFFB52A22)
val Error800 = Color(0xFF8C201A)
val Error900 = Color(0xFF681914)

// ---------- GRAY / TEXT — LIGHT ----------
val LightMainColor      = Color(0xFF2E263D)
val LightTextPrimary    = Color(0xFF433C50)
val LightTextSecondary  = Color(0xFF6D6777)
val LightTextDisabled   = Color(0xFFC0BECC)
val LightActionActive   = Color(0xFF97939E)
val LightActionFocus    = Color(0xFFEAE9EC)
val LightActionDisabled = Color(0xFFD5D4D8)
val LightActionHover    = Color(0xFFF2F2F3)
val LightActionSelected = Color(0xFFEEEEEF)
val LightDivider        = Color(0xFFE6E5E8)
val LightOutlineBorder  = Color(0xFFCDCBD0)
val LightInputBorder    = Color(0xFFD1CFD4)
val LightBackdrop       = Color(0xFF96929E)

// ---------- GRAY / TEXT — DARK ----------
val DarkMainColor       = Color(0xFFE7E3FC)
val DarkTextPrimary     = Color(0xFFD5D1EA)
val DarkTextSecondary   = Color(0xFFB7B3D0)
val DarkTextDisabled    = Color(0xFF6B6480)
val DarkActionActive    = Color(0xFF8C86A3)
val DarkActionFocus     = Color(0xFF433F5D)
val DarkActionDisabled  = Color(0xFF686A80)
val DarkActionHover     = Color(0xFF3C3B56)
val DarkActionSelected  = Color(0xFF403C59)
val DarkDivider         = Color(0xFF474360)
val DarkOutlineBorder   = Color(0xFF5B5774)
val DarkInputBorder     = Color(0xFF595572)
val DarkBackdrop        = Color(0xFF15102B)

// ---------- CUSTOM — LIGHT ----------
val LightSnackbar    = Color(0xFF1A0E33)
val LightBodyBg      = Color(0xFFF4F5F3)
val LightPaperBg     = Color(0xFFFFFFFF)
val LightTableHeader = Color(0xFFF6F7FB)
val LightChatBg      = Color(0xFFF7F6FA)
val LightTrackBg     = Color(0xFFF0F2F8)
val LightGreyLight   = Color(0xFFFAFAFA)

// ---------- CUSTOM — DARK ----------
val DarkSnackbar    = Color(0xFFF7F4FF)
val DarkBodyBg      = Color(0xFF28243D)
val DarkPaperBg     = Color(0xFF312D4B)
val DarkTableHeader = Color(0xFF3D3759)
val DarkChatBg      = Color(0xFF373452)
val DarkTrackBg     = Color(0xFF474360)
val DarkGreyLight   = Color(0xFF373350)

val White = Color(0xFFFFFFFF)
```

---

## 12. Token Semantic Tambahan (di luar ColorScheme M3)

```kotlin
import androidx.compose.runtime.staticCompositionLocalOf

// Warna peran yang tidak tercakup slot standar M3
data class SmansaColors(
    val success: Color,
    val onSuccess: Color,
    val warning: Color,
    val onWarning: Color,
    val info: Color,
    val onInfo: Color,
    val snackbar: Color,
    val tableHeader: Color,
    val chatBg: Color,
    val trackBg: Color,
    val divider: Color,
    val inputBorder: Color,
)

val LightSmansaColors = SmansaColors(
    success = Success500, onSuccess = White,
    warning = Warning500, onWarning = LightMainColor,
    info    = Info500,    onInfo    = White,
    snackbar = LightSnackbar,
    tableHeader = LightTableHeader,
    chatBg = LightChatBg,
    trackBg = LightTrackBg,
    divider = LightDivider,
    inputBorder = LightInputBorder,
)

val DarkSmansaColors = SmansaColors(
    success = Success400, onSuccess = Success900,
    warning = Warning400, onWarning = Warning900,
    info    = Info400,    onInfo    = Info900,
    snackbar = DarkSnackbar,
    tableHeader = DarkTableHeader,
    chatBg = DarkChatBg,
    trackBg = DarkTrackBg,
    divider = DarkDivider,
    inputBorder = DarkInputBorder,
)

val LocalSmansaColors = staticCompositionLocalOf { LightSmansaColors }
```

---

## 13. ColorScheme — Theme.kt

```kotlin
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

val SmansaLightColorScheme = lightColorScheme(
    primary            = Primary500,
    onPrimary          = White,
    primaryContainer   = Primary100,
    onPrimaryContainer = Primary900,
    secondary          = Secondary500,
    onSecondary        = White,
    secondaryContainer = Secondary100,
    onSecondaryContainer = LightMainColor,
    tertiary           = Info500,
    onTertiary         = White,
    error              = Error500,
    onError            = White,
    errorContainer     = Error100,
    onErrorContainer   = Error900,
    background         = LightBodyBg,
    onBackground       = LightTextPrimary,
    surface            = LightPaperBg,
    onSurface          = LightTextPrimary,
    surfaceVariant     = LightActionSelected,
    onSurfaceVariant   = LightTextSecondary,
    outline            = LightOutlineBorder,
    outlineVariant     = LightDivider,
    scrim              = LightBackdrop,
)

val SmansaDarkColorScheme = darkColorScheme(
    primary            = Primary400,
    onPrimary          = Primary900,
    primaryContainer   = Primary800,
    onPrimaryContainer = Primary100,
    secondary          = Secondary400,
    onSecondary        = DarkMainColor,
    secondaryContainer = Secondary800,
    onSecondaryContainer = Secondary100,
    tertiary           = Info400,
    onTertiary         = Info900,
    error              = Error400,
    onError            = Error900,
    errorContainer     = Error800,
    onErrorContainer   = Error100,
    background         = DarkBodyBg,
    onBackground       = DarkTextPrimary,
    surface            = DarkPaperBg,
    onSurface          = DarkTextPrimary,
    surfaceVariant     = DarkActionSelected,
    onSurfaceVariant   = DarkTextSecondary,
    outline            = DarkOutlineBorder,
    outlineVariant     = DarkDivider,
    scrim              = DarkBackdrop,
)
```

---

## 14. Theme Composable

```kotlin
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun SmansaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SmansaDarkColorScheme else SmansaLightColorScheme
    val extraColors = if (darkTheme) DarkSmansaColors else LightSmansaColors

    CompositionLocalProvider(LocalSmansaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            // typography = SmansaTypography,
            // shapes = SmansaShapes,
            content = content
        )
    }
}

// Akses warna semantic:
// val success = LocalSmansaColors.current.success
```

---

## 15. XML Resources (interop / View system)

### 15.1 `res/values/colors.xml` (default / light)

```xml
<resources>
    <!-- Primary -->
    <color name="primary_100">#B0D6FF</color>
    <color name="primary_500">#007AFF</color>
    <color name="primary_900">#00336B</color>
    <!-- Semantic -->
    <color name="info_500">#16B1FF</color>
    <color name="success_500">#34C759</color>
    <color name="warning_500">#F5CC00</color>
    <color name="error_500">#FF3B30</color>
    <!-- Text & surface (light) -->
    <color name="text_primary">#433C50</color>
    <color name="text_secondary">#6D6777</color>
    <color name="text_disabled">#C0BECC</color>
    <color name="body_bg">#F4F5F3</color>
    <color name="paper_bg">#FFFFFF</color>
    <color name="divider">#E6E5E8</color>
    <color name="outline_border">#CDCBD0</color>
    <color name="input_border">#D1CFD4</color>
    <color name="backdrop_overlay">#96929E</color>
    <color name="snackbar_bg">#1A0E33</color>
    <color name="white">#FFFFFF</color>
</resources>
```

### 15.2 `res/values-night/colors.xml` (dark)

```xml
<resources>
    <!-- Primary (disesuaikan untuk dark) -->
    <color name="primary_100">#00438C</color>
    <color name="primary_500">#3399FF</color>
    <color name="primary_900">#B0D6FF</color>
    <!-- Semantic (varian dark) -->
    <color name="info_500">#46C1FF</color>
    <color name="success_500">#5DD27A</color>
    <color name="warning_500">#F7D633</color>
    <color name="error_500">#FF6259</color>
    <!-- Text & surface (dark) -->
    <color name="text_primary">#D5D1EA</color>
    <color name="text_secondary">#B7B3D0</color>
    <color name="text_disabled">#6B6480</color>
    <color name="body_bg">#28243D</color>
    <color name="paper_bg">#312D4B</color>
    <color name="divider">#474360</color>
    <color name="outline_border">#5B5774</color>
    <color name="input_border">#595572</color>
    <color name="backdrop_overlay">#15102B</color>
    <color name="snackbar_bg">#F7F4FF</color>
    <color name="white">#FFFFFF</color>
</resources>
```

---

## 16. Catatan Dark Mode

1. **Warna brand/semantic** (primary, info, success, warning, error) memakai hue yang sama; di dark mode dipilih shade yang sedikit lebih terang (mis. primary-400 dan error-400) agar kontras di atas surface gelap tetap nyaman.
2. **Peran container** dibalik: di light, container = tint terang; di dark, container = shade gelap dengan teks tint terang.
3. **Teks & surface** dibalik total: light bertext gelap di surface terang, dark bertext terang (`#D5D1EA`) di surface gelap (`#312D4B`).
4. **Backdrop/scrim** di dark memakai `#15102B` (lebih pekat), di light `#96929E`.
5. Uji kontras akhir dengan WCAG AA (≥ 4.5:1 teks normal) setelah token final Figma diterapkan; nilai dark di sini mengikuti palet gambar dan boleh disesuaikan bila ada hasil final Figma.
6. Beberapa label di sumber (mis. secondary-600 `#7C7FB4`, dan satu baris opacity dark yang berlabel `primary.o.*`) mengikuti gambar apa adanya — verifikasi ke Figma bila terlihat menyimpang dari pola.