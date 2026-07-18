package com.android.feature.achievement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Warning

@Composable
fun AchievementStatusBadge(status: AchievementStatus) {
    val (color, label) = getStatusAttributes(status)

    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            fontFamily = CustomFontFamily
        )
    }
}

@Composable
private fun getStatusAttributes(status: AchievementStatus): Pair<Color, String> {
    return when (status) {
        AchievementStatus.PENDING -> Warning to "Menunggu"
        AchievementStatus.APPROVED -> Success to "Disetujui"
        AchievementStatus.REJECTED -> Error to "Ditolak"
    }
}
