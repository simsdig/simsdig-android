package com.android.core.designsystem.components.userfield

import androidx.compose.ui.text.input.KeyboardType
import com.android.core.common.user.editor.FieldKeyboard

fun FieldKeyboard.toKeyboardType(): KeyboardType = when (this) {
    FieldKeyboard.TEXT -> KeyboardType.Text
    FieldKeyboard.EMAIL -> KeyboardType.Email
    FieldKeyboard.NUMBER -> KeyboardType.Number
    FieldKeyboard.PHONE -> KeyboardType.Phone
}
