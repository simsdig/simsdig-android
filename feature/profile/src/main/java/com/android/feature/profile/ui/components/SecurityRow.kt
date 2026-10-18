package com.android.feature.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

/**
 * A [ProfileMenuRow] that can say more: a title, up to two one-line captions under it, and a
 * trailing slot for a chip or an action. The rows of Keamanan Akun and Riwayat Masuk are all this.
 *
 * Every line holds to one line, so a long device name truncates instead of giving one row a
 * different height from the rest. A label that marks the row, such as "Sesi ini", goes in
 * [titleBadge] beside the title rather than in [trailing], where it would narrow every line.
 */
@Composable
fun SecurityRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    caption: String? = null,
    tint: Color = Primary,
    titleColor: Color = TextPrimaryLight,
    onClick: (() -> Unit)? = null,
    titleBadge: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Not filling, so the badge sits right after a short title and a long one
                    // truncates before the badge instead of pushing it out.
                    modifier = Modifier.weight(1f, fill = false),
                )
                titleBadge?.invoke()
            }
            listOfNotNull(subtitle, caption).forEach { line ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = line,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        trailing()
    }
}

/** A small rounded label beside a row's title: "Sesi ini". */
@Composable
fun SecurityChip(label: String, modifier: Modifier = Modifier, color: Color = Primary) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontFamily = CustomFontFamily,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = modifier
            .padding(start = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** The grey sentence under a [ProfileMenuGroup] that says what the group is for. */
@Composable
fun ProfileGroupFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontFamily = CustomFontFamily,
        color = TextSecondaryLight,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
    )
}
