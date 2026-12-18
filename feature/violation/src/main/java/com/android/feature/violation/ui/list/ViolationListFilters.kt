package com.android.feature.violation.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.CoreSearchBarDefaults
import com.android.core.designsystem.components.DatePickerField
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val PICKER_PATTERN = "dd/MM/yyyy"
private val pickerFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern(PICKER_PATTERN)

@Composable
fun ViolationStatusTabs(
    selected: ViolationStatusFilter,
    onSelected: (ViolationStatusFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    TabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = BackgroundPaperLight,
        contentColor = Primary,
        modifier = modifier
    ) {
        ViolationStatusFilter.entries.forEach { filter ->
            val isSelected = filter == selected
            Tab(
                selected = isSelected,
                onClick = { onSelected(filter) },
                selectedContentColor = Primary,
                unselectedContentColor = TextSecondaryLight,
                text = {
                    Text(
                        text = filter.label,
                        fontSize = 13.sp,
                        fontFamily = CustomFontFamily,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
fun ViolationSearchAndDates(
    searchQuery: String,
    dateFrom: LocalDate?,
    dateTo: LocalDate?,
    onSearchChange: (String) -> Unit,
    onDateFromChange: (LocalDate?) -> Unit,
    onDateToChange: (LocalDate?) -> Unit,
    onClearDates: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CoreSearchBar(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Cari siswa, jenis, atau deskripsi (min. 3 huruf)",
            debounceMillis = CoreSearchBarDefaults.DEBOUNCE_MILLIS
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField(
                label = "Dari",
                value = dateFrom?.format(pickerFormatter).orEmpty(),
                onDateSelected = { onDateFromChange(parse(it)) },
                placeholder = "Pilih",
                dateFormat = PICKER_PATTERN,
                modifier = Modifier.weight(1f)
            )
            DatePickerField(
                label = "Sampai",
                value = dateTo?.format(pickerFormatter).orEmpty(),
                onDateSelected = { onDateToChange(parse(it)) },
                placeholder = "Pilih",
                dateFormat = PICKER_PATTERN,
                minDate = dateFrom?.format(pickerFormatter),
                modifier = Modifier.weight(1f)
            )
        }
        if (dateFrom != null || dateTo != null) {
            TextButton(onClick = onClearDates) {
                Text(text = "Hapus filter tanggal", fontFamily = CustomFontFamily, fontSize = 13.sp)
            }
        }
    }
}

private fun parse(text: String): LocalDate? = runCatching { LocalDate.parse(text, pickerFormatter) }.getOrNull()
