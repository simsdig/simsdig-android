package com.android.feature.extracurricular.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Inter
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.WhiteNeutral
import androidx.compose.material3.Text

private val DayInitials = listOf("Sn", "Sl", "Rb", "Km", "Jm", "Sb", "Mg")
private val DayNames = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

@Composable
fun WeekRhythmStrip(
    activeDays: Set<Int>,
    modifier: Modifier = Modifier,
) {
    if (activeDays.isEmpty()) return
    val spoken = activeDays.sorted()
        .mapNotNull { DayNames.getOrNull(it - 1) }
        .joinToString(", ")

    Row(
        modifier = modifier.semantics { contentDescription = "Latihan hari $spoken" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayInitials.forEachIndexed { index, label ->
            val active = activeDays.contains(index + 1)
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (active) Primary else DividerLight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontFamily = Inter,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) WhiteNeutral else TextDisabledLight,
                )
            }
        }
    }
}
