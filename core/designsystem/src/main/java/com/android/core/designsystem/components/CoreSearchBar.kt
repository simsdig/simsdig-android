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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import kotlinx.coroutines.delay

object CoreSearchBarDefaults {
    /** Tuned so a fast typist triggers one query per pause, not one per keystroke. */
    const val DEBOUNCE_MILLIS = 300L
    val Height = 48.dp
}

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
 * Never wider than [Dimens.MAX_CONTENT_WIDTH]: on a tablet the pill is capped and centred in the
 * width the caller gives it; on a phone the cap does nothing (see [contentWidth]).
 */
@Composable
fun CoreSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Cari...",
    enabled: Boolean = true,
    debounceMillis: Long = 0L,
    containerColor: Color = BackgroundPaperLight,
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

    BasicTextField(
        value = text,
        onValueChange = { text = it },
        modifier = modifier
            .fillMaxWidth()
            .contentWidth()
            .height(CoreSearchBarDefaults.Height),
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(
            fontSize = 14.sp,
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
                    .height(CoreSearchBarDefaults.Height)
                    .clip(shape)
                    .background(containerColor)
                    .border(borderWidth, borderColor, shape)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight.copy(alpha = 0.6f),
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

@AdaptivePreviews
@Composable
private fun CoreSearchBarPreview() {
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoreSearchBar(query = "", onQueryChange = {}, placeholder = "Cari siswa...")
            CoreSearchBar(query = "Kelas X", onQueryChange = {})
        }
    }
}
