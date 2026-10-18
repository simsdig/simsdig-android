package com.android.feature.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextSecondaryLight

/**
 * An uppercase section label above a white card of [ProfileMenuRow]s.
 *
 * Separate rows with [ProfileMenuDivider] rather than spacing — the card is one continuous surface.
 */
@Composable
fun ProfileMenuGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ProfileGroupHeader(title = title)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BackgroundPaperLight)
                .padding(horizontal = 16.dp),
            content = content
        )
    }
}

/**
 * The uppercase label above a [ProfileMenuGroup], on its own for a list that draws its card row by
 * row (Riwayat Masuk), with the same gap under it.
 */
@Composable
fun ProfileGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = CustomFontFamily,
        color = TextSecondaryLight,
        letterSpacing = 0.5.sp,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

/** Inset hairline between two [ProfileMenuRow]s, aligned to the label rather than the icon. */
@Composable
fun ProfileMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(start = ProfileMenuRowDividerInset),
        color = DividerLight,
        thickness = 0.5.dp
    )
}
