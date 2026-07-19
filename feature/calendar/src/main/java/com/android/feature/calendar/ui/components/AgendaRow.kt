package com.android.feature.calendar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.domain.model.CalendarEntry
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One agenda item: a color-coded date block, the title, and a type pill. Tappable for detail. */
@Composable
fun AgendaRow(
    entry: CalendarEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = markerColor(entry.type)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DateBlock(day = entry.date.dayOfMonth, month = entry.date.monthShort(), accent = accent)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            TypePill(type = entry.type)
        }
    }
}

@Composable
private fun DateBlock(day: Int, month: String, accent: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = day.toString(),
                fontFamily = CustomFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = month,
                fontFamily = CustomFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryLight,
            )
        }
    }
}

private val monthShortFormatter = DateTimeFormatter.ofPattern("MMM", Locale("id", "ID"))

private fun java.time.LocalDate.monthShort(): String = format(monthShortFormatter)
