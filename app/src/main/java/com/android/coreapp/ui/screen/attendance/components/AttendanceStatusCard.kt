package com.android.coreapp.ui.screen.attendance.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning

@Composable
fun AttendanceStatusCard(
    clockInTime: String?,
    clockOutTime: String?,
    checkInMemo: String? = null,
    checkOutMemo: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusItem(
                label = "Jam Masuk",
                time = clockInTime ?: "--:--",
                color = if (clockInTime != null) Success else TextSecondaryLight.copy(alpha = 0.3f),
                modifier = Modifier.weight(1f)
            )
            StatusItem(
                label = "Jam Keluar",
                time = clockOutTime ?: "--:--",
                color = if (clockOutTime != null) Warning else TextSecondaryLight.copy(alpha = 0.3f),
                modifier = Modifier.weight(1f)
            )
        }

        if (!checkInMemo.isNullOrBlank() || !checkOutMemo.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BackgroundPaperLight)
                    .border(1.dp, Color(0xFFEEEEEE), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!checkInMemo.isNullOrBlank()) {
                    MemoInfoRow(
                        label = "Memo Masuk",
                        memo = checkInMemo,
                        color = Success
                    )
                }
                if (!checkOutMemo.isNullOrBlank()) {
                    MemoInfoRow(
                        label = "Memo Keluar",
                        memo = checkOutMemo,
                        color = Warning
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusItem(
    label: String,
    time: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(BackgroundPaperLight)
            .border(1.dp, Color(0xFFEEEEEE), RoundedCornerShape(20.dp))
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight
        )
        Text(
            text = time,
            fontFamily = CustomFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun MemoInfoRow(
    label: String,
    memo: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .padding(top = 6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                fontFamily = CustomFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = memo,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                color = TextPrimaryLight,
                lineHeight = 18.sp
            )
        }
    }
}
