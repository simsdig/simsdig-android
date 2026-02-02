package com.android.coreapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.android.coreapp.R
import com.android.coreapp.ui.theme.*

@Composable
fun <T> MultiPickerField(
    label: String,
    selectedValues: List<T>,
    options: List<DropdownOption<T>>,
    onValuesChanged: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih opsi",
    isError: Boolean = false,
    errorMessage: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    val displayText = remember(selectedValues, options) {
        if (selectedValues.isEmpty()) ""
        else {
            val names = selectedValues.mapNotNull { value ->
                options.find { it.value == value }?.label
            }
            if (names.isEmpty()) "" else names.joinToString(", ")
        }
    }

    Column(modifier = modifier) {
        OutlinedTextField(
            value = displayText,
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
                    modifier = Modifier.size(CoreConstants.ICON_SIZE),
                    tint = if (isError) Error else Primary
                )
            },
            isError = isError,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true },
            shape = RoundedCornerShape(CoreConstants.INPUT_CORNER_RADIUS),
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

        if (isError && errorMessage != null) {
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
                    text = errorMessage,
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Error
                )
            }
        }

        if (showDialog) {
            MultiSelectionDialog(
                title = label,
                options = options,
                selectedValues = selectedValues,
                onDismiss = { showDialog = false },
                onSave = { newValues ->
                    onValuesChanged(newValues)
                    showDialog = false
                }
            )
        }
    }
}

@Composable
private fun <T> MultiSelectionDialog(
    title: String,
    options: List<DropdownOption<T>>,
    selectedValues: List<T>,
    onDismiss: () -> Unit,
    onSave: (List<T>) -> Unit
) {
    var currentSelection by remember { mutableStateOf(selectedValues) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp),
            shape = RoundedCornerShape(CoreConstants.CARD_CORNER_RADIUS),
            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
        ) {
            Column(
                modifier = Modifier.padding(CoreConstants.CONTENT_VERTICAL_PADDING)
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    modifier = Modifier.padding(horizontal = CoreConstants.CONTENT_HORIZONTAL_PADDING)
                )

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = DividerLight)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 8.dp)
                ) {
                    items(options) { option ->
                        val isSelected = currentSelection.contains(option.value)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentSelection = if (isSelected) {
                                        currentSelection - option.value
                                    } else {
                                        currentSelection + option.value
                                    }
                                }
                                .padding(
                                    horizontal = CoreConstants.CONTENT_HORIZONTAL_PADDING,
                                    vertical = 12.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    currentSelection = if (checked) {
                                        currentSelection + option.value
                                    } else {
                                        currentSelection - option.value
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Primary,
                                    uncheckedColor = TextSecondaryLight,
                                    checkmarkColor = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = option.label,
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextPrimaryLight
                            )
                        }
                    }
                }

                HorizontalDivider(color = DividerLight)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CoreConstants.CONTENT_HORIZONTAL_PADDING),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Batal",
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(currentSelection) },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Simpan",
                            fontFamily = CustomFontFamily,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
