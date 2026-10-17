package com.android.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================================
// DESIGN SYSTEM COLORS — SMANSA (see .docs/Color.md)
//
// This file has two parts:
//   1. RAW PALETTE TOKENS — plain, theme-independent constants. Used to build
//      the Material color schemes and the AppColors holders (see AppColors.kt,
//      Theme.kt). Prefixed Light*/Dark* for role tokens, scaled 100..900 for
//      brand/semantic ramps.
//   2. THEME-AWARE SHIMS — top-level properties with @Composable getters that
//      resolve to the active light/dark value via LocalAppColors. These keep
//      the historical identifier names (Primary, Success, TextPrimaryLight, …)
//      so existing call sites stay unchanged but now react to the theme.
// ============================================================================

// ---------------------------------------------------------------------------
// 1. RAW PALETTE TOKENS
// ---------------------------------------------------------------------------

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
// Cool blue-gray neutrals (GitHub-dark family) to match the #161B22 -> #0D1117
// body gradient; replaces the previous purple-tinted ramp.
val DarkMainColor       = Color(0xFFF0F6FC)
val DarkTextPrimary     = Color(0xFFC9D1D9)
val DarkTextSecondary   = Color(0xFF8B949E)
val DarkTextDisabled    = Color(0xFF6E7681)
val DarkActionActive    = Color(0xFF8B949E)
val DarkActionFocus     = Color(0xFF21262D)
val DarkActionDisabled  = Color(0xFF484F58)
val DarkActionHover     = Color(0xFF262C36)
val DarkActionSelected  = Color(0xFF2D333B)
val DarkDivider         = Color(0xFF21262D)
val DarkOutlineBorder   = Color(0xFF30363D)
val DarkInputBorder     = Color(0xFF30363D)
val DarkBackdrop        = Color(0xFF010409)

// ---------- CUSTOM — LIGHT ----------
val LightSnackbar    = Color(0xFF1A0E33)
val LightBodyBg      = Color(0xFFF4F5F3)
val LightPaperBg     = Color(0xFFFFFFFF)
val LightTableHeader = Color(0xFFF6F7FB)
val LightChatBg      = Color(0xFFF7F6FA)
val LightTrackBg     = Color(0xFFF0F2F8)
val LightGreyLight   = Color(0xFFFAFAFA)

// ---------- CUSTOM — DARK ----------
// Surfaces sit a step above the body gradient so cards/bars/sheets read as elevated.
val DarkSnackbar    = Color(0xFFE6EDF3)
val DarkBodyBg      = Color(0xFF0D1117)  // opaque body fill (BackgroundBodySolid), matches gradient bottom
val DarkPaperBg     = Color(0xFF1C2128)  // card / surface / bottom bar / top bar
val DarkTableHeader = Color(0xFF21262D)
val DarkChatBg      = Color(0xFF22272E)
val DarkTrackBg     = Color(0xFF30363D)
val DarkGreyLight   = Color(0xFF21262D)

// Dark body background is a vertical gradient (top -> bottom) rather than a flat fill.
val DarkGradientBgTop    = Color(0xFF161B22)
val DarkGradientBgBottom = Color(0xFF0D1117)

// Home sky backdrop (decorative clouds/stars/leaf scene behind the header). Dark reuses
// DarkGradientBgTop/Bottom above — same night-sky value as the app-root gradient.
val SkyGradientTopLight    = Color(0xFFFCFCFD)
val SkyGradientBottomLight = Color(0xFFE0E3E9)

val White = Color(0xFFFFFFFF)

// ---------- STATIC NEUTRALS & BRAND (theme-independent) ----------
val WhiteNeutral = Color(0xFFFFFFFF)
val BlackNeutral = Color(0xFF000000)

// Social Media Colors (fixed brand colors, never themed)
val Facebook = Color(0xFF4267B2)
val Twitter = Color(0xFF1DA1F2)
val LinkedIn = Color(0xFF007BB6)
val GitHub = Color(0xFF272727)
val GooglePlus = Color(0xFFDB4437)

