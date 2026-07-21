package com.android.feature.roombooking.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.roombooking.domain.model.RoomBooking

/** Detail sheet rendered from an already-loaded booking (no single-booking GET endpoint exists). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingDetailBottomSheet(
    booking: RoomBooking,
    cancelling: Boolean,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Detail Peminjaman",
                    fontFamily = CustomFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                    modifier = Modifier.weight(1f),
                )
                BookingStatusPill(status = booking.displayStatus)
            }

            Spacer(modifier = Modifier.size(20.dp))

            DetailRow(label = "Ruangan", value = booking.roomName)
            // A multi-day booking's date range is already spelled out inside timeRange() below,
            // so the standalone "Tanggal" row is only useful (and non-redundant) for a same-day one.
            if (booking.startAt.toLocalDate() == booking.endAt.toLocalDate()) {
                DetailRow(label = "Tanggal", value = BookingFormat.date(booking.startAt))
            }
            DetailRow(label = "Waktu", value = BookingFormat.timeRange(booking.startAt, booking.endAt))
            DetailRow(label = "Keperluan", value = booking.purpose)
            booking.reviewNote?.let { DetailRow(label = "Catatan", value = it) }

            if (booking.canCancel) {
                Spacer(modifier = Modifier.size(20.dp))
                ButtonCustom(
                    text = if (cancelling) "Membatalkan…" else "Batalkan Peminjaman",
                    onClick = onCancel,
                    isFullWidth = true,
                    enabled = !cancelling,
                    backgroundColor = Error,
                    animatedText = true,
                )
            }

            Spacer(modifier = Modifier.size(8.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.padding(bottom = 14.dp)) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            color = TextSecondaryLight,
        )
        Spacer(modifier = Modifier.size(2.dp))
        Text(
            text = value,
            fontFamily = CustomFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryLight,
        )
    }
}
