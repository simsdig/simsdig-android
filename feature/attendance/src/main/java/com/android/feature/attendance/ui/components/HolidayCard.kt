package com.android.feature.attendance.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceHoliday

// ============================================================================
// LIBUR — the day the school calendar closed.
//
// The server removes the obligation on a holiday, so `slots` comes back empty
// and every widget below used to fall through to its own "nothing here" state:
// the arc drew an empty day and the action bar said "Tidak ada jadwal presensi
// untuk hari ini", which reads as a broken assignment rather than a day off.
// The payload names the day — this is where that name goes.
// ============================================================================

/**
 * Replaces the whole punch flow: there is nothing to press today, so nothing that implies pressing
 * stays on screen. Used only when no override kept a slot running — see [HolidayBanner] for that.
 */
@Composable
fun HolidayCard(
    holiday: AttendanceHoliday,
    dateLabel: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(BackgroundPaperLight)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Info.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar_24),
                contentDescription = null,
                tint = Info,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Libur",
            fontFamily = CustomFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimaryLight
        )

        Spacer(Modifier.height(6.dp))

        // The holiday's own name, which is the whole point of reading the field rather than
        // inferring the day from an empty slot list.
        Text(
            text = holiday.title,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = if (dateLabel.isNotBlank()) "${holiday.kind.label} • $dateLabel" else holiday.kind.label,
            fontFamily = CustomFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        // Said plainly, because the absence of a button is the one thing a reader might otherwise
        // read as a failure of the app.
        Text(
            text = "Tidak ada presensi hari ini.",
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
    }
}

/**
 * A holiday that still has an obligation on it.
 *
 * `slots` is only empty on a holiday "unless an explicit attendance calendar override kept one
 * running" — that day has a real punch to make, so the flow stays exactly as it is and the holiday
 * becomes a line explaining why the day looks unusual.
 */
@Composable
fun HolidayBanner(
    holiday: AttendanceHoliday,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Info.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar_24),
            contentDescription = null,
            tint = Info,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Libur — ${holiday.title}",
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                lineHeight = 17.sp
            )
            Text(
                text = "Sekolah tetap menjadwalkan presensi hari ini.",
                fontFamily = CustomFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
                lineHeight = 16.sp
            )
        }
    }
}
