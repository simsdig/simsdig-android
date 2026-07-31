package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight

/** Sheet to pick the export format before downloading a Progres/Nilai report. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportFormatSheet(
    onDismiss: () -> Unit,
    onSelect: (format: String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Ekspor sebagai",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.size(14.dp))
            ExportOption(
                icon = Icons.Filled.TableChart,
                label = "Excel (.xlsx)",
                sublabel = "Format spreadsheet lengkap dengan formatting",
                accent = Success,
                onClick = { onSelect("xlsx") },
            )
            Spacer(Modifier.size(10.dp))
            ExportOption(
                icon = Icons.Filled.Description,
                label = "CSV (.csv)",
                sublabel = "Data mentah, ringan dan universal",
                accent = Info,
                onClick = { onSelect("csv") },
            )
            Spacer(Modifier.size(12.dp))
        }
    }
}

@Composable
private fun ExportOption(
    icon: ImageVector,
    label: String,
    sublabel: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            // Paper, not `background` — the latter is transparent in dark mode so the root
            // gradient showed straight through what is supposed to be an opaque card.
            .background(BackgroundPaperLight)
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(text = sublabel, style = MaterialTheme.typography.bodySmall, color = TextSecondaryLight)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp),
        )
    }
}

