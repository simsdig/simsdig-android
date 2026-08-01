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

/** Senin..Minggu, matching the API's `dayOfWeek` 1..7. */
private val DayInitials = listOf("Sn", "Sl", "Rb", "Km", "Jm", "Sb", "Mg")
private val DayNames = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

/**
 * The club's week at a glance: seven cells, the training days filled.
 *
 * A club is picked as much by "can I make it?" as by what it does, and the weekly rhythm is the
 * one thing every ekskul has and every student has to match against their own week. Reading it as
 * a shape is faster than reading "Senin & Kamis" as a sentence — and it stays one line however
 * many sessions a club runs.
 */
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
                    // Rest days take the divider tone rather than a tint of Primary: at the
                    // alpha this cell needs, a blue wash disappears entirely on the dark surface.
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
