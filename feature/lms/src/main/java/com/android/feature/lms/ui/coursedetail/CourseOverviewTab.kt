package com.android.feature.lms.ui.coursedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Quiz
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundGreyLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.R
import com.android.feature.lms.domain.model.CourseDetail

/**
 * The Ringkasan tab's content: title/status/"Diampu oleh", "Tentang Kelas", the "Ringkasan" stat
 * row, a "Topik" jump menu into Pembelajaran, and a continue-where-you-left-off button. Mirrors
 * iOS's `CourseOverviewCard` + topic menu; the teacher roster section is skipped since Android's
 * contract only carries a single course owner, not a `teachers[]` array.
 */
fun LazyListScope.overviewTabBody(
    course: CourseDetail,
    materialsCount: Int?,
    assignmentsCount: Int?,
    sections: List<ClassworkSection>,
    onOpenTopic: (String) -> Unit,
    onContinue: (ClassworkItem) -> Unit,
) {
    item(key = "overview-header") {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            OverviewHeader(course = course)

            if (course.description.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                SectionLabel("Tentang Kelas")
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                ) {
                    Text(
                        text = course.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("Ringkasan")
            Spacer(Modifier.height(8.dp))
            SummaryRow(course = course, materialsCount = materialsCount, assignmentsCount = assignmentsCount)

            val nextItem = sections.asSequence().flatMap { it.items }.firstOrNull { !it.isCompleted }
            if (nextItem != null) {
                Spacer(Modifier.height(16.dp))
                ContinueButton(item = nextItem, onClick = { onContinue(nextItem) })
            }
        }
    }

    if (sections.isNotEmpty()) {
        item(key = "topic-menu") {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                SectionLabel("Topik")
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                        sections.forEachIndexed { index, section ->
                            if (index > 0) HairlineDivider()
                            TopicRow(section = section, onClick = { onOpenTopic(section.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewHeader(course: CourseDetail) {
    val title = course.subject.ifBlank { course.name }.ifBlank { "Kelas" }
    val meta = listOfNotNull(
        course.className.takeIf { it.isNotBlank() },
        course.academicYear.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    if (meta.isNotBlank()) {
        Text(text = meta, style = MaterialTheme.typography.labelMedium, color = TextSecondaryLight)
        Spacer(Modifier.height(4.dp))
    }
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )

    if (course.teacherName.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeacherAvatar(imageUrl = course.teacherImage)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Diampu oleh ${course.teacherName}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One grouped card of stat columns split by hairline dividers — iOS's App Store-style info row. */
@Composable
private fun SummaryRow(course: CourseDetail, materialsCount: Int?, assignmentsCount: Int?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
            SummaryStat(modifier = Modifier.weight(1f), iconRes = R.drawable.ic_notebook_fill_24, value = materialsCount, label = "Materi")
            StatDivider()
            if (course.quizCount != null) {
                SummaryStat(modifier = Modifier.weight(1f), icon = Icons.Filled.Quiz, value = course.quizCount, label = "Kuis")
                StatDivider()
            }
            SummaryStat(modifier = Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.Assignment, value = assignmentsCount, label = "Tugas")
            StatDivider()
            SummaryStat(modifier = Modifier.weight(1f), icon = Icons.Filled.Groups, value = course.studentCount.takeIf { it > 0 }, label = "Anggota")
        }
    }
}

@Composable
private fun SummaryStat(
    value: Int?,
    label: String,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    icon: ImageVector? = null,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            iconRes != null -> Icon(painter = painterResource(id = iconRes), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            icon != null -> Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = value?.toString() ?: "–",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondaryLight, maxLines = 1)
    }
}

/** Short hairline between stat columns — grouping cue, not full card height. */
@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun HairlineDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** One "Topik" jump-menu row: title, item count, chevron — tapping switches to Pembelajaran. */
@Composable
private fun TopicRow(section: ClassworkSection, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (section.id == "untopiced") "Tanpa topik" else section.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${section.items.size}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ContinueButton(item: ClassworkItem, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Icon(
            imageVector = if (item is ClassworkItem.AssignmentWork) Icons.AutoMirrored.Filled.Assignment else Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Lanjutkan: ${item.title}",
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** Teacher photo, falling back to a neutral circular placeholder icon when absent. */
@Composable
private fun TeacherAvatar(imageUrl: String, size: Dp = 28.dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(BackgroundGreyLight),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isBlank()) {
            Icon(
                painter = painterResource(id = R.drawable.ic_user_circle_fill_24),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(size),
            )
        } else {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        }
    }
}
