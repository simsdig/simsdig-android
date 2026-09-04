package com.android.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextSecondaryLight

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
    TextInputField(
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

@AdaptivePreviews
@Composable
private fun NumberTextFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        NumberTextField(
            value = "165",
            onValueChange = {},
            label = "Tinggi badan",
            suffix = "cm",
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
