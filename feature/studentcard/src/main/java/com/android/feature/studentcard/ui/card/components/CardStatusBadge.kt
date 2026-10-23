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
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.ErrorLight
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.SuccessLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.WarningLight
import com.android.feature.studentcard.domain.model.StudentCardStatus

@Composable
fun CardStatusBadge(
    status: StudentCardStatus,
    modifier: Modifier = Modifier,
) {
    val label = status.badgeLabel ?: return
    val (foreground, background) = status.colors()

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

@Composable
private fun StudentCardStatus.colors(): Pair<Color, Color> = when (this) {
    StudentCardStatus.INCOMPLETE -> Warning to WarningLight
    StudentCardStatus.FORMER_STUDENT -> Error to ErrorLight
    StudentCardStatus.READY, StudentCardStatus.UNKNOWN -> Success to SuccessLight
}