// Service icon tints for the Beranda menu grid. Identity, not status: these say *which service*
// a tile is, so they must never be swapped for Primary/Info/Warning and friends, which move with
// the theme and mean something else entirely. Fixed in both themes for the same reason a brand
// colour is - a service that changes colour at dusk reads as a different service. Each one is
// checked against both tile surfaces (white, and the dark elevated card).
val ServiceBlue = Color(0xFF007AFF)
val ServiceTeal = Color(0xFF34BFAE)
val ServiceBrown = Color(0xFF9A6B4F)
val ServiceYellow = Color(0xFFF5C518)
val ServiceOrange = Color(0xFFF2792B)
// Figma `service/orange` in dark, for [AppColors.actionOrange] only: the Beranda tiles keep [ServiceOrange].
val ServiceOrangeDark = Color(0xFFFA873C)
val ServiceRed = Color(0xFFE5484D)
val ServiceCyan = Color(0xFF0EA5C9)
val ServiceGreen = Color(0xFF2FA84F)
val ServiceIndigo = Color(0xFF4C5FD7)
val ServicePink = Color(0xFFE0518F)

// Menu tile card. Light leans on a shadow against the paper background; dark cannot - a #1C2128
// card on the #161B22 -> #0D1117 body gradient is nearly invisible, and a shadow adds nothing on
// a dark ground - so it gets a lighter surface and a hairline stroke instead.
val MenuTileSurfaceDark = Color(0xFF262C34)
val MenuTileStrokeDark = Color(0xFF39414B)

// ---------------------------------------------------------------------------
// 2. THEME-AWARE SHIMS
//    Historical names kept so existing call sites stay unchanged. Each reads
//    the active AppColors (light or dark) provided by CoreAppTheme.
//    NOTE: these are @Composable getters — usable only from @Composable scope.
// ---------------------------------------------------------------------------

private inline val appColors: AppColors
    @Composable @ReadOnlyComposable get() = LocalAppColors.current

// ---------- Primary ----------
val Primary: Color            @Composable @ReadOnlyComposable get() = appColors.primary
val PrimaryLight: Color       @Composable @ReadOnlyComposable get() = appColors.primaryContainer
val PrimaryDark: Color        @Composable @ReadOnlyComposable get() = appColors.onPrimaryContainer
val Primary8: Color           @Composable @ReadOnlyComposable get() = appColors.primary.copy(alpha = 0.08f)
val Primary16: Color          @Composable @ReadOnlyComposable get() = appColors.primary.copy(alpha = 0.16f)
val Primary24: Color          @Composable @ReadOnlyComposable get() = appColors.primary.copy(alpha = 0.24f)
val Primary32: Color          @Composable @ReadOnlyComposable get() = appColors.primary.copy(alpha = 0.32f)
val Primary38: Color          @Composable @ReadOnlyComposable get() = appColors.primary.copy(alpha = 0.38f)

// ---------- Secondary ----------
val Secondary: Color          @Composable @ReadOnlyComposable get() = appColors.secondary
val SecondaryLight: Color     @Composable @ReadOnlyComposable get() = appColors.secondaryLight
val SecondaryDark: Color      @Composable @ReadOnlyComposable get() = appColors.secondaryDark

// ---------- Error ----------
val Error: Color              @Composable @ReadOnlyComposable get() = appColors.error
val ErrorLight: Color         @Composable @ReadOnlyComposable get() = appColors.errorLight
val ErrorDark: Color          @Composable @ReadOnlyComposable get() = appColors.errorDark
val Error8: Color             @Composable @ReadOnlyComposable get() = appColors.error.copy(alpha = 0.08f)
val Error16: Color            @Composable @ReadOnlyComposable get() = appColors.error.copy(alpha = 0.16f)

// ---------- Warning ----------
val Warning: Color            @Composable @ReadOnlyComposable get() = appColors.warning
val WarningLight: Color       @Composable @ReadOnlyComposable get() = appColors.warningLight
val WarningDark: Color        @Composable @ReadOnlyComposable get() = appColors.warningDark
val Warning8: Color           @Composable @ReadOnlyComposable get() = appColors.warning.copy(alpha = 0.08f)
val Warning16: Color          @Composable @ReadOnlyComposable get() = appColors.warning.copy(alpha = 0.16f)

// ---------- Info ----------
val Info: Color               @Composable @ReadOnlyComposable get() = appColors.info
val InfoLight: Color          @Composable @ReadOnlyComposable get() = appColors.infoLight
val InfoDark: Color           @Composable @ReadOnlyComposable get() = appColors.infoDark
val Info8: Color              @Composable @ReadOnlyComposable get() = appColors.info.copy(alpha = 0.08f)
val Info16: Color             @Composable @ReadOnlyComposable get() = appColors.info.copy(alpha = 0.16f)

