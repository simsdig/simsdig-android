package com.android.feature.violation.ui.create.components

import androidx.compose.ui.res.painterResource
import com.android.core.designsystem.R as DsR
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.ui.create.PhotoStatus
import com.android.feature.violation.ui.create.ViolationPhoto

private val TileSize = 96.dp
private val TileShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoEvidenceField(
    label: String,
    photos: List<ViolationPhoto>,
    canAddPhoto: Boolean,
    onAdd: () -> Unit,
    onRetry: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            photos.forEach { photo ->
                PhotoTile(photo = photo, onRetry = { onRetry(photo.id) }, onRemove = { onRemove(photo.id) })
            }
            if (canAddPhoto) {
                Box(
                    modifier = Modifier
                        .size(TileSize)
                        .clip(TileShape)
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), TileShape)
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(DsR.drawable.ic_add_24),
                        contentDescription = "Tambah foto",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        Text(
            text = "Maksimal ${ViolationRules.MAX_PHOTOS} foto (JPG, PNG, atau WebP), masing-masing 10 MB. " +
                "${photos.size}/${ViolationRules.MAX_PHOTOS}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun PhotoTile(photo: ViolationPhoto, onRetry: () -> Unit, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .size(TileSize)
            .clip(TileShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = photo.bytes,
            contentDescription = photo.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(TileSize)
        )
        when (photo.status) {
            PhotoStatus.UPLOADING -> Box(
                modifier = Modifier
                    .size(TileSize)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp, color = Color.White)
            }
            PhotoStatus.FAILED -> Box(
                modifier = Modifier
                    .size(TileSize)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    .clickable(onClick = onRetry),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Gagal", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text("Ulangi", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            PhotoStatus.UPLOADED -> Unit
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(28.dp)
        ) {
            Icon(
                painter = painterResource(DsR.drawable.ic_close_24),
                contentDescription = "Hapus foto",
                tint = Color.White,
                modifier = Modifier
                    .size(18.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
            )
        }
    }
}
