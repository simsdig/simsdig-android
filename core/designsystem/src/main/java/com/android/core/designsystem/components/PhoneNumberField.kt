package com.android.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

data class CountryCode(
    val code: String,
    val dialCode: String,
    val flag: String
)

// Only Indonesia is supported end-to-end (see EditProfileViewModel.cleanPhoneNumber/saveField,
// which both assume a "0"/"62" Indonesian local number) — the country box below is a fixed
// display, not a picker, so the dial code can never drift from +62.
private val indonesiaCountryCode = CountryCode("ID", "+62", "🇮🇩")

@Composable
fun PhoneNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorMessage: String? = null
) {
    val phoneComponents = remember(value) {
        if (value.isNotBlank() && value != "-") {
            val phoneValue = value.trim()
            when {
                phoneValue.startsWith("+62") -> phoneValue.removePrefix("+62").trim()
                phoneValue.startsWith("62") -> phoneValue.removePrefix("62").trim()
                phoneValue.startsWith("0") -> phoneValue.removePrefix("0").trim()
                else -> phoneValue
            }
        } else {
            ""
        }
    }

    var phoneNumber by remember(value) { mutableStateOf(phoneComponents) }

    Column(modifier = modifier.contentWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = "${indonesiaCountryCode.flag} ${indonesiaCountryCode.dialCode}",
                onValueChange = { },
                readOnly = true,
                label = {
                    Text(
                        text = "Kode",
                        fontFamily = CustomFontFamily
                    )
                },
                modifier = Modifier.width(130.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledTextColor = TextPrimaryLight,
                    disabledBorderColor = InputBorderLight,
                    disabledLabelColor = TextSecondaryLight
                ),
                enabled = false,
                singleLine = true
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Phone Number Input
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { newValue ->
                    // Only allow digits
                    val filtered = newValue.filter { it.isDigit() }
                    phoneNumber = filtered
                    // Combine with country code
                    val fullNumber = if (filtered.isNotBlank()) {
                        "${indonesiaCountryCode.dialCode}$filtered"
                    } else {
                        ""
                    }
                    onValueChange(fullNumber)
                },
                label = {
                    Text(
                        text = label,
                        fontFamily = CustomFontFamily
                    )
                },
                placeholder = {
                    Text(
                        text = "8123456789",
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight
                    )
                },
                isError = isError,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = InputBorderLight,
                    errorBorderColor = Error,
                    focusedLabelColor = Primary,
                    cursorColor = Primary
                ),
                singleLine = true
            )
        }

        if (isError && errorMessage != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.padding(start = 8.dp),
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
    }
}

@AdaptivePreviews
@Composable
private fun PhoneNumberFieldPreview() {
    CoreAppTheme(darkTheme = false) {
        PhoneNumberField(
            label = "Nomor HP",
            value = "+628123456789",
            onValueChange = {},
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING)
        )
    }
}
