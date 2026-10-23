package com.android.feature.lms.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundGreyLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.R
import com.android.feature.lms.domain.model.Course

// Fixed height so every tile lines up whether or not it has a progress bar.
private val CardHeight = 220.dp

@Composable
fun CourseCard(
    course: Course,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = course.subject.ifBlank { course.name }.ifBlank { "Kelas" }
    val rombel = course.className.trim().ifBlank { if (course.grade > 0) "Tingkat ${course.grade}" else "" }
    val ownerLabel = course.teacherName.ifBlank { rombel }
    val hasProgress = course.progressTotal > 0
    val percent = if (hasProgress) (course.progressCompleted * 100 / course.progressTotal).coerceIn(0, 100) else 0
    val fraction = if (hasProgress) (course.progressCompleted.toFloat() / course.progressTotal).coerceIn(0f, 1f) else 0f
    val progressColor = progressColorFor(percent)
    val workCount = "${course.materialCount} Materi • ${course.assignmentCount} Tugas"

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(CardHeight),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, DividerLight),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            CourseCover(coverImage = course.coverImage, status = course.status)

            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!hasProgress) Spacer(Modifier.weight(1f))

            Spacer(Modifier.height(10.dp))
            OwnerRow(teacherImage = course.teacherImage, label = ownerLabel)

            Spacer(Modifier.height(10.dp))
            if (hasProgress) {
                ProgressRow(percent = percent, fraction = fraction, color = progressColor)
            } else if (course.materialCount > 0 || course.assignmentCount > 0) {
                CourseCountRow(text = workCount)
            }
        }
    }
}

@Composable
internal fun CourseCover(coverImage: String, status: String) {
    Box(modifier = Modifier.fillMaxWidth().height(84.dp)) {
        CourseCoverImage(
            coverImage = coverImage,
            modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(4.dp)),
        )

        val style = courseStatusStyle(status)
        if (style != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
            ) {
                CourseStatusBadge(style)
            }
        }
    }
}

@Composable
internal fun CourseCountRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(id = R.drawable.ic_notebook_fill_24),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun OwnerRow(teacherImage: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(20.dp).clip(CircleShape).background(BackgroundGreyLight),
            contentAlignment = Alignment.Center,
        ) {
            if (teacherImage.isNotBlank()) {
                AsyncImage(
                    model = teacherImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(20.dp).clip(CircleShape),
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user_circle_fill_24),
                    contentDescription = null,
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (label.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProgressRow(percent: Int, fraction: Float, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "Progres",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryLight,
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(color.copy(alpha = 0.15f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}

@Composable
private fun progressColorFor(percent: Int): Color = when {
    percent < 30 -> Error
    percent < 70 -> Warning
    else -> Success
}
