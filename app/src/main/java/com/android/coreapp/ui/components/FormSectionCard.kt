package com.android.coreapp.ui.components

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
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Primary

/**
 * Form Section Card - Container untuk group of fields
 * Digunakan di EditProfileScreen dan LetterCreateScreen
 */
@Composable
fun FormSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormConstants.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(
                horizontal = FormConstants.SECTION_HEADER_PADDING,
                vertical = 12.dp
            )
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = FormConstants.SECTION_HEADER_PADDING),
            color = DividerLight
        )

        Column(
            modifier = Modifier.padding(FormConstants.SECTION_HEADER_PADDING)
        ) {
            content()
        }
    }
}