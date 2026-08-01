package com.android.feature.extracurricular.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.extracurricular.ui.JoinState

/**
 * Membership pill worn on top of a club poster.
 *
 * Only the states that report something get a pill — [JoinState.Idle] draws nothing, since a
 * badge on every untouched club would say the same thing over and over. The fill is the card
 * surface rather than a colour wash, so the label stays legible over any artwork; the status
 * colour is carried by the icon and text.
 */
@Composable
fun MembershipBadge(
    joinState: JoinState,
    modifier: Modifier = Modifier,
) {
    if (joinState == JoinState.Idle) return

    val color: Color = when (joinState) {
        JoinState.Joined -> Success
        JoinState.Pending -> Warning
        JoinState.Rejected -> Error
        JoinState.Idle -> TextSecondaryLight
    }
    val text: String = when (joinState) {
        JoinState.Joined -> "Sudah bergabung"
        JoinState.Pending -> "Menunggu"
        JoinState.Rejected -> "Ditolak"
        JoinState.Idle -> ""
    }
    val icon: ImageVector = when (joinState) {
        JoinState.Joined -> Icons.Filled.CheckCircle
        JoinState.Pending -> Icons.Filled.Schedule
        else -> Icons.Filled.Cancel
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}
