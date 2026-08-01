package com.android.feature.extracurricular.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.ui.JoinState

// ============================================================================
// Previews for the poster card. No network here, so the cover always falls back to the
// initials panel — run the app to see a real poster. Every state that changes the card's
// shape is present: schedule vs none, each membership pill, long titles.
// ============================================================================

private fun schedule(day: Int, start: String = "15:30", end: String = "17:00") =
    ExtracurricularSchedule(
        dayOfWeek = day,
        dayLabel = "",
        startTime = start,
        endTime = end,
        location = "Lapangan",
    )

private val basket = Extracurricular(
    id = "1",
    slug = "basket",
    title = "Bola Basket",
    shortDescription = "Latihan rutin, turnamen antar sekolah, dan pembinaan tim inti.",
    imageUrl = null,
    advisorName = "Andi Prasetyo, S.Pd.",
    advisorPhotoUrl = null,
    schedules = listOf(schedule(1), schedule(4)),
)

private val robotik = basket.copy(
    id = "2",
    slug = "robotik",
    title = "Robotik & Kecerdasan Buatan",
    advisorName = "Rina Kusuma, M.Kom.",
    schedules = listOf(schedule(3, "13:00", "15:00"), schedule(6, "09:00", "11:30")),
)

// What a pembina sees: the public catalogue carries no advisor and no schedules.
private val publicOnly = basket.copy(
    id = "3",
    slug = "paskibra",
    title = "Paskibra",
    advisorName = null,
    schedules = emptyList(),
)

@Preview(name = "Kartu — semua status", showBackground = true)
@Composable
private fun ExtracurricularCardPreview() {
    CoreAppTheme {
        Column(
            modifier = Modifier
                .background(BackgroundBodySolid)
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ExtracurricularCard(item = basket, joinState = JoinState.Idle, onClick = {})
            ExtracurricularCard(item = robotik, joinState = JoinState.Pending, onClick = {})
            ExtracurricularCard(item = publicOnly, joinState = JoinState.Joined, onClick = {})
            ExtracurricularCard(
                item = basket.copy(id = "4", title = "Palang Merah Remaja"),
                joinState = JoinState.Rejected,
                onClick = {},
            )
            ExtracurricularCardShimmer()
        }
    }
}
