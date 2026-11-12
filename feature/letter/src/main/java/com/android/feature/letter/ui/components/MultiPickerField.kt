package com.android.feature.letter.ui.components
import com.android.core.designsystem.components.CoreSearchBar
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
import com.android.feature.letter.R
import com.android.core.designsystem.theme.*

/**
 * [lockedOption] is pinned in front and not removable. The caller keeps it out of both [options]
 * and [selectedOptions].
 *
 * [selectedOptions] carry their own labels: with [onSearchQueryChange] set, [options] holds only the
 * current server result, and a name picked from an earlier search must keep showing (SG-457).
 * Without it, [options] is the whole list and is filtered here.
 */
@Composable
fun <T> MultiPickerField(
    label: String,
    selectedOptions: List<DropdownOption<T>>,
    options: List<DropdownOption<T>>,
    onValuesChanged: (List<DropdownOption<T>>) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih opsi",
    isError: Boolean = false,
    errorMessage: String? = null,
    lockedOption: DropdownOption<T>? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    isSearching: Boolean = false
) {
    var showDialog by remember { mutableStateOf(false) }

    val displayText = remember(selectedOptions, lockedOption) {
        (listOfNotNull(lockedOption) + selectedOptions).joinToString(", ") { it.label }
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
                selectedOptions = selectedOptions,
                lockedOption = lockedOption,
                onSearchQueryChange = onSearchQueryChange,
                isSearching = isSearching,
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
    selectedOptions: List<DropdownOption<T>>,
    lockedOption: DropdownOption<T>?,
    onSearchQueryChange: ((String) -> Unit)?,
    isSearching: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<DropdownOption<T>>) -> Unit
) {
    var currentSelection by remember { mutableStateOf(selectedOptions) }
    var searchQuery by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(20) }

    // The box opens empty, so the server result must match an empty query too.
    LaunchedEffect(Unit) { onSearchQueryChange?.invoke("") }

    val filteredOptions = remember(searchQuery, options, onSearchQueryChange) {
        if (onSearchQueryChange != null || searchQuery.isBlank()) options
        else options.filter { it.label.contains(searchQuery, ignoreCase = true) }
    }

    val displayOptions = remember(filteredOptions, visibleCount) {
        filteredOptions.take(visibleCount)
    }

    val selectedItems = remember(currentSelection, lockedOption) {
        listOfNotNull(lockedOption) + currentSelection
    }

    fun toggle(option: DropdownOption<T>, checked: Boolean) {
        currentSelection = if (checked) {
            currentSelection + option
        } else {
            currentSelection.filterNot { it.value == option.value }
        }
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

                CoreSearchBar(
                    query = searchQuery,
                    onQueryChange = {
                        searchQuery = it
                        visibleCount = 20
                        onSearchQueryChange?.invoke(it)
                    },
                    containerColor = BackgroundGreyLight,
                    modifier = Modifier.padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING)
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
                            val isLocked = item == lockedOption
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
                                    if (!isLocked) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_close_24),
                                            contentDescription = "Hapus",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { toggle(item, checked = false) },
                                            tint = Primary
                                        )
                                    }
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
                    if (isSearching && filteredOptions.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Primary,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    } else if (filteredOptions.isEmpty()) {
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
                            val isSelected = currentSelection.any { it.value == option.value }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { toggle(option, checked = !isSelected) }
                                    .padding(
                                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                                        vertical = 12.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked -> toggle(option, checked) },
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