package com.android.feature.announcement.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.feature.announcement.domain.model.PostAttachment

/**
 * Horizontal photo gallery for post attachments. Only PHOTO attachments with a
 * non-blank URL are shown. Tapping an image invokes [onImageClick] with its URL.
 */
@Composable
fun AttachmentGallery(
    attachments: List<PostAttachment>,
    onImageClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val photos = attachments.filter {
        it.type.equals("PHOTO", ignoreCase = true) && it.url.isNotBlank()
    }
    if (photos.isEmpty()) return

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 0.dp)
    ) {
        items(photos, key = { it.url }) { photo ->
            AsyncImage(
                model = photo.url,
                contentDescription = null,
                modifier = Modifier
                    .size(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onImageClick(photo.url) },
                contentScale = ContentScale.Crop
            )
        }
    }
}
