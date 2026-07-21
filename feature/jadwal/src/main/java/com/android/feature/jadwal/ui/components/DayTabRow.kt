package com.android.feature.jadwal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.jadwal.ui.util.DayOfWeekLabels

/** Horizontally-scrollable pill selector for the days that actually have schedule entries. */
@Composable
fun DayTabRow(
    days: List<Int>,
    selectedDay: Int?,
    onDaySelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        days.forEach { day ->
            val selected = day == selectedDay
            Text(
                text = DayOfWeekLabels.label(day),
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else TextSecondaryLight,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Primary else BackgroundPaperLight)
                    .clickable { onDaySelected(day) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}
