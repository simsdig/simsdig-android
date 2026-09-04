package com.android.core.designsystem.components.userfield

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.common.user.editor.FieldIcon
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.DatePickerField
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.DropdownField
import com.android.core.designsystem.components.DropdownOption
import com.android.core.designsystem.components.NumberTextField
import com.android.core.designsystem.components.PhoneNumberField
import com.android.core.designsystem.components.TextInputField
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.formatPhoneForDisplay
import com.android.core.common.user.editor.parseDisplayToIso
import com.android.core.common.user.editor.parseIsoToDisplay
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight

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
    Column(modifier = modifier.contentWidth()) {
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

                // Legacy/off-list stored values (e.g. "GTT") aren't in the known option list —
                // add them as a selectable fallback so they stay visible instead of showing blank.
                val isOffListValue = value.isNotBlank() && currentIndex < 0
                val displayOptions = if (isOffListValue) field.options + value else field.options
                val displayOptionValues = if (isOffListValue) field.optionValues + value else field.optionValues

                DropdownField(
                    label = field.label,
                    selectedValue = displayValue,
                    options = displayOptions.map { DropdownOption(it, it) },
                    onValueSelected = { newDisplayValue ->
                        val selectedIndex = displayOptions.indexOf(newDisplayValue)
                        val newValue = if (selectedIndex >= 0 && selectedIndex < displayOptionValues.size) {
                            displayOptionValues[selectedIndex]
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
                    keyboardOptions = KeyboardOptions(keyboardType = field.keyboardType.toKeyboardType()),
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
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(width = 1.dp, color = Primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = "Batal",
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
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

@AdaptivePreviews
@Composable
private fun EditFieldSheetPreview() {
    CoreAppTheme(darkTheme = false) {
        EditFieldSheet(
            field = EditProfileField(id = "nickname", label = "Nama panggilan", value = "Siti", icon = FieldIcon.PERSON),
            value = "Siti",
            validationError = null,
            onValueChange = {},
            onCancel = {},
            onSave = {},
            onClear = {},
            onDateClick = {},
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
