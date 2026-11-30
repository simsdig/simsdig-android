package com.android.feature.achievement.ui.components

import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight

/**
 * The verifier's status filter, as tabs under the top bar like the Surat list, so it does not read as
 * a second row of category chips.
 */
@Composable
fun AchievementStatusTabs(
    selected: AchievementStatusFilter,
    onSelected: (AchievementStatusFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    TabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = BackgroundPaperLight,
        contentColor = Primary,
        modifier = modifier
    ) {
        AchievementStatusFilter.entries.forEach { status ->
            val isSelected = status == selected
            Tab(
                selected = isSelected,
                onClick = { onSelected(status) },
                selectedContentColor = Primary,
                unselectedContentColor = TextSecondaryLight,
                text = {
                    Text(
                        text = status.label,
                        fontSize = 13.sp,
                        fontFamily = CustomFontFamily,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            )
        }
    }
}