// ---------- Success ----------
val Success: Color            @Composable @ReadOnlyComposable get() = appColors.success
val SuccessLight: Color       @Composable @ReadOnlyComposable get() = appColors.successLight
val SuccessDark: Color        @Composable @ReadOnlyComposable get() = appColors.successDark
val Success8: Color           @Composable @ReadOnlyComposable get() = appColors.success.copy(alpha = 0.08f)
val Success16: Color          @Composable @ReadOnlyComposable get() = appColors.success.copy(alpha = 0.16f)

// Status badge text, for use on the matching *16 tint. See AppColors.successText.
val SuccessText: Color        @Composable @ReadOnlyComposable get() = appColors.successText
val WarningText: Color        @Composable @ReadOnlyComposable get() = appColors.warningText
val ErrorText: Color          @Composable @ReadOnlyComposable get() = appColors.errorText
val InfoText: Color           @Composable @ReadOnlyComposable get() = appColors.infoText
// Figma `service/orange` as a button fill, light or dark. See AppColors.actionOrange.
val ActionOrange: Color       @Composable @ReadOnlyComposable get() = appColors.actionOrange
// The neutral badge ("Belum Presensi"): secondary text on its own 16 % tint.
val Neutral16: Color          @Composable @ReadOnlyComposable get() = appColors.textSecondary.copy(alpha = 0.16f)

// ---------- Accent ----------
val Accent: Color             @Composable @ReadOnlyComposable get() = appColors.accent
val AccentLight: Color        @Composable @ReadOnlyComposable get() = appColors.accentLight
val AccentDark: Color         @Composable @ReadOnlyComposable get() = appColors.accentDark

// ---------- Text (historical *Light / *Dark suffixed names) ----------
/** Strongest text tone, a step above [TextPrimaryLight]. For headings/emphasis. */
val MainColor: Color          @Composable @ReadOnlyComposable get() = appColors.mainColor
val TextPrimaryLight: Color   @Composable @ReadOnlyComposable get() = appColors.textPrimary
val TextSecondaryLight: Color @Composable @ReadOnlyComposable get() = appColors.textSecondary
val TextDisabledLight: Color  @Composable @ReadOnlyComposable get() = appColors.textDisabled
val TextPrimaryDark: Color    @Composable @ReadOnlyComposable get() = appColors.textPrimary
val TextSecondaryDark: Color  @Composable @ReadOnlyComposable get() = appColors.textSecondary
val TextDisabledDark: Color   @Composable @ReadOnlyComposable get() = appColors.textDisabled

// ---------- Backgrounds / surfaces ----------
val BackgroundDefaultLight: Color @Composable @ReadOnlyComposable get() = appColors.background
// Opaque body fill, kept solid even in dark mode (where [BackgroundDefaultLight] is transparent so
// the root gradient shows through). Use this for component fills that must stay opaque — pickers,
// code blocks, timeline nodes, sheets, sub-headers.
val BackgroundBodySolid: Color    @Composable @ReadOnlyComposable get() = appColors.bodySolid
val BackgroundPaperLight: Color   @Composable @ReadOnlyComposable get() = appColors.surface
val BackgroundChatLight: Color    @Composable @ReadOnlyComposable get() = appColors.chatBg
val BackgroundGreyLight: Color    @Composable @ReadOnlyComposable get() = appColors.greyBg
val TableHeaderLight: Color       @Composable @ReadOnlyComposable get() = appColors.tableHeader
val TrackLight: Color             @Composable @ReadOnlyComposable get() = appColors.track
val BackgroundDefaultDark: Color  @Composable @ReadOnlyComposable get() = appColors.background
val BackgroundPaperDark: Color    @Composable @ReadOnlyComposable get() = appColors.surface
val BackgroundChatDark: Color     @Composable @ReadOnlyComposable get() = appColors.chatBg
val BackgroundGreyDark: Color     @Composable @ReadOnlyComposable get() = appColors.greyBg
val TableHeaderDark: Color        @Composable @ReadOnlyComposable get() = appColors.tableHeader
val TrackDark: Color              @Composable @ReadOnlyComposable get() = appColors.track

