package com.android.coreapp.ui.screen.profile.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.components.DatePickerField
import com.android.coreapp.ui.components.DropdownField
import com.android.coreapp.ui.components.DropdownOption
import com.android.coreapp.ui.components.NumberTextField
import com.android.coreapp.ui.components.PhoneNumberField
import com.android.coreapp.ui.components.TextInputField
import com.android.coreapp.ui.screen.profile.edit.EditProfileField
import com.android.coreapp.ui.screen.profile.edit.FieldType
import com.android.coreapp.ui.screen.profile.edit.formatPhoneForDisplay
import com.android.coreapp.ui.screen.profile.edit.parseDisplayToIso
import com.android.coreapp.ui.screen.profile.edit.parseIsoToDisplay
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun EditFieldSheet(
    field: EditProfileField,
    value: String,
    validationError: String?,
    onValueChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onDateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = field.label,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight
        )

        Spacer(modifier = Modifier.height(20.dp))

        when (field.fieldType) {
            FieldType.PHONE -> {
                PhoneNumberField(
                    label = field.label,
                    value = if (value.startsWith("62")) formatPhoneForDisplay(value) else value,
                    onValueChange = onValueChange,
                    isError = validationError != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.DATE -> {
                val isoValue = parseDisplayToIso(value)
                val simpleIso = if (isoValue.contains("T")) isoValue.split("T")[0] else isoValue
                DatePickerField(
                    label = field.label,
                    value = value,
                    initialDate = simpleIso,
                    onDateSelected = { isoDate -> onValueChange(parseIsoToDisplay(isoDate)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.DROPDOWN -> {
                val currentIndex = field.optionValues.indexOf(value)
                val displayValue = if (currentIndex >= 0 && currentIndex < field.options.size) {
                    field.options[currentIndex]
                } else value

                DropdownField(
                    label = field.label,
                    selectedValue = displayValue,
                    options = field.options.map { DropdownOption(it, it) },
                    onValueSelected = { newDisplayValue ->
                        val selectedIndex = field.options.indexOf(newDisplayValue)
                        val newValue = if (selectedIndex >= 0 && selectedIndex < field.optionValues.size) {
                            field.optionValues[selectedIndex]
                        } else newDisplayValue
                        onValueChange(newValue)
                    },
                    isError = validationError != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.MULTI_SELECT -> {
                val selectedSet = value.split(",").filter { it.isNotBlank() }.toHashSet()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    field.options.forEachIndexed { index, option ->
                        val optVal = field.optionValues.getOrElse(index) { option }
                        val isChecked = optVal in selectedSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val newSet = selectedSet.toMutableSet()
                                    if (isChecked) newSet.remove(optVal) else newSet.add(optVal)
                                    onValueChange(newSet.joinToString(","))
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = isChecked, onCheckedChange = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option,
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextPrimaryLight
                            )
                        }
                    }
                }
            }
            FieldType.NUMBER, FieldType.NIK, FieldType.NISN -> {
                NumberTextField(
                    value = value,
                    onValueChange = onValueChange,
                    label = field.label,
                    placeholder = field.placeholder,
                    isError = validationError != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> {
                TextInputField(
                    value = value,
                    onValueChange = onValueChange,
                    label = field.label,
                    placeholder = field.placeholder,
                    isError = validationError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = field.keyboardType),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        AnimatedVisibility(visible = validationError != null) {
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
                    text = validationError ?: "",
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Error
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Batal",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight
                )
            }
            ButtonCustom(
                text = "Selesai",
                onClick = onSave,
                enabled = validationError == null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
