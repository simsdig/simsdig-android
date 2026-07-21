package com.android.feature.lms.ui.coursedetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundGreyLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.R
import com.android.feature.lms.domain.model.CourseDetail
import com.android.feature.lms.domain.model.Material
import com.android.feature.lms.ui.components.CourseCoverImage
import com.android.feature.lms.ui.components.CourseStatusBadge
import com.android.feature.lms.ui.components.courseStatusStyle

/**
 * The class overview: a neutral cover banner (no subject-color theming — matches the card and
 * iOS's HIG-driven "color for status only" rule), title + "Diampu oleh {guru}", an about section,
 * a Ringkasan count grid, and a one-tap way back into the next unfinished material.
 *
 * Mirrors iOS's `CourseOverviewCard` — the class-detail hero there is cover-image based, not
 * subject-colored, and shows no overall progress bar (only per-topic "x/n selesai" counts).
 *
 * Lives as the first item of the tab's own `LazyColumn` (not a fixed header above it) so the whole
 * screen — cover included — scrolls as one, like iOS's single continuous `ScrollView`; [listState]
 * drives the cover's zoom/fade as it scrolls out of view, standing in for iOS's stretchy-hero effect.
 */
@Composable
internal fun CourseHero(
    course: CourseDetail,
    materials: TabData<Material>,
    assignmentsCount: Int?,
    onContinue: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val title = course.subject.ifBlank { course.name }.ifBlank { "Kelas" }
    val meta = listOfNotNull(
        course.className.takeIf { it.isNotBlank() },
        course.academicYear.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val materialsCount = materials.takeIf { it.loaded }?.items?.size

    Column(modifier = modifier.fillMaxWidth()) {
        CoverBanner(coverImage = course.coverImage, status = course.status, listState = listState)

        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondaryLight,
                )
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

            if (course.description.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                SectionLabel("Tentang Kelas")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = course.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // The hero sits above the tab pill in a non-scrolling region, so an unbounded
                    // description could otherwise squeeze the scrollable tab content to nothing.
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionLabel("Ringkasan")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_notebook_fill_24,
                    value = materialsCount,
                    label = "Materi",
                )
                // Only shown when the API actually reports a quiz count — the field is best-effort
                // (quiz isn't a built feature yet on either platform), so a null means "not there",
                // not "zero".
                if (course.quizCount != null) {
                    SummaryTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Quiz,
                        value = course.quizCount,
                        label = "Kuis",
                    )
                }
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    value = assignmentsCount,
                    label = "Tugas",
                )
                SummaryTile(
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.ic_user_circle_fill_24,
                    value = course.studentCount.takeIf { it > 0 },
                    label = "Anggota",
                )
            }

            materials.items.firstOrNull { !it.isCompleted }?.let { next ->
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onContinue(next.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_notebook_fill_24),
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

private val HeroCoverHeight = 180.dp

/**
 * Full-bleed cover banner fading into the screen background at its bottom edge, with the status
 * pill overlaid top-trailing — the same treatment as the card, scaled up.
 *
 * As the item scrolls past the top of [listState]'s viewport, the cover zooms in slightly and
 * fades — a scroll-linked effect standing in for iOS's stretchy/pull-to-zoom hero (Compose has no
 * direct equivalent to SwiftUI's GeometryReader-driven overscroll stretch).
 */
@Composable
private fun CoverBanner(coverImage: String, status: String, listState: LazyListState) {
    val background = MaterialTheme.colorScheme.background
    val heroHeightPx = with(LocalDensity.current) { HeroCoverHeight.toPx() }
    val scrollProgress by remember {
        derivedStateOf {
            val offsetPx = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                heroHeightPx
            }
            (offsetPx / heroHeightPx).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxWidth().height(HeroCoverHeight).clipToBounds()) {
        CourseCoverImage(
            coverImage = coverImage,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f - scrollProgress * 0.5f
                    scaleX = 1f + scrollProgress * 0.15f
                    scaleY = 1f + scrollProgress * 0.15f
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(40.dp)
                .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background))),
        )

        val style = courseStatusStyle(status)
        if (style != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
            ) {
                CourseStatusBadge(style)
            }
        }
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

/** One "Ringkasan" count tile: icon, bold value (or a dash while unloaded), and its label. */
@Composable
private fun SummaryTile(
    value: Int?,
    label: String,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    icon: ImageVector? = null,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(BorderStroke(1.dp, DividerLight), RoundedCornerShape(12.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = value?.toString() ?: "–",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
        )
    }
}

/** Teacher photo, falling back to a neutral circular placeholder icon when `owner.image` is absent. */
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
