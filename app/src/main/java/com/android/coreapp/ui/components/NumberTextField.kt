package com.android.coreapp.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.TextSecondaryLight

/**
 * Number TextField - TextField khusus untuk input angka
 */
@Composable
fun NumberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    helperText: String? = null,
    enabled: Boolean = true,
    suffix: String? = null
) {
    CustomOutlinedTextField(
        value = value,
        onValueChange = { newValue ->
            // Only allow digits
            if (newValue.all { it.isDigit() } || newValue.isEmpty()) {
                onValueChange(newValue)
            }
        },
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        isError = isError,
        errorMessage = errorMessage,
        helperText = helperText,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
        ),
        trailingIcon = suffix?.let {
            {
                Text(
                    text = it,
                    fontSize = 14.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
        }
    )
}