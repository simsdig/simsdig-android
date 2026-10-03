package com.android.feature.calendar.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.calendar.domain.model.CalendarEntry

/**
 * Figma "Calendar / Entry row": the title in Body/Medium with the kind as a Status badge, the range
 * (plus " · target" for a Libur) under it in Body/Small, and a caret, since it opens the detail.
 * A long range wraps under the title instead of squeezing the badge.
 */
@Composable
internal fun EntryRow(entry: CalendarEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = Dimens.CONTENT_HORIZONTAL_PADDING, end = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title,
                    modifier = Modifier.weight(1f),
                    style = CustomTypography.rowBody,
                    color = TextPrimaryLight,
                )
                KindBadge(entry.kind)
            }
            Text(text = entry.rangeWithTarget(), style = CustomTypography.rowCaption, color = TextSecondaryLight)
        }
        DisclosureCaret()
    }
}
