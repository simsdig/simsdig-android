package com.android.coreapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

/**
 * Data class untuk dropdown option
 */
data class DropdownOption<T>(
    val value: T,
    val label: String,
    val icon: Int? = null
)

/**
 * Form Dropdown Field - Input field dengan dropdown menu
 */
@Composable
fun <T> FormDropdownField(
    label: String,
    selectedValue: T?,
    options: List<DropdownOption<T>>,
    onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih opsi",
    isError: Boolean = false,
    errorMessage: String? = null,
    showIconInDropdown: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    val displayValue = options.find { it.value == selectedValue }?.label ?: ""

    Column(modifier = modifier) {
        Box {
            OutlinedTextField(
                value = displayValue,
                onValueChange = { },
                readOnly = true,
                label = {
                    Text(
                        text = label,
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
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
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_down_24),
                        contentDescription = null,
                        modifier = Modifier
                            .size(FormConstants.ICON_SIZE)
                            .rotate(if (expanded) 180f else 0f),
                        tint = if (isError) Error else Primary
                    )
                },
                isError = isError,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true },
                shape = RoundedCornerShape(FormConstants.INPUT_CORNER_RADIUS),
                textStyle = TextStyle(
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = InputBorderLight,
                    errorBorderColor = Error,
                    focusedLabelColor = Primary,
                    disabledTextColor = TextPrimaryLight,
                    disabledBorderColor = if (isError) Error else InputBorderLight,
                    disabledLabelColor = TextSecondaryLight
                ),
                enabled = false
            )

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(BackgroundPaperLight)
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (showIconInDropdown && option.icon != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(FormConstants.ICON_CONTAINER_SIZE)
                                            .clip(RoundedCornerShape(FormConstants.ICON_CONTAINER_RADIUS))
                                            .background(Primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = option.icon),
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(FormConstants.ICON_SIZE)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                }
                                Text(
                                    text = option.label,
                                    fontSize = 12.sp,
                                    fontFamily = CustomFontFamily,
                                    color = TextPrimaryLight
                                )
                            }
                        },
                        onClick = {
                            onValueSelected(option.value)
                            expanded = false
                        }
                    )
                    if (index < options.lastIndex) {
                        HorizontalDivider(color = DividerLight)
                    }
                }
            }
        }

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
}
