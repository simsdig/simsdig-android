package com.android.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CoreAppTheme

/**
 * Shared upload affordance. Themed via Material 3 [MaterialTheme] slots so it can live in the
 * design-system module without depending on any feature/app theme package. Pass [icon] to override
 * the default add glyph.
 */
@Composable
fun FileUpload(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Add,
    isError: Boolean = false,
    errorMessage: String? = null
) {
    val tintColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val bgColor = tintColor.copy(alpha = 0.1f)
    val iconBgColor = tintColor.copy(alpha = 0.15f)

    Column(modifier = modifier.fillMaxWidth().contentWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                .background(bgColor)
                .clickable { onClick() }
                .padding(Dimens.FIELD_VERTICAL_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.ICON_CONTAINER_SIZE)
                    .clip(RoundedCornerShape(Dimens.ICON_CONTAINER_RADIUS))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(Dimens.ICON_SIZE)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = tintColor
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isError && errorMessage != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = errorMessage,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@AdaptivePreviews
@Composable
private fun FileUploadPreview() {
    CoreAppTheme(darkTheme = false) {
        FileUpload(
            title = "Upload Dokumen",
            subtitle = "Format File PNG, JPEG, JPG atau PDF(Maks. 5MB)",
            onClick = {},
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