// ---------- M3 surface container tiers ----------
// Same values MaterialTheme.colorScheme.surfaceContainer* resolve to; named here so a screen can
// reach a tier without going through the ColorScheme.
val SurfaceContainerLowest: Color  @Composable @ReadOnlyComposable get() = appColors.surfaceContainerLowest
val SurfaceContainerLow: Color     @Composable @ReadOnlyComposable get() = appColors.surfaceContainerLow
val SurfaceContainer: Color        @Composable @ReadOnlyComposable get() = appColors.surfaceContainer
val SurfaceContainerHigh: Color    @Composable @ReadOnlyComposable get() = appColors.surfaceContainerHigh
val SurfaceContainerHighest: Color @Composable @ReadOnlyComposable get() = appColors.surfaceContainerHighest
/** Translucent tint over a blurred backdrop — [AppColors.glassTint]. */
val GlassTint: Color               @Composable @ReadOnlyComposable get() = appColors.glassTint

// ---------- Action ----------
val ActionActiveLight: Color      @Composable @ReadOnlyComposable get() = appColors.actionActive
val ActionHoverLight: Color       @Composable @ReadOnlyComposable get() = appColors.actionHover
val ActionSelectedLight: Color    @Composable @ReadOnlyComposable get() = appColors.actionSelected
val ActionDisabledLight: Color    @Composable @ReadOnlyComposable get() = appColors.actionDisabled
val ActionDisabledBgLight: Color  @Composable @ReadOnlyComposable get() = appColors.actionDisabledBg
val ActionFocusLight: Color       @Composable @ReadOnlyComposable get() = appColors.actionFocus
val ActionActiveDark: Color       @Composable @ReadOnlyComposable get() = appColors.actionActive
val ActionHoverDark: Color        @Composable @ReadOnlyComposable get() = appColors.actionHover
val ActionSelectedDark: Color     @Composable @ReadOnlyComposable get() = appColors.actionSelected
val ActionDisabledDark: Color     @Composable @ReadOnlyComposable get() = appColors.actionDisabled
val ActionDisabledBgDark: Color   @Composable @ReadOnlyComposable get() = appColors.actionDisabledBg
val ActionFocusDark: Color        @Composable @ReadOnlyComposable get() = appColors.actionFocus

// ---------- Divider / borders ----------
val DividerLight: Color       @Composable @ReadOnlyComposable get() = appColors.divider
val DividerDark: Color        @Composable @ReadOnlyComposable get() = appColors.divider
val InputBorderLight: Color   @Composable @ReadOnlyComposable get() = appColors.inputBorder
val InputBorderDark: Color    @Composable @ReadOnlyComposable get() = appColors.inputBorder

// ---------- Misc surfaces ----------
val AvatarDefaultLight: Color @Composable @ReadOnlyComposable get() = appColors.avatarDefault
val AvatarDefaultDark: Color  @Composable @ReadOnlyComposable get() = appColors.avatarDefault
val SnackbarBgLight: Color    @Composable @ReadOnlyComposable get() = appColors.snackbar
val SnackbarBgDark: Color     @Composable @ReadOnlyComposable get() = appColors.snackbar
val TooltipBgLight: Color     @Composable @ReadOnlyComposable get() = appColors.tooltip
val TooltipBgDark: Color      @Composable @ReadOnlyComposable get() = appColors.tooltip

// ---------- Gradient (TopBar/Header) ----------
val GradientStart: Color      @Composable @ReadOnlyComposable get() = appColors.gradientStart
val GradientEnd: Color        @Composable @ReadOnlyComposable get() = appColors.gradientEnd

// ---------- Home sky backdrop ----------
val SkyGradientTop: Color     @Composable @ReadOnlyComposable get() = appColors.skyGradientTop
val SkyGradientBottom: Color  @Composable @ReadOnlyComposable get() = appColors.skyGradientBottom

// ---------- App root background ----------
/**
 * Vertical brush painted once behind the whole app (see MainActivity). Light mode collapses to a
 * flat [LightBodyBg]; dark mode runs [DarkGradientBgTop] -> [DarkGradientBgBottom]. Screens keep
 * [BackgroundDefaultLight] as their container, which is transparent in dark so this shows through.
 */
val AppBackgroundBrush: Brush
    @Composable @ReadOnlyComposable get() = Brush.verticalGradient(
        listOf(appColors.bodyGradientTop, appColors.bodyGradientBottom),
    )
