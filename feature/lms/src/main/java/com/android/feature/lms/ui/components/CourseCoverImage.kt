package com.android.feature.lms.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.feature.lms.R

/**
 * Course cover renderer shared by the list card and the detail overview — same branded fallback
 * banner either way. Fills whatever frame the caller gives it; the caller applies size/clip last.
 */
@Composable
fun CourseCoverImage(coverImage: String, modifier: Modifier = Modifier) {
    if (coverImage.isNotBlank()) {
        AsyncImage(
            model = coverImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.classroom_default_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

internal val CourseBannerHeight = 180.dp

/**
 * Full-bleed course cover for a detail screen, shared by the student and teacher sides so the class
 * photo reads identically on both: the photo at full strength, with only the lifecycle status pill
 * floating over it.
 *
 * Deliberately static and unfiltered. The student hero used to fade and zoom the photo as it
 * scrolled and lay a gradient scrim over its bottom edge; both read as the photo being blurred out,
 * and neither existed on the teacher side.
 */
@Composable
fun CourseCoverBanner(coverImage: String, status: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(CourseBannerHeight)) {
        CourseCoverImage(coverImage = coverImage, modifier = Modifier.fillMaxSize())

        val style = courseStatusStyle(status)
        if (style != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    // Frosted-ish backing so the pill stays legible over any cover photo.
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
            ) {
                CourseStatusBadge(style)
            }
        }
    }
}
