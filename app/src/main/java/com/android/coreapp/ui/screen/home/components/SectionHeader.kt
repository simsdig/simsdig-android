package com.android.coreapp.ui.screen.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight

/**
 * Figma "Section header" (With action) on the beranda: 20dp side padding, 16dp above and 8dp below,
 * the title in Title/Small text/primary and an optional "Lihat semua" in Label/Large brand on the
 * right. The two share the row and wrap rather than clip at a large font.
 *
 * The action's touch target reaches the 48dp minimum without moving the header: the clickable area
 * extends [ActionTouchInsetH] / [ActionTouchInsetV] past the label, but only the label's own size
 * takes part in the layout, so the 16/8 spacing of the design holds.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Dimens.CONTENT_HORIZONTAL_PADDING,
                top = Dimens.SECTION_HEADER_PADDING,
                bottom = Spacing.xs
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimaryLight,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )

        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = Primary,
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val insetH = ActionTouchInsetH.roundToPx()
                        val insetV = ActionTouchInsetV.roundToPx()
                        val placeable = measurable.measure(constraints)
                        layout(
                            (placeable.width - 2 * insetH).coerceAtLeast(0),
                            (placeable.height - 2 * insetV).coerceAtLeast(0)
                        ) {
                            placeable.placeRelative(-insetH, -insetV)
                        }
                    }
                    .clip(RoundedCornerShape(BorderRadius.sm))
                    .clickable(role = Role.Button, onClick = onActionClick)
                    .padding(horizontal = ActionTouchInsetH, vertical = ActionTouchInsetV)
            )
        }
    }
}

/** Room around "Lihat semua" so a Label/Large line (20dp) makes a 48dp-tall touch target. */
private val ActionTouchInsetV = 14.dp
private val ActionTouchInsetH = 8.dp
