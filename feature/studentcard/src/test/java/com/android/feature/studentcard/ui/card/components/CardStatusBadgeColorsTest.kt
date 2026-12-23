package com.android.feature.studentcard.ui.card.components

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.android.core.designsystem.theme.AppColors
import com.android.core.designsystem.theme.DarkAppColors
import com.android.core.designsystem.theme.LightAppColors
import com.android.feature.studentcard.domain.model.StudentCardStatus
import org.junit.Assert.assertTrue
import org.junit.Test

class CardStatusBadgeColorsTest {

    private fun assertReadable(colors: AppColors, page: String) {
        listOf(StudentCardStatus.INCOMPLETE, StudentCardStatus.FORMER_STUDENT).forEach { status ->
            val (ink, fill) = status.badgeColors(colors)
            val inkLuminance = ink.luminance()
            val fillLuminance = fill.compositeOver(colors.bodySolid).luminance()
            val contrast = (maxOf(inkLuminance, fillLuminance) + 0.05f) / (minOf(inkLuminance, fillLuminance) + 0.05f)

            assertTrue("$status on the $page page has a contrast of $contrast", contrast >= 4.5f)
        }
    }

    @Test
    fun `the badge can be read in light mode`() = assertReadable(LightAppColors, "light")

    @Test
    fun `the badge can be read in dark mode`() = assertReadable(DarkAppColors, "dark")
}
