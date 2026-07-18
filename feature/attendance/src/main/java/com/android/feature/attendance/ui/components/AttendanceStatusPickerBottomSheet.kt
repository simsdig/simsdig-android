package com.android.feature.attendance.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.attendance.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.domain.model.AttendanceStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceStatusPickerBottomSheet(
    isVisible: Boolean,
    userType: String = "student",
    onStatusSelected: (AttendanceStatus) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible) return

    val availableStatuses = when (userType.lowercase()) {
        "teacher", "staff", "guru", "tendik" -> listOf(
            AttendanceStatus.PERMISSION to "Izin",
            AttendanceStatus.BUSINESS_TRIP to "Dinas"
        )
        else -> listOf(
            AttendanceStatus.PERMISSION to "Izin"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPaperLight,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon
            Icon(
                painter = painterResource(id = R.drawable.ic_description_24),
                contentDescription = "Status Selection",
                modifier = Modifier.size(48.dp),
                tint = Info
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Title
            Text(
                text = "Pilih Status Presensi",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Description
            Text(
                text = "Anda berada di luar zona sekolah. Silakan pilih status presensi.",
                fontSize = 13.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Status Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                availableStatuses.forEach { (status, label) ->
                    Button(
                        onClick = {
                            onStatusSelected(status)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary
                        )
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CustomFontFamily,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Cancel Button (just dismiss)
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = androidx.compose.ui.graphics.Color.LightGray
                )
            ) {
                Text(
                    text = "Batal",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
