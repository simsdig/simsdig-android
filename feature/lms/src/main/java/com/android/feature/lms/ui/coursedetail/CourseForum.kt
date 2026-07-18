package com.android.feature.lms.ui.coursedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.feature.lms.domain.model.Assignment
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.ui.components.SubmissionStatusChip
import com.android.feature.lms.ui.components.formatDate

private fun MaterialType.postIcon(): ImageVector = when (this) {
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.LINK -> Icons.Filled.Link
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.DOCUMENT, MaterialType.OTHER -> Icons.Filled.Description
}

/**
 * "What do I still owe?" — outstanding assignments, soonest deadline first.
 *
 * Deliberately not filtered to future deadlines: overdue work is the most urgent thing a student can
 * see, so it sorts to the top rather than disappearing.
 */
@Composable
internal fun OutstandingCard(
    assignments: List<Assignment>,
    accent: Color,
    onOpenAssignment: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxVisible: Int = 3,
) {
    if (assignments.isEmpty()) return
    val visible = assignments.take(maxVisible)
    val hidden = assignments.size - visible.size

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
    ) {
        Column(modifier = Modifier.padding(vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Perlu dikerjakan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
            }

            visible.forEach { assignment ->
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAssignment(assignment.id) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = assignment.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        assignment.dueDate?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                text = "Tenggat ${formatDate(it)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    SubmissionStatusChip(status = assignment.status)
                }
            }

            if (hidden > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "+$hidden tugas lainnya",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

/**
 * One post in the Forum stream, styled after a Classroom stream card: what kind of thing was
 * posted, its title, and when.
 */
@Composable
internal fun FeedPost(
    item: CourseFeedItem,
    accent: Color,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kicker: String
    val title: String
    val icon: ImageVector
    val timestamp: String?
    val onClick: () -> Unit
    val trailing: @Composable (() -> Unit)?

    when (item) {
        is CourseFeedItem.MaterialPost -> {
            val material = item.material
            kicker = "Materi baru"
            title = material.title
            icon = material.type.postIcon()
            timestamp = material.createdAt?.takeIf { it.isNotBlank() }?.let { "Diposting ${formatDate(it)}" }
            onClick = { onOpenMaterial(material.id) }
            trailing = if (material.isCompleted) {
                {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selesai",
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                null
            }
        }

        is CourseFeedItem.AssignmentPost -> {
            val assignment = item.assignment
            kicker = "Tugas baru"
            title = assignment.title
            icon = Icons.AutoMirrored.Filled.Assignment
            // Label the date for what it actually is — the API may not give assignments a posted date.
            timestamp = if (item.showsDueDateAsTimestamp) {
                assignment.dueDate?.takeIf { it.isNotBlank() }?.let { "Tenggat ${formatDate(it)}" }
            } else {
                assignment.createdAt?.takeIf { it.isNotBlank() }?.let { "Diposting ${formatDate(it)}" }
            }
            onClick = { onOpenAssignment(assignment.id) }
            trailing = { SubmissionStatusChip(status = assignment.status) }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kicker,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                trailing?.let {
                    Spacer(Modifier.width(8.dp))
                    it()
                }
            }

            if (timestamp != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
