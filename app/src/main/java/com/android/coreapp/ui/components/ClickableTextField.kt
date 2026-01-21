package com.android.coreapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Clickable TextField - TextField yang bisa diklik (untuk date picker, dropdown, dll)
 */
@Composable
fun ClickableTextField(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    Box(modifier = modifier.clickable { onClick() }) {
        CustomOutlinedTextField(
            value = value,
            onValueChange = { },
            label = label,
            placeholder = placeholder,
            isError = isError,
            errorMessage = errorMessage,
            enabled = false,
            readOnly = true,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon
        )
    }
}