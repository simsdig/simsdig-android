package com.android.feature.lms.ui.teacher.coursedetail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.TeacherCourseDetail
import com.android.feature.lms.ui.components.CourseCoverBanner
import com.android.feature.lms.ui.components.formatDate
import com.android.feature.lms.ui.teacher.components.SegmentedTabs
import com.android.feature.lms.ui.teacher.components.StatTile

// Compose pins one stickyHeader at a time, so [stickyExtra] must live in the tab bar's block.
// BackgroundBodySolid, not `background`: that is transparent in dark mode and content shows through.
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.teacherCourseHeader(
    course: TeacherCourseDetail?,
    selectedTab: TeacherCourseTab,
    onSelectTab: (TeacherCourseTab) -> Unit,
    stickyExtra: (@Composable () -> Unit)? = null,
) {
    if (course != null) {
        item(key = "cover") {
            CourseCoverBanner(coverImage = course.course.coverImage, status = course.course.status)
        }
    }
    stickyHeader(key = "tabBar") {
        Column(modifier = Modifier.fillMaxWidth().background(BackgroundBodySolid)) {
            SegmentedTabs(
                tabs = TeacherCourseTab.entries,
                selected = selectedTab,
                label = { it.label },
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
            stickyExtra?.invoke()
        }
    }
}

@Composable
internal fun TeacherCourseHero(course: TeacherCourseDetail, modifier: Modifier = Modifier) {
    val info = course.course
    val title = info.subjectName.ifBlank { info.title }.ifBlank { "Kelas" }
    val meta = listOfNotNull(
        info.className.ifBlank { null },
        info.academicYear.ifBlank { null },
    ).joinToString("  •  ")

    Column(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        if (meta.isNotBlank()) {
            Text(text = meta, style = MaterialTheme.typography.labelMedium, color = TextSecondaryLight)
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )

        if (course.description.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        StatusNote(status = info.status, rejectionReason = course.rejectionReason, archivedAt = course.archivedAt)

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(icon = Icons.Filled.Group, value = info.counts.students, label = "Siswa", modifier = Modifier.weight(1f))
            StatTile(icon = Icons.AutoMirrored.Filled.MenuBook, value = info.counts.materials, label = "Materi", modifier = Modifier.weight(1f))
            StatTile(icon = Icons.Filled.Quiz, value = info.counts.quizzes, label = "Kuis", modifier = Modifier.weight(1f))
            StatTile(icon = Icons.AutoMirrored.Filled.Assignment, value = info.counts.assignments, label = "Tugas", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusNote(status: String, rejectionReason: String?, archivedAt: String?) {
    when {
        status.equals("REJECTED", ignoreCase = true) && !rejectionReason.isNullOrBlank() -> {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(imageVector = Icons.Filled.ErrorOutline, contentDescription = null, tint = Error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Ditolak: $rejectionReason",
                    style = MaterialTheme.typography.bodySmall,
                    color = Error,
                )
            }
        }

        status.equals("ARCHIVED", ignoreCase = true) && !archivedAt.isNullOrBlank() -> {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Diarsipkan pada ${formatDate(archivedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryLight,
            )
        }

        status.equals("DRAFT", ignoreCase = true) || status.equals("REQUESTED", ignoreCase = true) -> {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Menunggu tinjauan sebelum tampil bagi siswa.",
                style = MaterialTheme.typography.bodySmall,
                color = Warning,
            )
        }
    }
}
