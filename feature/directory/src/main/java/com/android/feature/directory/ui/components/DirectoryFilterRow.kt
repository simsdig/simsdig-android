package com.android.feature.directory.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.core.common.user.editor.ProfileOption
import com.android.core.common.user.editor.ProfileOptions
import com.android.feature.directory.domain.model.Gender

/**
 * Gender is two values, so it gets plain chips. Status kepegawaian is 29 — a chip row would scroll
 * for half a screen — so it collapses into one chip that opens a menu and shows the current pick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryFilterRow(
    kind: DirectoryKind,
    selectedGender: Gender?,
    selectedEmploymentStatus: ProfileOption?,
    onGenderChange: (Gender?) -> Unit,
    onEmploymentStatusChange: (ProfileOption?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DirectoryFilterChip(
            selected = selectedGender == null,
            label = "Semua",
            onClick = { onGenderChange(null) },
        )
        Gender.entries.forEach { gender ->
            DirectoryFilterChip(
                selected = selectedGender == gender,
                label = gender.label,
                onClick = { onGenderChange(gender.takeIf { selectedGender != it }) },
            )
        }

        if (kind.supportsEmploymentStatus) {
            EmploymentStatusChip(
                selected = selectedEmploymentStatus,
                onChange = onEmploymentStatusChange,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectoryFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontFamily = CustomFontFamily, fontSize = 13.sp) },
        trailingIcon = trailingIcon,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Primary.copy(alpha = 0.12f),
            selectedLabelColor = Primary,
        ),
    )
}

@Composable
private fun EmploymentStatusChip(
    selected: ProfileOption?,
    onChange: (ProfileOption?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        DirectoryFilterChip(
            selected = selected != null,
            label = selected?.label ?: "Status kepegawaian",
            onClick = { expanded = true },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            DropdownMenuItem(
                text = { Text("Semua status", fontFamily = CustomFontFamily, fontSize = 14.sp) },
                onClick = {
                    expanded = false
                    onChange(null)
                },
            )
            ProfileOptions.employmentStatus.forEach { status ->
                DropdownMenuItem(
                    text = { Text(status.label, fontFamily = CustomFontFamily, fontSize = 14.sp) },
                    onClick = {
                        expanded = false
                        onChange(status)
                    },
                )
            }
        }
    }
}
