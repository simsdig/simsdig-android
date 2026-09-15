package com.android.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The five M3 tonal tiers and the glass tint. Every tier is one of the existing neutrals — no new
 * hex — and the ColorScheme carries the same values as AppColors, so `MaterialTheme.colorScheme
 * .surfaceContainer*` and the `SurfaceContainer*` shims can never drift apart.
 */
class SurfaceContainerTiersTest {

    private fun AppColors.tiers() = listOf(
        surfaceContainerLowest,
        surfaceContainerLow,
        surfaceContainer,
        surfaceContainerHigh,
        surfaceContainerHighest,
    )

    @Test
    fun `light tiers are the documented neutrals, lowest to highest`() {
        assertEquals(
            listOf(White, LightGreyLight, LightActionHover, LightActionFocus, LightDivider),
            LightAppColors.tiers(),
        )
        assertEquals(
            listOf(0xFFFFFFFF, 0xFFFAFAFA, 0xFFF2F2F3, 0xFFEAE9EC, 0xFFE6E5E8).map { Color(it) },
            LightAppColors.tiers(),
        )
    }

    @Test
    fun `dark tiers are the documented neutrals, lowest to highest`() {
        assertEquals(
            listOf(DarkBodyBg, DarkPaperBg, DarkTableHeader, DarkActionHover, DarkActionSelected),
            DarkAppColors.tiers(),
        )
        assertEquals(
            listOf(0xFF0D1117, 0xFF1C2128, 0xFF21262D, 0xFF262C36, 0xFF2D333B).map { Color(it) },
            DarkAppColors.tiers(),
        )
    }

    @Test
    fun `tiers step monotonically - darker as they rise in light, lighter in dark`() {
        val light = LightAppColors.tiers().map { it.luminance() }
        val dark = DarkAppColors.tiers().map { it.luminance() }
        assertTrue("light $light", light.zipWithNext().all { (lower, higher) -> higher < lower })
        assertTrue("dark $dark", dark.zipWithNext().all { (lower, higher) -> higher > lower })
    }

    @Test
    fun `color schemes resolve every tier to the AppColors value`() {
        val schemeLight = listOf(
            LightColorScheme.surfaceContainerLowest,
            LightColorScheme.surfaceContainerLow,
            LightColorScheme.surfaceContainer,
            LightColorScheme.surfaceContainerHigh,
            LightColorScheme.surfaceContainerHighest,
        )
        val schemeDark = listOf(
            DarkColorScheme.surfaceContainerLowest,
            DarkColorScheme.surfaceContainerLow,
            DarkColorScheme.surfaceContainer,
            DarkColorScheme.surfaceContainerHigh,
            DarkColorScheme.surfaceContainerHighest,
        )
        assertEquals(LightAppColors.tiers(), schemeLight)
        assertEquals(DarkAppColors.tiers(), schemeDark)
    }

    @Test
    fun `glass tint is surface at 70 percent in light and black at 50 percent in dark`() {
        assertEquals(LightAppColors.surface.copy(alpha = 0.70f), LightAppColors.glassTint)
        assertEquals(Color.Black.copy(alpha = 0.50f), DarkAppColors.glassTint)
    }
}
