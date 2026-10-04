package com.android.feature.calendar.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.Error16
import com.android.core.designsystem.theme.ErrorText
import com.android.core.designsystem.theme.Info16
import com.android.core.designsystem.theme.InfoText
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.PrimaryDark
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.Success16
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning16
import com.android.core.designsystem.theme.WarningText

/*
 * The building blocks of the SG-144 calendar design. Each maps onto one Figma component (named in
 * its KDoc). Colours, text styles, radii and spacing are :core:designsystem tokens only. They mirror
 * :feature:attendance's kit, which a feature cannot import.
 */

/**
 * Figma "Top app bar": 64dp on bg/surface, a leading icon button (back, or close on the form), the
 * title, and the optional [actions] on the right.
 */
@Composable
internal fun CalendarTopBar(
    title: String,
    @DrawableRes navigationIcon: Int,
    navigationLabel: String,
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight)
            .statusBarsPadding()
            .heightIn(min = TOP_BAR_HEIGHT)
            .padding(horizontal = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onNavigate) {
            Icon(painter = painterResource(navigationIcon), contentDescription = navigationLabel, tint = TextPrimaryLight)
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimaryLight,
        )
        actions()
    }
}

/** Figma "Button / Text": a brand-coloured text action, in a top bar, a header or a dialog. */
@Composable
internal fun TextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Primary,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(BorderRadius.md),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (enabled) color else TextDisabledLight,
        )
    }
}

/** Figma "Icon button": a 40dp circle around a 24dp icon, standard style. */
@Composable
internal fun CalendarIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimaryLight,
) {
    IconButton(onClick = onClick, modifier = modifier.size(ICON_BUTTON_SIZE)) {
        Icon(painter = painterResource(icon), contentDescription = contentDescription, tint = tint)
    }
}

/** A bg/surface card at radius 16, clipped so its content's ripples stay inside it. */
@Composable
internal fun CalendarCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BorderRadius.lg))
            .background(BackgroundPaperLight),
        content = content,
    )
}

/** The tones of the Figma "Status badge" this feature draws. */
enum class BadgeTone { PRIMARY, SUCCESS, WARNING, ERROR, INFO }

/** Figma "Status badge": read-only, Label/Medium on the tone's 15 % tint, capsule. Never a button. */
@Composable
internal fun StatusBadge(label: String, tone: BadgeTone, modifier: Modifier = Modifier) {
    val (fill, ink) = when (tone) {
        BadgeTone.PRIMARY -> Primary16 to PrimaryDark
        BadgeTone.SUCCESS -> Success16 to SuccessText
        BadgeTone.WARNING -> Warning16 to WarningText
        BadgeTone.ERROR -> Error16 to ErrorText
        BadgeTone.INFO -> Info16 to InfoText
    }
    Text(
        text = label,
        modifier = modifier
            .clip(RoundedCornerShape(BorderRadius.full))
            .background(fill)
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
        style = MaterialTheme.typography.labelMedium,
        color = ink,
        maxLines = 1,
    )
}

/** One action of a [CalendarDialogCard]: a text button, right-aligned with the others. */
data class DialogAction(
    val label: String,
    val color: Color? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Figma "Alert dialog": radius 32 (the theme's extraLarge), 24dp padding and a 16dp rhythm, the
 * Headline/Small title, then [body], then text buttons on the right. [maxWidth] is the 312dp of an
 * alert; the date modal, which lists entries, passes its own.
 */
@Composable
internal fun CalendarDialogCard(
    title: String,
    actions: List<DialogAction>,
    modifier: Modifier = Modifier,
    maxWidth: Dp = DIALOG_WIDTH,
    body: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.widthIn(max = maxWidth),
        shape = MaterialTheme.shapes.extraLarge,
        color = BackgroundPaperLight,
        shadowElevation = Elevation.xl,
    ) {
        // Scrolls rather than clips: a long list at the largest font outgrows a phone screen.
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimaryLight,
            )
            body()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.End),
            ) {
                actions.forEach { action ->
                    TextAction(
                        label = action.label,
                        onClick = action.onClick,
                        color = action.color ?: Primary,
                        enabled = action.enabled,
                    )
                }
            }
        }
    }
}

/** A dialog paragraph: Body/Medium in text/secondary. */
@Composable
internal fun DialogText(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = CustomTypography.rowBody,
        color = TextSecondaryLight,
    )
}

internal val ICON_BUTTON_SIZE = 40.dp
internal val DIALOG_WIDTH = 312.dp
private val TOP_BAR_HEIGHT = 64.dp
