package com.android.feature.lms.ui.coursedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.ui.components.CourseProgress
import com.android.feature.lms.ui.components.InitialsAvatar
import com.android.feature.lms.ui.components.SubjectIdentity

/**
 * The subject "cover": a solid, subject-colored band carrying the class identity, who teaches it,
 * the student's progress, and a one-tap way back into the next unfinished material.
 *
 * Leads with the **subject** to match the course card in the list — the two screens previously
 * disagreed, the card showing `subject` while this showed `className`.
 */
@Composable
internal fun CourseHero(
    course: CourseDetail,
    identity: SubjectIdentity,
    materials: TabData<Material>,
    onContinue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onAccent = identity.onAccent
    val subject = course.subject.ifBlank { course.name }.ifBlank { "Kelas" }
    val meta = listOfNotNull(
        course.className.takeIf { it.isNotBlank() },
        course.academicYear.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        color = identity.accent,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(identity.accent, lerp(identity.accent, Color.Black, 0.12f)),
                    ),
                )
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(onAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = identity.icon,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = onAccent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = onAccent.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (course.teacherName.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeacherAvatar(
                        name = course.teacherName,
                        imageUrl = course.teacherImage,
                        identity = identity,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = course.teacherName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onAccent.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (course.studentCount > 0) {
                        Text(
                            text = " · ${course.studentCount} siswa",
                            style = MaterialTheme.typography.bodySmall,
                            color = onAccent.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (course.description.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = course.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = onAccent.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Server progress covers all classwork and is what the course card shows; counting
            // completed materials is only a fallback for when myProgress is absent.
            val completed: Int?
            val total: Int?
            if (course.progressTotal > 0) {
                completed = course.progressCompleted
                total = course.progressTotal
            } else if (materials.loaded && materials.items.isNotEmpty()) {
                completed = materials.items.count { it.isCompleted }
                total = materials.items.size
            } else {
                completed = null
                total = null
            }

            if (completed != null && total != null) {
                Spacer(Modifier.height(18.dp))
                CourseProgress(
                    completed = completed,
                    total = total,
                    barColor = onAccent,
                    trackColor = onAccent.copy(alpha = 0.28f),
                    labelColor = onAccent,
                    mutedColor = onAccent.copy(alpha = 0.8f),
                )
            }

            materials.items.firstOrNull { !it.isCompleted }?.let { next ->
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onContinue(next.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = onAccent,
                        contentColor = identity.accent,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Lanjutkan: ${next.title}",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Teacher photo, falling back to subject-tinted initials when `owner.image` is absent. */
@Composable
private fun TeacherAvatar(
    name: String,
    imageUrl: String,
    identity: SubjectIdentity,
    size: androidx.compose.ui.unit.Dp = 28.dp,
) {
    if (imageUrl.isBlank()) {
        InitialsAvatar(name = name, identity = identity, size = size)
        return
    }
    AsyncImage(
        model = imageUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(identity.container),
    )
}
