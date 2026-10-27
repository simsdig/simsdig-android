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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Info16
import com.android.core.designsystem.theme.InfoText
import com.android.core.designsystem.theme.Neutral16
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText
import com.android.feature.attendance.R

@Composable
internal fun AttendanceTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BackgroundPaperLight,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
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

@Composable
internal fun AttendanceOverlayTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    AttendanceTopBar(
        title = title,
        onBack = onBack,
        modifier = modifier,
        containerColor = BackgroundPaperLight.copy(alpha = OVERLAY_ALPHA),
        actions = actions
    )
}

@Composable
internal fun TopBarIconAction(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = if (enabled) TextPrimaryLight else TextDisabledLight
        )
    }
}

@Composable
internal fun EvidenceThumbnail(model: Any, isPdf: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(BorderRadius.sm)
    val modifier = Modifier
        .size(THUMBNAIL_SIZE)
        .clip(shape)
        .background(SurfaceContainerHigh)
        .clickable(onClickLabel = "Buka lampiran", role = Role.Button, onClick = onClick)
    if (isPdf) {
        Box(modifier = modifier.semantics { contentDescription = "Lampiran PDF" }, contentAlignment = Alignment.Center) {
            Icon(painter = painterResource(R.drawable.ic_ph_file_pdf), contentDescription = null, tint = TextSecondaryLight)
        }
    } else {
        AsyncImage(model = model, contentDescription = "Lampiran", contentScale = ContentScale.Crop, modifier = modifier)
    }
}

@Composable
internal fun TopBarTextAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, shape = RoundedCornerShape(BorderRadius.md)) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = Primary)
    }
}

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

@Composable
internal fun InsetDivider(start: Dp = Dimens.CONTENT_HORIZONTAL_PADDING, end: Dp = 0.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start, end = end),
        thickness = 1.dp,
        color = DividerLight
    )
}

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

@Composable
internal fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = Dimens.FIELD_VERTICAL_PADDING,
    onClick: (() -> Unit)? = null,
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

@Composable
internal fun TimeRow(label: String, time: String, color: Color = TextPrimaryLight) {
    ListRow(label = label) {
        Text(text = time, style = CustomTypography.numberBase, color = color)
    }
}

@Composable
internal fun BadgeRow(label: String, badge: StatusBadgeUi) {
    ListRow(label = label, verticalPadding = Spacing.sm) {
        StatusBadge(badge)
    }
}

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

@Composable
internal fun DisclosureCaret() {
    Icon(
        painter = painterResource(R.drawable.ic_ph_caret_right),
        contentDescription = null,
        tint = TextDisabledLight,
        modifier = Modifier.size(CARET_SIZE)
    )
}

enum class StatusTone { SUCCESS, WARNING, ERROR, INFO, NEUTRAL }

data class StatusBadgeUi(val label: String, val tone: StatusTone)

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

@Composable
internal fun NoticeBanner(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    tone: StatusTone,
    modifier: Modifier = Modifier
) {
    val (fill, ink) = when (tone) {
        StatusTone.WARNING -> Warning16 to WarningText
        StatusTone.ERROR -> Error16 to ErrorText
        StatusTone.SUCCESS -> Success16 to SuccessText
        StatusTone.INFO -> Info16 to InfoText
        StatusTone.NEUTRAL -> Neutral16 to TextSecondaryLight
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BorderRadius.lg))
            .background(fill)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(NOTICE_ICON_SIZE)
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = ink)
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = ink)
        }
    }
}

private val NOTICE_ICON_SIZE = 20.dp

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

data class DialogAction(val label: String, val isDestructive: Boolean = false, val onClick: () -> Unit)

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
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (action.isDestructive) Error else Primary
                        )
                    }
                }
            }
        }
    }
}

internal val MARKER_SIZE = 20.dp
internal val CARET_SIZE = 20.dp
internal val THUMBNAIL_SIZE = 40.dp
internal val MAP_HEIGHT = 240.dp

private const val OVERLAY_ALPHA = 0.85f
private val TOP_BAR_HEIGHT = 64.dp
private val SHEET_HANDLE_BAND = 48.dp
private val SHEET_HANDLE_WIDTH = 32.dp
private val DIALOG_WIDTH = 312.dp

internal val TIMELINE_TEXT_INSET = Dimens.CONTENT_HORIZONTAL_PADDING + MARKER_SIZE + Spacing.sm
