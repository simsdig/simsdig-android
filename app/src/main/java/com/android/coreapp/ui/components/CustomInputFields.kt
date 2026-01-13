package com.android.coreapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun CustomDropdownField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value.takeIf { it != "-" } ?: "",
            onValueChange = { },
            readOnly = true,
            label = {
                Text(
                    text = label,
                    fontFamily = CustomFontFamily
                )
            },
            trailingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_down_24),
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (expanded) 180f else 0f),
                    tint = if (isError) Error else Primary
                )
            },
            isError = isError,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = InputBorderLight,
                errorBorderColor = Error,
                focusedLabelColor = Primary,
                cursorColor = Primary,
                disabledTextColor = TextPrimaryLight,
                disabledBorderColor = InputBorderLight,
                disabledLabelColor = TextSecondaryLight
            ),
            enabled = false
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .background(BackgroundPaperLight)
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextPrimaryLight
                        )
                    },
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    }
                )
                if (index < options.lastIndex) {
                    HorizontalDivider(color = DividerLight)
                }
            }
        }
    }
}

data class CountryCode(
    val code: String,
    val dialCode: String,
    val flag: String
)

@Composable
fun PhoneNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorMessage: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf(CountryCode("ID", "+62", "🇮🇩")) }

    val phoneComponents = remember(value) {
        if (value.isNotBlank() && value != "-") {
            val phoneValue = value.trim()
            when {
                phoneValue.startsWith("+62") -> {
                    selectedCountry = CountryCode("ID", "+62", "🇮🇩")
                    Pair("+62", phoneValue.removePrefix("+62").trim())
                }
                phoneValue.startsWith("62") -> {
                    selectedCountry = CountryCode("ID", "+62", "🇮🇩")
                    Pair("+62", phoneValue.removePrefix("62").trim())
                }
                phoneValue.startsWith("0") -> {
                    selectedCountry = CountryCode("ID", "+62", "🇮🇩")
                    Pair("+62", phoneValue.removePrefix("0").trim())
                }
                else -> Pair("+62", phoneValue)
            }
        } else {
            Pair("+62", "")
        }
    }

    var phoneNumber by remember(value) { mutableStateOf(phoneComponents.second) }

//    val countryCodes = listOf(
//        CountryCode("ID", "+62", "🇮🇩"),
//        CountryCode("MY", "+60", "🇲🇾"),
//        CountryCode("SG", "+65", "🇸🇬"),
//        CountryCode("US", "+1", "🇺🇸"),
//        CountryCode("GB", "+44", "🇬🇧")
//    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Country Code Selector
            Box {
                OutlinedTextField(
                    value = "${selectedCountry.flag} ${selectedCountry.dialCode}",
                    onValueChange = { },
                    readOnly = true,
                    trailingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_down_24),
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(if (expanded) 180f else 0f),
                            tint = Primary
                        )
                    },
                    modifier = Modifier
                        .width(130.dp)
                        .clickable { expanded = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = InputBorderLight,
                        disabledTextColor = TextPrimaryLight,
                        disabledBorderColor = InputBorderLight
                    ),
                    enabled = false,
                    singleLine = true
                )

//                DropdownMenu(
//                    expanded = expanded,
//                    onDismissRequest = { expanded = false },
//                    modifier = Modifier.background(BackgroundPaperLight)
//                ) {
//                    countryCodes.forEachIndexed { index, country ->
//                        DropdownMenuItem(
//                            text = {
//                                Row(verticalAlignment = Alignment.CenterVertically) {
//                                    Text(
//                                        text = country.flag,
//                                        fontSize = 20.sp
//                                    )
//                                    Spacer(modifier = Modifier.width(8.dp))
//                                    Text(
//                                        text = "${country.code} ${country.dialCode}",
//                                        fontSize = 14.sp,
//                                        fontFamily = CustomFontFamily,
//                                        color = TextPrimaryLight
//                                    )
//                                }
//                            },
//                            onClick = {
//                                selectedCountry = country
//                                expanded = false
//                                // Update the full phone number
//                                if (phoneNumber.isNotBlank()) {
//                                    onValueChange("${country.dialCode}$phoneNumber")
//                                }
//                            }
//                        )
//                        if (index < countryCodes.lastIndex) {
//                            HorizontalDivider(color = DividerLight)
//                        }
//                    }
//                }
            }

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
                        "${selectedCountry.dialCode}$filtered"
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

