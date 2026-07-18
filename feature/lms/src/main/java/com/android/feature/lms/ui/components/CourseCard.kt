package com.android.feature.lms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.feature.lms.domain.model.Course

/**
 * A rich "class cover card": a banner image ([Course.coverImage], falling back to the subject's
 * signature color + icon), then the subject title with a status chip, the teacher (initials avatar)
 * and rombel, the academic year with reading progress, a progress bar, and a "Masuk Kelas" CTA.
 */
@Composable
fun CourseCard(
    course: Course,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val identity = subjectIdentity(course.name, course.subject)
    val title = course.subject.ifBlank { course.name }.ifBlank { "Kelas" }
    val rombel = course.className.trim().ifBlank { if (course.grade > 0) "Tingkat ${course.grade}" else "" }
    val status = courseStatusStyle(course.status)
    val hasProgress = course.progressTotal > 0
    val percent = if (hasProgress) (course.progressCompleted * 100 / course.progressTotal).coerceIn(0, 100) else 0
    val fraction = if (hasProgress) (course.progressCompleted.toFloat() / course.progressTotal).coerceIn(0f, 1f) else 0f

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        // Cover: banner image over a branded default (accent color + subject icon) that also shows
        // while the image loads or if it fails.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(identity.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = identity.icon,
                    contentDescription = null,
                    tint = identity.onAccent,
                    modifier = Modifier.size(44.dp),
                )
            }
            if (course.coverImage.isNotBlank()) {
                AsyncImage(
                    model = course.coverImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            // Title + status chip.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = identity.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (status != null) {
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(status)
                }
            }

            // Teacher (initials avatar) + rombel.
            if (course.teacherName.isNotBlank() || rombel.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InitialsAvatar(course.teacherName.ifBlank { title }, identity)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = course.teacherName.ifBlank { rombel },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (course.teacherName.isNotBlank() && rombel.isNotBlank()) {
                        Text(
                            text = "  •  ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = rombel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Academic year + reading progress.
            if (course.academicYear.isNotBlank() || hasProgress) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (course.academicYear.isNotBlank()) {
                        MetaLabel(Icons.Filled.CalendarMonth, course.academicYear)
                    }
                    Spacer(Modifier.weight(1f))
                    if (hasProgress) {
                        MetaLabel(Icons.Filled.BarChart, "Progres $percent%")
                    }
                }
            }

            // Progress bar.
            if (hasProgress) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(identity.accent.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(identity.accent),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = identity.accent,
                    contentColor = identity.onAccent,
                ),
            ) {
                Text("Masuk Kelas", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MetaLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
internal fun InitialsAvatar(name: String, identity: SubjectIdentity, size: Dp = 26.dp) {
    val initials = name.trim().split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "?" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(identity.container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = identity.accent,
        )
    }
}

@Composable
private fun StatusBadge(style: StatusStyle) {
    Text(
        text = style.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = style.color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(style.color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

private data class StatusStyle(val label: String, val color: Color)

/** Maps a course lifecycle status to a chip label + color; null hides the chip. */
private fun courseStatusStyle(status: String): StatusStyle? = when (status.uppercase()) {
    "ACTIVE" -> StatusStyle("Aktif", Color(0xFF12B76A))
    "ARCHIVED" -> StatusStyle("Arsip", Color(0xFF667085))
    "DRAFT" -> StatusStyle("Draf", Color(0xFFF79009))
    "REQUESTED" -> StatusStyle("Menunggu", Color(0xFFF79009))
    "NEEDS_ACTION" -> StatusStyle("Perlu Tindakan", Color(0xFFF79009))
    "REJECTED" -> StatusStyle("Ditolak", Color(0xFFF04438))
    else -> null
}
