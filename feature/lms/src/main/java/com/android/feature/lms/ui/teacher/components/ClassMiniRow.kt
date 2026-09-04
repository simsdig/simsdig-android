package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.ui.components.CourseCoverImage
import com.android.feature.lms.ui.components.courseStatusStyle

/** Compact class row for the dashboard's "Per Kelas" breakdown — scannable, distinct from the grid card. */
@Composable
fun ClassMiniRow(course: TeacherCourse, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val title = course.subjectName.ifBlank { course.title }.ifBlank { "Kelas" }
    val statusColor = courseStatusStyle(course.status)?.color ?: TextSecondaryLight

    Row(
        modifier = modifier
            .fillMaxWidth()
            .contentWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CourseCoverImage(
            coverImage = course.coverImage,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = course.className.ifBlank { "Tingkat ${course.grade}" },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor))
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp),
        )
    }
}
