package com.android.feature.jadwal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.feature.jadwal.ui.jadwal.ClassOption

private const val ALL_CLASSES_LABEL = "Semua Kelas"

/** Pill-style class filter. Options come from the data; the first item resets to all classes. */
@Composable
fun ClassFilterDropdown(
    classes: List<ClassOption>,
    selectedClassId: String?,
    selectedClassName: String?,
    onClassSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = selectedClassName ?: ALL_CLASSES_LABEL

    Row(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(BackgroundPaperLight)
                .border(1.dp, Primary.copy(alpha = 0.25f), RoundedCornerShape(50))
                .clickable { expanded = true }
                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = currentLabel,
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Pilih kelas",
                tint = Primary,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = BackgroundBodySolid,
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = ALL_CLASSES_LABEL,
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (selectedClassId == null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedClassId == null) Primary else TextPrimaryLight,
                    )
                },
                onClick = {
                    expanded = false
                    onClassSelected(null)
                },
            )
            classes.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.name,
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            fontWeight = if (option.id == selectedClassId) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (option.id == selectedClassId) Primary else TextPrimaryLight,
                        )
                    },
                    onClick = {
                        expanded = false
                        onClassSelected(option.id)
                    },
                )
            }
        }
    }
}
