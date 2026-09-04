package com.android.core.designsystem.components

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.widget.EditText
import android.widget.NumberPicker
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import java.util.Calendar

/** Total wheel height and the height of its centered ("selected") row — 3 rows visible at once. */
private val WHEEL_HEIGHT = 168.dp
private val WHEEL_ROW_HEIGHT = WHEEL_HEIGHT / 3

/** Digit size for the wheel — large enough to read at a glance while scrolling. */
private const val WHEEL_TEXT_SIZE_SP = 24f

/**
 * Shared 24-hour time field. Tapping it opens a scroll-wheel dialog (hour : minute) built on the
 * native [NumberPicker] — the same widget the system time picker uses — polished with a highlight
 * pill, edge fade, haptic ticks and a large live preview. Value in/out is a `"HH:mm"` string.
 *
 * Kept as the single source of truth in :core:designsystem; feature modules must not fork it.
 */
@Composable
fun TimePickerField(
    label: String,
    value: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih waktu",
    isError: Boolean = false,
    errorMessage: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.contentWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = { },
            readOnly = true,
            label = {
                Text(
                    text = label,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                )
            },
            placeholder = {
                Text(
                    text = placeholder,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight.copy(alpha = 0.6f)
                )
            },
            trailingIcon = {
                IconButton(onClick = { showDialog = true }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_time_24),
                        contentDescription = "Pilih Waktu",
                        tint = if (isError) Error else Primary,
                        modifier = Modifier.size(Dimens.ICON_SIZE)
                    )
                }
            },
            isError = isError,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true },
            shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
            textStyle = TextStyle(
                fontSize = 14.sp,
                fontFamily = CustomFontFamily
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = InputBorderLight,
                errorBorderColor = Error,
                focusedLabelColor = Primary,
                disabledTextColor = TextPrimaryLight,
                disabledBorderColor = if (isError) Error else InputBorderLight,
                disabledLabelColor = TextSecondaryLight,
            ),
            enabled = false
        )

        AnimatedVisibility(visible = isError && errorMessage != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_error_24),
                    contentDescription = null,
                    tint = Error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = errorMessage ?: "",
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Error
                )
            }
        }
    }

    if (showDialog) {
        TimePickerDialog(
            title = label,
            initialTime = value.takeIf { it.isNotEmpty() },
            onTimeSelected = {
                onTimeSelected(it)
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
private fun TimePickerDialog(
    title: String,
    initialTime: String?,
    onTimeSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var hour by remember {
        mutableIntStateOf(
            initialTime?.split(":")?.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
    }
    var minute by remember {
        mutableIntStateOf(
            initialTime?.split(":")?.getOrNull(1)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.MINUTE)
        )
    }

    val selectedColor = Primary.toArgb()
    val wheelColor = TextSecondaryLight.toArgb()
    // Opaque body fill: stays solid in dark mode (where the theme's default background is transparent
    // to let the root gradient show through). Both the dialog surface and the edge-fade use this so
    // the wheel's top/bottom neighbours dissolve cleanly into the card instead of a mismatched tint.
    val surfaceColor = BackgroundBodySolid

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            // tonalElevation washes a translucent tint of the theme's primary over the WHOLE surface
            // (Material3's tonal-elevation mechanic); with color set below that muddies every colour
            // on top of it. shadowElevation gives the drop shadow without touching the fill.
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            color = surfaceColor,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.TextButton(
                        onClick = {
                            val current = Calendar.getInstance()
                            hour = current.get(Calendar.HOUR_OF_DAY)
                            minute = current.get(Calendar.MINUTE)
                        }
                    ) {
                        Text(
                            text = "Sekarang",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = Primary
                        )
                    }
                }

                // Large live preview of the current selection — the clearest confirmation of what the
                // wheels are set to, updated as the user scrolls (guards against overshoot going unnoticed).
                Text(
                    text = String.format("%02d:%02d", hour, minute),
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 34.sp,
                    color = Primary,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Column captions so the two identical-looking wheels can't be confused.
                Row(modifier = Modifier.fillMaxWidth()) {
                    WheelCaption(text = "Jam", modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(30.dp))
                    WheelCaption(text = "Menit", modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WHEEL_HEIGHT)
                ) {
                    // Highlight pill behind the centered row, spanning hour + ":" + minute. Soft fill,
                    // no border — a bordered box plus the EditText's own background produced the old
                    // "box in a box" clutter.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .height(WHEEL_ROW_HEIGHT)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Primary.copy(alpha = 0.12f))
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NumberPickerView(
                            minValue = 0,
                            maxValue = 23,
                            value = hour,
                            onValueChange = { hour = it },
                            selectedColor = selectedColor,
                            wheelColor = wheelColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(WHEEL_HEIGHT),
                        )
                        Text(
                            text = ":",
                            fontFamily = CustomFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryLight,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        NumberPickerView(
                            minValue = 0,
                            maxValue = 59,
                            value = minute,
                            onValueChange = { minute = it },
                            selectedColor = selectedColor,
                            wheelColor = wheelColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(WHEEL_HEIGHT),
                        )
                    }

                    // Fade the partially-visible neighbour rows into the dialog surface, mimicking the
                    // soft top/bottom edge fade seen on most reference wheel pickers.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(WHEEL_ROW_HEIGHT)
                            .background(Brush.verticalGradient(listOf(surfaceColor, Color.Transparent)))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(WHEEL_ROW_HEIGHT)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, surfaceColor)))
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(width = 1.dp, color = Primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary)
                    ) {
                        Text(
                            text = "Batal",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = { onTimeSelected(String.format("%02d:%02d", hour, minute)) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Primary,
                            contentColor = Color.White,
                        )
                    ) {
                        Text(
                            text = "Pilih",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WheelCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontFamily = CustomFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondaryLight,
        modifier = modifier,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/**
 * Wraps the native [NumberPicker] — the same battle-tested scroll widget the system time picker has
 * always used — instead of a hand-rolled Compose wheel. Typing is disabled (scroll / tap-step only);
 * a haptic tick fires on each value change; colours are pushed in to match the app's Compose theme,
 * since the widget otherwise follows the app's fixed (non-day/night) Android theme.
 */
@Composable
private fun NumberPickerView(
    minValue: Int,
    maxValue: Int,
    value: Int,
    onValueChange: (Int) -> Unit,
    selectedColor: Int,
    wheelColor: Int,
    modifier: Modifier = Modifier,
) {
    val currentOnValueChange = rememberUpdatedState(onValueChange)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            NumberPicker(context).apply {
                this.minValue = minValue
                this.maxValue = maxValue
                this.value = value
                wrapSelectorWheel = true
                // Blocks the built-in tap-to-type keyboard entry; drag-scroll + tap-to-step still work.
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                setFormatter { v -> v.toString().padStart(2, '0') }
                setOnValueChangedListener { view, _, newValue ->
                    // Physical feedback per step — the antidote to slot-machine overshoot.
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    currentOnValueChange.value(newValue)
                }
                applyPickerColors(selectedColor, wheelColor)
            }
        },
        update = { picker ->
            if (picker.value != value) picker.value = value
            picker.applyPickerColors(selectedColor, wheelColor)
        },
    )
}

/**
 * [selectedColor] tints (and bolds) the centered (currently selected) row — a real child view, no
 * reflection. [wheelColor] tints the surrounding rows via a private paint field; best-effort
 * (silently no-ops if the field is absent on some OEM build), since there is no public API for it.
 * Background is forced transparent so the Compose highlight pill drawn behind it shows through.
 */
@Suppress("SoonBlockedPrivateApi")
private fun NumberPicker.applyPickerColors(selectedColor: Int, wheelColor: Int) {
    setBackgroundColor(AndroidColor.TRANSPARENT)
    for (i in 0 until childCount) {
        (getChildAt(i) as? EditText)?.apply {
            setTextColor(selectedColor)
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, WHEEL_TEXT_SIZE_SP)
            // The platform EditText ships its own boxed/underline background — left alone it draws a
            // second, narrower outline hugging the digits on top of the Compose pill behind it.
            background = null
        }
    }
    runCatching {
        val field = NumberPicker::class.java.getDeclaredField("mSelectorWheelPaint")
        field.isAccessible = true
        (field.get(this) as? Paint)?.apply {
            color = wheelColor
            // Paint.textSize is raw px, unlike EditText.setTextSize which takes a unit — convert the
            // same SP value by hand so the neighbouring (Paint-drawn) rows match the center.
            textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, WHEEL_TEXT_SIZE_SP, resources.displayMetrics
            )
        }
        invalidate()
    }
    // The widget draws its own pair of horizontal divider lines above/below the centered row by
    // default — those clash with the rounded Compose pill (straight system lines vs. a rounded box).
    // Null out the drawable so ours is the only framing. No public setter exists, so reflection.
    runCatching {
        val field = NumberPicker::class.java.getDeclaredField("mSelectionDivider")
        field.isAccessible = true
        field.set(this, null)
        invalidate()
    }
}

@AdaptivePreviews
@Composable
private fun TimePickerFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        TimePickerField(
            label = "Jam mulai",
            value = "07:30",
            onTimeSelected = {},
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
