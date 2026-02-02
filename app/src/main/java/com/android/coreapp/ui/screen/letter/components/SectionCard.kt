package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import com.android.coreapp.ui.components.CoreConstants
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Primary

@Composable
fun CoreSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CoreConstants.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(
                horizontal = CoreConstants.SECTION_HEADER_PADDING,
                vertical = 12.dp
            )
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = CoreConstants.SECTION_HEADER_PADDING),
            color = DividerLight
        )

        Column(
            modifier = Modifier.Companion.padding(CoreConstants.SECTION_HEADER_PADDING)
        ) {
            content()
        }
    }
}