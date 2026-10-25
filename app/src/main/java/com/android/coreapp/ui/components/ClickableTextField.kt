package com.android.coreapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun CoreClickableTextField(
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
        TextInputField(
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