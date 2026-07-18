package com.android.feature.announcement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.announcement.domain.model.PostCategory

/**
 * Horizontally scrollable category filter row. "Semua" clears the filter (null slug).
 * Filtering is applied client-side over the loaded items.
 */
@Composable
fun PostCategoryChips(
    categories: List<PostCategory>,
    selectedSlug: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterPill(label = "Semua", selected = selectedSlug == null) { onSelect(null) }
        categories.forEach { category ->
            FilterPill(
                label = category.name,
                selected = selectedSlug == category.slug
            ) { onSelect(category.slug) }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val base = Modifier
        .clip(RoundedCornerShape(20.dp))
        .background(if (selected) Primary else BackgroundPaperLight)
    Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        fontFamily = CustomFontFamily,
        color = if (selected) WhiteNeutral else TextPrimaryLight,
        modifier = (if (selected) base else base.border(1.dp, DividerLight, RoundedCornerShape(20.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
