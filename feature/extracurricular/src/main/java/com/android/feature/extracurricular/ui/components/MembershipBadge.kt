package com.android.feature.extracurricular.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.extracurricular.ui.JoinState

/**
 * Compact membership pill for the list card. Unlike the detail screen's pill, this renders
 * all three states — "Belum bergabung" included — so every card states where the student
 * stands rather than leaving the common case blank.
 */
@Composable
fun MembershipBadge(
    joinState: JoinState,
    modifier: Modifier = Modifier,
) {
    val color: Color = when (joinState) {
        JoinState.Joined -> Success
        JoinState.Pending -> Warning
        JoinState.Idle -> TextSecondaryLight
    }
    val text: String = when (joinState) {
        JoinState.Joined -> "Sudah bergabung"
        JoinState.Pending -> "Menunggu persetujuan"
        JoinState.Idle -> "Belum bergabung"
    }
    // The neutral "not joined yet" state carries no icon — it is the default, and an icon
    // would give it the same weight as the two states that actually report progress.
    val icon: ImageVector? = when (joinState) {
        JoinState.Joined -> Icons.Filled.CheckCircle
        JoinState.Pending -> Icons.Filled.Schedule
        JoinState.Idle -> null
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}
