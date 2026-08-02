package com.android.feature.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.profile.R

private val AVATAR_SIZE = 90.dp

/**
 * Profile identity card floating over the blue header: avatar, name, [identityLine] subtitle, and
 * the edit CTA.
 *
 * The blue behind the card is painted by the gradient header in `ProfileContent`; this card is meant
 * to be pulled up so it overlaps that gradient.
 */
@Composable
fun ProfileHeader(
    name: String?,
    identityLine: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    onEditClick: () -> Unit = {}
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .shadow(Elevation.md, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(BackgroundPaperLight)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(AVATAR_SIZE)
                    .clip(CircleShape)
                    .background(Primary),
                contentAlignment = Alignment.Center
            ) {
                if (!imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Foto Profil",
                        modifier = Modifier
                            .size(AVATAR_SIZE)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = name?.take(2)?.uppercase().orEmpty(),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!name.isNullOrBlank()) {
                Text(
                    text = name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))
            }

            if (identityLine.isNotBlank()) {
                Text(
                    text = identityLine,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            ButtonCustom(
                text = "Edit Profil",
                onClick = onEditClick,
                modifier = Modifier.fillMaxWidth(),
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_edit_24),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
    }
}
