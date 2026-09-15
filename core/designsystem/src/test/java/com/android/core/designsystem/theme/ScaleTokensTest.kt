package com.android.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The radius steps and type styles added for the onboarding design, and what they must not move. */
class ScaleTokensTest {

    @Test
    fun `border radius reads as one sorted scale with the 4, 20 and 28 dp steps in place`() {
        val scale = listOf(
            BorderRadius.none,
            BorderRadius.xs,
            BorderRadius.sm,
            BorderRadius.md,
            BorderRadius.lg,
            BorderRadius.lgPlus,
            BorderRadius.xl,
            BorderRadius.xlPlus,
            BorderRadius.xxl,
            BorderRadius.full,
        )
        assertEquals(
            listOf(0.dp, 4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 24.dp, 28.dp, 32.dp, 9999.dp),
            scale,
        )
    }

    @Test
    fun `material shapes keep their pre-existing corners`() {
        assertEquals(RoundedCornerShape(8.dp), CoreAppShapes.extraSmall)
        assertEquals(RoundedCornerShape(12.dp), CoreAppShapes.small)
        assertEquals(RoundedCornerShape(16.dp), CoreAppShapes.medium)
        assertEquals(RoundedCornerShape(24.dp), CoreAppShapes.large)
        assertEquals(RoundedCornerShape(32.dp), CoreAppShapes.extraLarge)
    }

    @Test
    fun `subtitle is Plus Jakarta Sans regular 15 over 22`() {
        val style = CustomTypography.subtitle
        assertEquals(PlusJakartaSans, style.fontFamily)
        assertEquals(FontWeight.Normal, style.fontWeight)
        assertEquals(15.sp, style.fontSize)
        assertEquals(22.sp, style.lineHeight)
        assertEquals(0.sp, style.letterSpacing)
    }

    @Test
    fun `row title is Plus Jakarta Sans medium 17 over 24 with titleMedium tracking`() {
        val style = CustomTypography.rowTitle
        assertEquals(PlusJakartaSans, style.fontFamily)
        assertEquals(FontWeight.Medium, style.fontWeight)
        assertEquals(17.sp, style.fontSize)
        assertEquals(24.sp, style.lineHeight)
        assertEquals(Typography.titleMedium.letterSpacing, style.letterSpacing)
        assertEquals(0.15.sp, style.letterSpacing)
    }
}
