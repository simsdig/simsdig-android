package com.android.coreapp.ui.components
import com.android.core.designsystem.components.Dimens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.android.core.designsystem.theme.*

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
                    modifier = Modifier.size(Dimens.ICON_SIZE),
                    tint = if (isError) Error else Primary
                )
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
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(20) }

    val filteredOptions = remember(searchQuery, options) {
        if (searchQuery.isBlank()) options
        else options.filter { it.label.contains(searchQuery, ignoreCase = true) }
    }

    val displayOptions = remember(filteredOptions, visibleCount) {
        filteredOptions.take(visibleCount)
    }

    val selectedItems = remember(currentSelection, options) {
        options.filter { it.value in currentSelection }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp),
            shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight)
        ) {
            Column(
                modifier = Modifier.padding(vertical = Dimens.CONTENT_VERTICAL_PADDING)
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { 
                        searchQuery = it 
                        visibleCount = 20
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING),
                    placeholder = {
                        Text(
                            text = "Cari...",
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight.copy(alpha = 0.6f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search_24),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = Primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close_24),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = TextSecondaryLight
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = TextStyle(fontSize = 14.sp, fontFamily = CustomFontFamily),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = InputBorderLight
                    )
                )

                if (selectedItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Terpilih (${selectedItems.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondaryLight,
                        modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(selectedItems) { item ->
                            Surface(
                                color = Primary.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Primary.copy(alpha = 0.2f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.label,
                                        fontSize = 12.sp,
                                        color = Primary,
                                        fontFamily = CustomFontFamily
                                    )
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_close_24),
                                        contentDescription = "Hapus",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { currentSelection = currentSelection - item.value },
                                        tint = Primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DividerLight)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 8.dp)
                ) {
                    if (filteredOptions.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tidak ada hasil ditemukan",
                                    fontSize = 14.sp,
                                    color = TextSecondaryLight,
                                    fontFamily = CustomFontFamily
                                )
                            }
                        }
                    } else {
                        items(displayOptions) { option ->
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
                                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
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
                                    color = if (isSelected) Primary else TextPrimaryLight,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                )
                            }
                        }

                        if (visibleCount < filteredOptions.size) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Lihat lebih banyak",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Primary,
                                        fontFamily = CustomFontFamily,
                                        modifier = Modifier.clickable { visibleCount += 20 }
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = DividerLight)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(currentSelection) },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(8.dp),
                        enabled = true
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