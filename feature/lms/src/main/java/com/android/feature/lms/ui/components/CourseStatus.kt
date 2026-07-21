package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

/** Shared by the course card and detail overview so the same lifecycle status always reads the same. */
data class CourseStatusStyle(val label: String, val color: Color)

/** Maps a course lifecycle status to a chip label + functional Status-token color. */
@Composable
fun courseStatusStyle(status: String): CourseStatusStyle? = when (status.uppercase()) {
    "ACTIVE" -> CourseStatusStyle("Aktif", Success)
    "ARCHIVED" -> CourseStatusStyle("Arsip", TextSecondaryLight)
    "DRAFT" -> CourseStatusStyle("Draf", Warning)
    "REQUESTED" -> CourseStatusStyle("Menunggu", Warning)
    "NEEDS_ACTION" -> CourseStatusStyle("Perlu Tindakan", Warning)
    "REJECTED" -> CourseStatusStyle("Ditolak", Error)
    else -> null
}

@Composable
fun CourseStatusBadge(style: CourseStatusStyle) {
    Text(
        text = style.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = style.color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(style.color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
