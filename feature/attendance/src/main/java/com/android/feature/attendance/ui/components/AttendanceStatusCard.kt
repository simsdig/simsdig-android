package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.android.feature.attendance.R
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.Warning

// ============================================================================
// PRESENCE STAMP ROW — the lower half of the Kartu Presensi (see PresenceCard).
//
// Two "stamp slots" (Jam Masuk · Jam Keluar). An unstamped slot shows a ghosted
// --:-- ; a stamped slot shows the recorded time in near-white with a check.
// The slot the user is about to fill is marked with a small accent tick.
// Light-on-dark, meant to sit on the navy presence card.
// ============================================================================

@Composable
fun PresenceStampRow(
    clockInTime: String?,
    clockOutTime: String?,
    checkInMemo: String? = null,
    checkOutMemo: String? = null,
    activeMasuk: Boolean = false,
    activeKeluar: Boolean = false,
    accent: Color = Success,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StampSlot(
                label = "Jam Masuk",
                time = clockInTime,
                active = activeMasuk,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(40.dp)
                    .background(Color(0x1FFFFFFF))
            )
            StampSlot(
                label = "Jam Keluar",
                time = clockOutTime,
                active = activeKeluar,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }

        if (!checkInMemo.isNullOrBlank() || !checkOutMemo.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!checkInMemo.isNullOrBlank()) {
                    MemoInfoRow(label = "Memo masuk", memo = checkInMemo, dotColor = Success)
                }
                if (!checkOutMemo.isNullOrBlank()) {
                    MemoInfoRow(label = "Memo keluar", memo = checkOutMemo, dotColor = Warning)
                }
            }
        }
    }
}

@Composable
private fun StampSlot(
    label: String,
    time: String?,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val stamped = time != null
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (active) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp,
                color = if (active) PresenceOnInkDim else PresenceOnInkMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = time ?: "--:--",
                fontFamily = CustomFontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = if (stamped) PresenceOnInk else PresenceOnInkGhost
            )
            if (stamped) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle_24),
                    contentDescription = null,
                    tint = Success,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun MemoInfoRow(
    label: String,
    memo: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x14FFFFFF))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = label.uppercase(),
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                color = PresenceOnInkMuted
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = memo,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                color = PresenceOnInkDim,
                lineHeight = 18.sp
            )
        }
    }
}
