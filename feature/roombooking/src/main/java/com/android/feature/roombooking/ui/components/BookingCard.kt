package com.android.feature.roombooking.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.roombooking.domain.model.RoomBooking

/** Compact card summarising one of the user's bookings, tapped to open the detail sheet. */
@Composable
fun BookingCard(
    booking: RoomBooking,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = booking.roomName,
                    fontFamily = CustomFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                BookingStatusPill(status = booking.displayStatus)
            }

            Spacer(modifier = Modifier.size(10.dp))
            // A multi-day booking's date range is already spelled out inside timeRange() below,
            // so the standalone date line is only useful (and non-redundant) for a same-day one.
            if (booking.startAt.toLocalDate() == booking.endAt.toLocalDate()) {
                InfoRow(icon = Icons.Outlined.CalendarMonth, text = BookingFormat.date(booking.startAt))
                Spacer(modifier = Modifier.size(4.dp))
            }
            InfoRow(
                icon = Icons.Outlined.Schedule,
                text = BookingFormat.timeRange(booking.startAt, booking.endAt),
            )

            if (booking.purpose.isNotBlank() && booking.purpose != "-") {
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = booking.purpose,
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = TextSecondaryLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            color = TextPrimaryLight,
        )
    }
}
