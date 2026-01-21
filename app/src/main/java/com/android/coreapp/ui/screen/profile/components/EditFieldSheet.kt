package com.android.coreapp.ui.screen.profile.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ClickableTextField
import com.android.coreapp.ui.components.CustomButton
import com.android.coreapp.ui.components.CustomDropdownField
import com.android.coreapp.ui.components.CustomOutlinedTextField
import com.android.coreapp.ui.components.PhoneNumberField
import com.android.coreapp.ui.screen.profile.edit.EditProfileField
import com.android.coreapp.ui.screen.profile.edit.FieldType
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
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
    onDateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = "Edit ${field.label}",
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
                    value = value,
                    onValueChange = onValueChange,
                    isError = validationError != null,
                    errorMessage = validationError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.DATE -> {
                ClickableTextField(
                    value = value,
                    onClick = onDateClick,
                    label = field.label,
                    placeholder = "Pilih tanggal",
                    trailingIcon = {
                        IconButton(onClick = onDateClick) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_calendar_24),
                                contentDescription = "Pilih Tanggal",
                                tint = Primary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.DROPDOWN -> {
                val currentIndex = field.optionValues.indexOf(value)
                val displayValue = if (currentIndex >= 0 && currentIndex < field.options.size) {
                    field.options[currentIndex]
                } else {
                    value
                }

                CustomDropdownField(
                    label = field.label,
                    value = displayValue,
                    options = field.options,
                    onValueChange = { newDisplayValue ->
                        val selectedIndex = field.options.indexOf(newDisplayValue)
                        val newValue = if (selectedIndex >= 0 && selectedIndex < field.optionValues.size) {
                            field.optionValues[selectedIndex]
                        } else {
                            newDisplayValue
                        }
                        onValueChange(newValue)
                    },
                    isError = validationError != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FieldType.NUMBER, FieldType.NIK, FieldType.NISN -> {
                CustomOutlinedTextField(
                    value = value,
                    onValueChange = { newValue ->
                        if (newValue.all { it.isDigit() } || newValue.isEmpty()) {
                            onValueChange(newValue)
                        }
                    },
                    label = field.label,
                    placeholder = field.placeholder,
                    isError = validationError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> {
                CustomOutlinedTextField(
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

        // Validation Error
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

        Spacer(modifier = Modifier.height(24.dp))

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

            CustomButton(
                text = "Simpan",
                onClick = onSave,
                enabled = validationError == null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
