package com.android.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import kotlinx.coroutines.delay

object CoreSearchBarDefaults {
    /** Tuned so a fast typist triggers one query per pause, not one per keystroke. */
    const val DEBOUNCE_MILLIS = 300L
    val Height = 48.dp
    /** Height of the [CoreSearchBarStyle.Filled] pill, the M3 filled search bar. */
    val FilledHeight = 56.dp
}

/**
 * How the pill is drawn. [Outlined] is the historical rendering and the default: 48 dp, a hairline
 * stroke that turns [Primary] on focus, 14 sp. [Filled] is the M3 filled search bar: 56 dp, no stroke
 * in any state, [SurfaceContainerHigh] container, 16 sp, 24 dp leading icon, hint in
 * `onSurfaceVariant`.
 */
enum class CoreSearchBarStyle { Outlined, Filled }

/**
 * Pill-shaped search field shared across list screens and picker sheets.
 *
 * [query] remains the source of truth: changing it from outside — a reset, a restored
 * state — replaces what's in the field.
 *
 * [debounceMillis] defaults to 0, which suits in-memory filtering: the caller hears every
 * keystroke and the list reacts instantly. For a search that hits the network, pass
 * [CoreSearchBarDefaults.DEBOUNCE_MILLIS] so one pause costs one request instead of one
 * per character — the field still renders keystrokes immediately either way.
 *
 * [containerColor] left [Color.Unspecified] follows [style]: [BackgroundPaperLight] for
 * [CoreSearchBarStyle.Outlined], [SurfaceContainerHigh] for [CoreSearchBarStyle.Filled].
 */
@Composable
fun CoreSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Cari...",
    enabled: Boolean = true,
    debounceMillis: Long = 0L,
    style: CoreSearchBarStyle = CoreSearchBarStyle.Outlined,
    containerColor: Color = Color.Unspecified,
    onSearch: (() -> Unit)? = null,
) {
    // Deliberately remember, not rememberSaveable: [query] is hoisted state the caller
    // already persists. A saved second copy would restore independently of it, and the
    // two effects below would then fight to overwrite each other.
    var text by remember { mutableStateOf(query) }
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(query) {
        if (query != text) text = query
    }
    LaunchedEffect(text) {
        if (text == query) return@LaunchedEffect
        if (debounceMillis > 0) delay(debounceMillis)
        onQueryChange(text)
    }

    val shape = RoundedCornerShape(percent = 50)
    val borderColor by animateColorAsState(
        targetValue = if (focused) Primary else DividerLight,
        label = "searchBarBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 1.5.dp else 1.dp,
        label = "searchBarBorderWidth",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            !enabled -> TextDisabledLight
            focused -> Primary
            else -> TextSecondaryLight
        },
        label = "searchBarIcon",
    )

    val filled = style == CoreSearchBarStyle.Filled
    val height = if (filled) CoreSearchBarDefaults.FilledHeight else CoreSearchBarDefaults.Height
    val textSize = if (filled) 16.sp else 14.sp
    val iconSize = if (filled) 24.dp else 20.dp
    val hintColor = if (filled) MaterialTheme.colorScheme.onSurfaceVariant else TextSecondaryLight.copy(alpha = 0.6f)
    val fill = containerColor.takeOrElse { if (filled) SurfaceContainerHigh else BackgroundPaperLight }
    // Filled follows the M3 search bar grid: 16 dp to the icon, 16 dp to the text, the clear button
    // centred in a 48 dp trailing zone. Outlined keeps its tighter historical spacing.
    val startPadding = if (filled) 16.dp else 14.dp
    val endPadding = if (filled) 12.dp else 6.dp
    val gap = if (filled) 16.dp else 10.dp

    BasicTextField(
        value = text,
        onValueChange = { text = it },
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(
            fontSize = textSize,
            fontFamily = CustomFontFamily,
            color = if (enabled) TextPrimaryLight else TextDisabledLight,
        ),
        cursorBrush = SolidColor(Primary),
        interactionSource = interactionSource,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSearch?.invoke()
            },
        ),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(shape)
                    .background(fill)
                    .then(if (filled) Modifier else Modifier.border(borderWidth, borderColor, shape))
                    .padding(start = startPadding, end = endPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = textSize,
                            fontFamily = CustomFontFamily,
                            color = hintColor,
                        )
                    }
                    innerTextField()
                }
                AnimatedVisibility(
                    visible = text.isNotEmpty() && enabled,
                    enter = fadeIn() + scaleIn(initialScale = 0.7f),
                    exit = fadeOut() + scaleOut(targetScale = 0.7f),
                ) {
                    IconButton(
                        onClick = { text = "" },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Hapus pencarian",
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    )
}
