package com.android.feature.studentcard.ui.card.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.AppColors
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.LocalAppColors
import com.android.feature.studentcard.domain.model.StudentCardStatus

@Composable
fun CardStatusBadge(
    status: StudentCardStatus,
    modifier: Modifier = Modifier,
) {
    val label = status.badgeLabel ?: return
    val (foreground, background) = status.badgeColors(LocalAppColors.current)

    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = CustomFontFamily,
        color = foreground,
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

private val StudentCardStatus.badgeLabel: String?
    get() = when (this) {
        StudentCardStatus.INCOMPLETE, StudentCardStatus.FORMER_STUDENT -> label
        StudentCardStatus.READY, StudentCardStatus.UNKNOWN -> null
    }

/** Ink and fill. The ink is the text step, the plain status colours cannot be read on their own tint. */
internal fun StudentCardStatus.badgeColors(colors: AppColors): Pair<Color, Color> = when (this) {
    StudentCardStatus.INCOMPLETE -> colors.warningText to colors.warning.copy(alpha = 0.16f)
    StudentCardStatus.FORMER_STUDENT -> colors.errorText to colors.error.copy(alpha = 0.16f)
    StudentCardStatus.READY, StudentCardStatus.UNKNOWN -> colors.successText to colors.success.copy(alpha = 0.16f)
}
