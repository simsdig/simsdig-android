package com.android.feature.roombooking.ui.components

import com.android.core.designsystem.components.Dimens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.roombooking.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun DatePickerField(
    label: String,
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih tanggal",
    isError: Boolean = false,
    errorMessage: String? = null,
    helperText: String? = null,
    dateFormat: String = "yyyy-MM-dd",
    initialDate: String? = null,
    /** Friendly text shown in the field instead of the raw [value] (the callback still returns [dateFormat]). */
    displayText: String? = null,
    /** UTC millis of the earliest selectable day (inclusive); null = no lower bound. */
    minDateMillis: Long? = null,
    /** UTC millis of the latest selectable day (inclusive); null = no upper bound. */
    maxDateMillis: Long? = null,
    /** Years shown in the year picker; null = Material default (1900..2100). */
    yearRange: IntRange? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val fieldText = displayText?.takeIf { it.isNotBlank() } ?: value

    Column(modifier = modifier) {
        OutlinedTextField(
            value = fieldText,
            onValueChange = { },
            readOnly = true,
            singleLine = true,
            label = {
                Text(
                    text = label,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                )
            },
            placeholder = {
                Text(
                    text = placeholder,
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    color = TextSecondaryLight.copy(alpha = 0.6f)
                )
            },
            trailingIcon = {
                IconButton(onClick = { showDialog = true }) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_24),
                        contentDescription = "Pilih Tanggal",
                        tint = if (isError) Error else Primary,
                        modifier = Modifier.size(Dimens.ICON_SIZE)
                    )
                }
            },
            isError = isError,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true },
            shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
            textStyle = TextStyle(
                fontSize = 14.sp,
                fontFamily = CustomFontFamily
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = InputBorderLight,
                errorBorderColor = Error,
                focusedLabelColor = Primary,
                disabledTextColor = TextPrimaryLight,
                disabledBorderColor = if (isError) Error else InputBorderLight,
                disabledLabelColor = TextSecondaryLight
            ),
            enabled = false
        )

        // Helper text (hidden while an error is showing).
        if (helperText != null && !isError) {
            Text(
                text = helperText,
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }

        // Error message
        AnimatedVisibility(visible = isError && errorMessage != null) {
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
                    text = errorMessage ?: "",
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Error
                )
            }
        }
    }

    if (showDialog) {
        DatePickerDialogComponent(
            initialDate = initialDate ?: value.takeIf { it.isNotEmpty() },
            onDateSelected = {
                onDateSelected(it)
                showDialog = false
            },
            onDismiss = { showDialog = false },
            dateFormat = dateFormat,
            minDateMillis = minDateMillis,
            maxDateMillis = maxDateMillis,
            yearRange = yearRange,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerDialogComponent(
    initialDate: String?,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    dateFormat: String,
    minDateMillis: Long?,
    maxDateMillis: Long?,
    yearRange: IntRange?,
) {
    val dateFormatter = SimpleDateFormat(dateFormat, Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    val initialMillis = try {
        initialDate?.let { dateFormatter.parse(it)?.time }
    } catch (e: Exception) {
        null
    }

    // Constrain which days/years the user can pick.
    val selectableDates = remember(minDateMillis, maxDateMillis, yearRange) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                if (minDateMillis != null && utcTimeMillis < minDateMillis) return false
                if (maxDateMillis != null && utcTimeMillis > maxDateMillis) return false
                return true
            }

            override fun isSelectableYear(year: Int): Boolean =
                yearRange == null || year in yearRange
        }
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis ?: minDateMillis ?: System.currentTimeMillis(),
        yearRange = yearRange ?: DatePickerDefaults.YearRange,
        selectableDates = selectableDates,
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val selectedDate = dateFormatter.format(Date(millis))
                        onDateSelected(selectedDate)
                    }
                    onDismiss()
                }
            ) {
                Text(
                    text = "OK",
                    fontWeight = FontWeight.Medium,
                    fontFamily = CustomFontFamily,
                    color = Primary
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(width = 1.dp, color = Primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary)
            ) {
                Text(
                    text = "Batal",
                    fontFamily = CustomFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        colors = DatePickerDefaults.colors(
            containerColor = BackgroundPaperLight
        )
    ) {
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(
                containerColor = BackgroundPaperLight
            )
        )
    }
}
