package com.android.feature.attendance.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Info16
import com.android.core.designsystem.theme.InfoText
import com.android.core.designsystem.theme.Neutral16
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText
import com.android.feature.attendance.R

/*
 * The building blocks every attendance screen in the SG-127 design is made of. Each maps onto one
 * Figma component (named in its KDoc), so a screen reads as a stack of them rather than a pile of
 * paddings. Colours, text styles, radii and spacing are the :core:designsystem tokens only.
 */

/** Figma "Top app bar": 64dp on bg/surface, a back button, the title, up to two actions. */
@Composable
internal fun AttendanceTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .statusBarsPadding()
            .heightIn(min = TOP_BAR_HEIGHT)
            .padding(horizontal = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(R.drawable.ic_ph_arrow_left),
                contentDescription = "Kembali",
                tint = TextPrimaryLight
            )
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight
        )
        actions()
    }
}

/**
 * Figma "Top app bar" over the map: no bar of its own, the map shows through behind it. The back and
 * the actions sit in round, slightly see-through buttons so the icons stay readable on any tiles;
 * the icons are the same Phosphor set, tint and 48dp targets as [AttendanceTopBar].
 */
@Composable
internal fun AttendanceOverlayTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = TOP_BAR_HEIGHT)
            .padding(horizontal = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OverlayIconButton(icon = R.drawable.ic_ph_arrow_left, contentDescription = "Kembali", onClick = onBack)
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight
        )
        actions()
    }
}

/** A 48dp round action in [AttendanceOverlayTopBar], on a see-through surface. */
@Composable
internal fun OverlayIconButton(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.background(BackgroundPaperLight.copy(alpha = OVERLAY_ALPHA), CircleShape)
    ) {
        Icon(painter = painterResource(icon), contentDescription = contentDescription, tint = TextPrimaryLight)
    }
}

/** A 48dp icon action in [AttendanceTopBar]. */
@Composable
internal fun TopBarIconAction(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painter = painterResource(icon), contentDescription = contentDescription, tint = TextPrimaryLight)
    }
}

/** Figma "Button / Text", the Jadwal action in the top bar. */
@Composable
internal fun TopBarTextAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, shape = RoundedCornerShape(BorderRadius.md)) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = Primary)
    }
}

/** A bg/surface card at radius 16, clipped so its rows' ripples stay inside it. */
@Composable
internal fun AttendanceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BorderRadius.lg))
            .background(BackgroundPaperLight),
        content = content
    )
}

/** Figma "Divider (inset)": the line starts at [start] and runs to the card's end edge. */
@Composable
internal fun InsetDivider(start: Dp = Dimens.CONTENT_HORIZONTAL_PADDING, end: Dp = 0.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start, end = end),
        thickness = 1.dp,
        color = DividerLight
    )
}

/** Figma "Section header" as drawn on the detail pages: uppercase Label/Medium in text/secondary. */
@Composable
internal fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = Dimens.CONTENT_HORIZONTAL_PADDING
) {
    Text(
        text = text.uppercase(),
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = Spacing.md,
                bottom = Spacing.xs
            )
            .semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondaryLight
    )
}

/**
 * Figma "List row": a label on the left in text/secondary and whatever [trailing] holds on the
 * right. The row grows with its text, so a large font wraps rather than clipping.
 */
@Composable
internal fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = Dimens.FIELD_VERTICAL_PADDING,
    onClick: (() -> Unit)? = null,
    /** False when [trailing] is text that should take the rest of the row, right-aligned. */
    labelFills: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Spacing.md,
                top = verticalPadding,
                bottom = verticalPadding
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = if (labelFills) Modifier.weight(1f) else Modifier,
            style = CustomTypography.rowBody,
            color = TextSecondaryLight
        )
        trailing()
    }
}

/** A [ListRow] whose value is plain text. */
@Composable
internal fun ValueRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimaryLight,
    onClick: (() -> Unit)? = null
) {
    ListRow(label = label, onClick = onClick, labelFills = false) {
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = CustomTypography.rowBody,
            color = valueColor,
            textAlign = TextAlign.End
        )
        if (onClick != null) DisclosureCaret()
    }
}

/** A [ListRow] whose value is a time, in Number/Base. */
@Composable
internal fun TimeRow(label: String, time: String, color: Color = TextPrimaryLight) {
    ListRow(label = label) {
        Text(text = time, style = CustomTypography.numberBase, color = color)
    }
}

/** A [ListRow] whose value is a [StatusBadge] — 12dp vertical, as the design draws it. */
@Composable
internal fun BadgeRow(label: String, badge: StatusBadgeUi) {
    ListRow(label = label, verticalPadding = Spacing.sm) {
        StatusBadge(badge)
    }
}

/** Figma "Row / Catatan": the label above a value that wraps across the card's width. */
@Composable
internal fun StackedRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Spacing.md,
                top = Dimens.FIELD_VERTICAL_PADDING,
                bottom = Dimens.FIELD_VERTICAL_PADDING
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)
    ) {
        Text(text = label, style = CustomTypography.rowBody, color = TextSecondaryLight)
        Text(text = value, style = CustomTypography.rowBody, color = TextPrimaryLight)
    }
}

