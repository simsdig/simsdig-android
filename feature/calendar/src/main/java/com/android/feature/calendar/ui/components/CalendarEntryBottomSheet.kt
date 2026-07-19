package com.android.feature.calendar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.ui.util.CalendarDateUtils
import java.time.LocalDate
import java.util.Locale

/** Detail sheet for a tapped day (or agenda row): the date plus every entry on it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarEntryBottomSheet(
    date: LocalDate?,
    entries: List<CalendarEntry>,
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
            if (date != null) {
                Text(
                    text = CalendarDateUtils.fullDate(date),
                    fontFamily = CustomFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = DividerLight)
                    Spacer(modifier = Modifier.height(16.dp))
                }
                EntryDetail(entry)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDetail(entry: CalendarEntry) {
    Column {
        TypePill(type = entry.type)

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = entry.title,
            fontFamily = CustomFontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimaryLight,
        )

        if (!entry.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = entry.description,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = TextSecondaryLight,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Berlaku untuk",
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondaryLight,
        )
        Spacer(modifier = Modifier.height(6.dp))

        val roleLabels = if (entry.appliesToRoles.isEmpty()) {
            listOf("Semua")
        } else {
            entry.appliesToRoles.map { roleLabel(it) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            roleLabels.forEach { RoleChip(it) }
        }
    }
}

@Composable
private fun RoleChip(label: String) {
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(DividerLight.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        fontFamily = CustomFontFamily,
        fontSize = 12.sp,
        color = TextPrimaryLight,
    )
}

/** Best-effort Indonesian label for a raw role key from the API. */
private fun roleLabel(raw: String): String = when (raw.trim().uppercase()) {
    "STUDENT" -> "Siswa"
    "TEACHER" -> "Guru"
    "STAFF" -> "Tendik"
    "PARENT" -> "Orang Tua"
    "ADMIN" -> "Admin"
    else -> raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("id", "ID")) else it.toString() }
}
