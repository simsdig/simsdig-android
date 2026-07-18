package com.android.feature.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.feature.profile.R
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.AvatarDefaultLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary

@Composable
fun ProfileAvatar(
    imageUrl: String?,
    name: String,
    isUploading: Boolean,
    onCameraClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp
) {
    val circleSize = size * (100f / 120f)
    val imageSize = size * (94f / 120f)
    val badgeSize = size * (36f / 120f)
    val badgeOffset = size * (4f / 120f)
    val initFontSize = (size.value * (32f / 120f)).sp
    val iconSize = size * (20f / 120f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .border(Dimens.AVATAR_BORDER, Primary, CircleShape)
                .background(AvatarDefaultLight),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Foto Profil",
                    modifier = Modifier
                        .size(imageSize)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = name.take(2).uppercase(),
                    fontSize = initFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = Primary
                )
            }
        }

        Box(
            modifier = Modifier
                .size(badgeSize)
                .align(Alignment.BottomEnd)
                .offset(x = -badgeOffset, y = -badgeOffset)
                .clip(CircleShape)
                .background(Primary)
                .clickable { onCameraClick() },
            contentAlignment = Alignment.Center
        ) {
            if (isUploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(iconSize),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_camera_24),
                    contentDescription = "Ganti Foto",
                    tint = Color.White,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
