package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.domain.model.TeacherCourse
import com.android.feature.lms.ui.components.CourseCountRow
import com.android.feature.lms.ui.components.CourseCover

/**
 * A course tile for the teacher "Kelas" tab — same card shell, cover treatment, and count-row
 * footer as the student [com.android.feature.lms.ui.components.CourseCard] (design system
 * tokens, no per-subject theming). No owner/co-guru row — it pushed cards past the fixed card
 * height and got clipped, so the footer sits directly under the title block for every class.
 */
private val CardHeight = 220.dp

@Composable
fun TeacherCourseCard(
    course: TeacherCourse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = course.subjectName.ifBlank { course.title }.ifBlank { "Kelas" }
    val rombel = course.className.ifBlank { if (course.grade > 0) "Tingkat ${course.grade}" else "" }
    val countText = "${course.counts.students} Siswa • ${course.counts.materials} Materi"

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
            if (rombel.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = rombel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.weight(1f))

            Spacer(Modifier.height(10.dp))
            CourseCountRow(text = countText)
        }
    }
}
