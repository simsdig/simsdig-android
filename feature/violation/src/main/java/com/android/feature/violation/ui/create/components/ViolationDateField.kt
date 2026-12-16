package com.android.feature.violation.ui.create.components

import androidx.compose.ui.res.painterResource
import com.android.core.designsystem.R as DsR
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DisplayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))

private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickerDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** Days after [maxDate] are greyed out in the picker, because Core refuses a report dated in the future. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationDateField(
    label: String,
    value: LocalDate,
    maxDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }
    val open = {
        onOpen()
        showDialog = true
    }

    Column(modifier = modifier) {
        OutlinedTextField(
            value = value.format(DisplayFormat),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            trailingIcon = { Icon(painterResource(DsR.drawable.ic_calendar_24), contentDescription = "Pilih tanggal") },
            isError = errorMessage != null,
            shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = if (errorMessage != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.outline
                },
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = open)
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }

    if (showDialog) {
        val maxMillis = maxDate.toPickerMillis()
        val selectable = remember(maxDate) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxMillis

                override fun isSelectableYear(year: Int): Boolean = year <= maxDate.year
            }
        }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value.toPickerMillis(),
            selectableDates = selectable
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onDateSelected(it.toPickerDate()) }
                        showDialog = false
                    }
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } }
        ) {
            DatePicker(state = state)
        }
    }
}
