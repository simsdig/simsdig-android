package com.android.core.designsystem.components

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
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
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

data class DropdownOption<T>(
    val value: T,
    val label: String,
    val icon: Int? = null
)
@Composable
fun <T> DropdownField(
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
    val selectedOption = options.find { it.value == selectedValue }
    val displayValue = selectedOption?.label ?: ""

    Column(modifier = modifier.fillMaxWidth().contentWidth()) {
        Box {
            OutlinedTextField(
                value = displayValue,
                onValueChange = { },
                readOnly = true,
                leadingIcon = if (showIconInDropdown && selectedOption?.icon != null) {
                    {
                        Image(
                            painter = painterResource(id = selectedOption.icon!!),
                            contentDescription = null,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                } else null,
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
                            .size(Dimens.ICON_SIZE)
                            .rotate(if (expanded) 180f else 0f),
                        tint = if (isError) Error else Primary
                    )
                },
                isError = isError,
                modifier = Modifier
                    .fillMaxWidth(),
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
                    disabledLabelColor = TextSecondaryLight
                ),
                enabled = false
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .clickable { expanded = true }
            )

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    // The popup measures against the window, not the field. Capping first keeps
                    // the menu in step with the capped field on a tablet (0.8 x 640dp) while a
                    // phone, narrower than the cap, still gets 0.8 x its window as before.
                    .widthIn(max = Dimens.MAX_CONTENT_WIDTH)
                    .fillMaxWidth(0.8f)
                    .background(BackgroundPaperLight, RoundedCornerShape(12.dp))
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = option.value == selectedValue
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (showIconInDropdown && option.icon != null) {
                                    Image(
                                        painter = painterResource(id = option.icon),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Fit
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }

                                Column {
                                    Text(
                                        text = option.label,
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = if (isSelected) Primary else TextPrimaryLight,
                                        style = if (isSelected)
                                            TextStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                        else
                                            TextStyle.Default
                                    )
                                }
                            }
                        },
                        onClick = {
                            onValueSelected(option.value)
                            expanded = false
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp,
                            vertical = 8.dp
                        )
                    )
                    if (index < options.lastIndex) {
                        HorizontalDivider(
                            color = DividerLight,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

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

@AdaptivePreviews
@Composable
private fun DropdownFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        DropdownField(
            label = "Kelas",
            selectedValue = "x-1",
            options = listOf(DropdownOption("x-1", "X-1"), DropdownOption("x-2", "X-2")),
            onValueSelected = {},
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