/** The 20dp caret at the end of a row that opens something. */
@Composable
internal fun DisclosureCaret() {
    Icon(
        painter = painterResource(R.drawable.ic_ph_caret_right),
        contentDescription = null,
        tint = TextDisabledLight,
        modifier = Modifier.size(CARET_SIZE)
    )
}

/** The five generic tones of the Figma "Status badge". */
enum class StatusTone { SUCCESS, WARNING, ERROR, INFO, NEUTRAL }

data class StatusBadgeUi(val label: String, val tone: StatusTone)

/** Figma "Status badge": read-only, Label/Medium on the tone's tint, capsule. Never a button. */
@Composable
internal fun StatusBadge(badge: StatusBadgeUi, modifier: Modifier = Modifier) {
    val (fill, ink) = when (badge.tone) {
        StatusTone.SUCCESS -> Success16 to SuccessText
        StatusTone.WARNING -> Warning16 to WarningText
        StatusTone.ERROR -> Error16 to ErrorText
        StatusTone.INFO -> Info16 to InfoText
        StatusTone.NEUTRAL -> Neutral16 to TextSecondaryLight
    }
    Text(
        text = badge.label,
        modifier = modifier
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(fill)
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
        style = MaterialTheme.typography.labelMedium,
        color = ink,
        maxLines = 1
    )
}

/** The 32×4 drag handle on every sheet in the design, in a 48dp band. */
@Composable
internal fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_HANDLE_BAND),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = SHEET_HANDLE_WIDTH, height = Spacing.xxs)
                .clip(CircleShape)
                .background(TextSecondaryLight)
        )
    }
}

/** A grey block standing in for content that has not loaded, at the design's 20 % or 30 %. */
@Composable
internal fun SkeletonBlock(
    modifier: Modifier = Modifier,
    radius: Dp = BorderRadius.full,
    strong: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(TextDisabledLight.copy(alpha = if (strong) 0.30f else 0.20f))
    )
}

/** One action of an [AttendanceDialog]: a text button, right-aligned with the others. */
data class DialogAction(val label: String, val onClick: () -> Unit)

/**
 * Figma "Alert dialog": 312dp wide, radius 32 (the theme's extraLarge), 24dp padding, Headline/Small
 * title, the body in text/secondary, text buttons on the right. With [icon] the icon and the title
 * centre, as the location dialogs draw it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttendanceDialog(
    title: String,
    body: String,
    actions: List<DialogAction>,
    onDismiss: () -> Unit,
    @DrawableRes icon: Int? = null,
    iconTint: Color = Primary
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        AttendanceDialogCard(title = title, body = body, actions = actions, icon = icon, iconTint = iconTint)
    }
}

/** The dialog's own surface, apart from its window, so a preview can draw it in place. */
@Composable
internal fun AttendanceDialogCard(
    title: String,
    body: String,
    actions: List<DialogAction>,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    iconTint: Color = Primary
) {
    Surface(
        modifier = modifier.widthIn(max = DIALOG_WIDTH),
        shape = MaterialTheme.shapes.extraLarge,
        color = BackgroundPaperLight,
        shadowElevation = Elevation.xl
    ) {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            horizontalAlignment = if (icon != null) Alignment.CenterHorizontally else Alignment.Start
        ) {
            icon?.let { Icon(painter = painterResource(it), contentDescription = null, tint = iconTint) }
            Text(
                text = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimaryLight,
                textAlign = if (icon != null) TextAlign.Center else TextAlign.Start
            )
            Text(
                text = body,
                modifier = Modifier.fillMaxWidth(),
                style = CustomTypography.rowBody,
                color = TextSecondaryLight
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.End)
            ) {
                actions.forEach { action ->
                    TextButton(onClick = action.onClick, shape = RoundedCornerShape(BorderRadius.md)) {
                        Text(text = action.label, style = MaterialTheme.typography.titleSmall, color = Primary)
                    }
                }
            }
        }
    }
}

/** The 20dp timeline marker slot, also the width the inset divider clears. */
internal val MARKER_SIZE = 20.dp
internal val CARET_SIZE = 20.dp
internal val THUMBNAIL_SIZE = 40.dp
internal val MAP_HEIGHT = 240.dp

/** How much of the map shows through the round buttons of [AttendanceOverlayTopBar]. */
private const val OVERLAY_ALPHA = 0.8f
private val TOP_BAR_HEIGHT = 64.dp
private val SHEET_HANDLE_BAND = 48.dp
private val SHEET_HANDLE_WIDTH = 32.dp
private val DIALOG_WIDTH = 312.dp

/** Spacer width used where a row lines up with the timeline's text column. */
internal val TIMELINE_TEXT_INSET = Dimens.CONTENT_HORIZONTAL_PADDING + MARKER_SIZE + Spacing.sm
