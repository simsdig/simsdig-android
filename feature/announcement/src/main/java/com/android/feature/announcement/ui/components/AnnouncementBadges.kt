package com.android.feature.announcement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.announcement.R

/**
 * Solid category pill designed to sit on top of cover imagery (readable over photos)
 * as well as on light surfaces.
 */
@Composable
fun CategoryBadge(
    name: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Primary.copy(alpha = 0.92f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = WhiteNeutral,
            fontFamily = CustomFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Small "Disematkan" (pinned) indicator with the warm accent color. */
@Composable
fun PinnedBadge(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Warning)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_megaphone),
            contentDescription = null,
            tint = WhiteNeutral,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "Disematkan",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = WhiteNeutral,
            fontFamily = CustomFontFamily
        )
    }
}

/** Soft outlined tag chip, prefixed with '#'. */
@Composable
fun TagChip(
    name: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TextSecondaryLight.copy(alpha = 0.08f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "#$name",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
