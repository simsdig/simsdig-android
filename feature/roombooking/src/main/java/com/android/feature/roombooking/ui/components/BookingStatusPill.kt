package com.android.feature.roombooking.ui.components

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
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.roombooking.domain.model.BookingDisplayStatus

/** Small status pill tinted by the booking's display status. */
@Composable
fun BookingStatusPill(
    status: BookingDisplayStatus,
    modifier: Modifier = Modifier,
) {
    val color = statusColor(status)
    Text(
        text = status.label,
        color = color,
        fontFamily = CustomFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun statusColor(status: BookingDisplayStatus): Color = when (status) {
    BookingDisplayStatus.PENDING -> Warning
    BookingDisplayStatus.APPROVED -> Success
    BookingDisplayStatus.ONGOING -> Primary
    BookingDisplayStatus.COMPLETED -> Info
    BookingDisplayStatus.REJECTED -> Error
    BookingDisplayStatus.EXPIRED,
    BookingDisplayStatus.CANCELLED,
    BookingDisplayStatus.UNKNOWN -> TextSecondaryLight
}
