package com.android.feature.letter.ui.components
import com.android.core.designsystem.components.Dimens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.feature.letter.R
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import java.util.Calendar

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

    Column(modifier = modifier) {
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

        // Error message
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initialTime: String?,
    onTimeSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val now = remember { Calendar.getInstance() }

    var seedHour by remember {
        mutableStateOf(
            initialTime?.split(":")?.getOrNull(0)?.toIntOrNull() ?: now.get(Calendar.HOUR_OF_DAY)
        )
    }
    var seedMinute by remember {
        mutableStateOf(
            initialTime?.split(":")?.getOrNull(1)?.toIntOrNull() ?: now.get(Calendar.MINUTE)
        )
    }
    // Bumped by "Sekarang" to rebuild the picker state with a fresh seed —
    // works regardless of whether TimePickerState.hour/minute are settable.
    var resetToken by remember { mutableStateOf(0) }
    // Default to keyboard entry: fastest way to type a known time on a form.
    var inputMode by remember { mutableStateOf(true) }

    val timePickerState = key(resetToken) {
        rememberTimePickerState(
            initialHour = seedHour,
            initialMinute = seedMinute,
            is24Hour = true
        )
    }

    val pickerColors = TimePickerDefaults.colors(
        containerColor = WhiteNeutral,
        clockDialColor = BackgroundBodySolid,
        selectorColor = Primary,
        clockDialSelectedContentColor = WhiteNeutral,
        clockDialUnselectedContentColor = TextPrimaryLight,
        timeSelectorSelectedContainerColor = Primary.copy(alpha = 0.14f),
        timeSelectorUnselectedContainerColor = BackgroundBodySolid,
        timeSelectorSelectedContentColor = Primary,
        timeSelectorUnselectedContentColor = TextPrimaryLight
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            color = WhiteNeutral,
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
                    TextButton(
                        onClick = {
                            val current = Calendar.getInstance()
                            seedHour = current.get(Calendar.HOUR_OF_DAY)
                            seedMinute = current.get(Calendar.MINUTE)
                            resetToken++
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

                Spacer(modifier = Modifier.height(16.dp))

                if (inputMode) {
                    TimeInput(state = timePickerState, colors = pickerColors)
                } else {
                    TimePicker(state = timePickerState, colors = pickerColors)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { inputMode = !inputMode }) {
                        Icon(
                            painter = painterResource(
                                id = if (inputMode) R.drawable.ic_time_24 else R.drawable.ic_edit_24
                            ),
                            contentDescription = if (inputMode) "Pilih dari jam" else "Ketik waktu",
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(Dimens.ICON_SIZE)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onDismiss,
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
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            val formattedTime = String.format("%02d:%02d", timePickerState.hour, timePickerState.minute)
                            onTimeSelected(formattedTime)
                        }
                    ) {
                        Text(
                            text = "OK",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = Primary
                        )
                    }
                }
            }
        }
    }
}
