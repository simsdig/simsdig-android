package com.android.core.designsystem.components.userfield

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.R
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldType
import com.android.core.common.user.editor.formatPhoneForDisplay
import com.android.core.common.user.editor.parseIsoToDisplay
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@Composable
fun ProfileFieldItem(
    field: EditProfileField,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val displayValue = getDisplayValue(field)
    val isEmpty = field.value.isBlank() || field.value == "-"
    val isEditable = field.isEditable && onClick != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = field.label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                isEmpty && isEditable -> {
                    AddChip()
                }
                isEmpty -> {
                    Text(
                        text = "—",
                        fontSize = 15.sp,
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight.copy(alpha = 0.45f)
                    )
                }
                else -> {
                    Text(
                        text = displayValue,
                        fontSize = 15.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isEditable) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                            contentDescription = null,
                            tint = Primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddChip() {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Primary.copy(alpha = 0.08f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_add_24),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Tambah",
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = Primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun getDisplayValue(field: EditProfileField): String {
    if (field.value.isBlank() || field.value == "-") return field.placeholder

    return when (field.fieldType) {
        FieldType.DROPDOWN -> {
            val index = field.optionValues.indexOf(field.value)
            if (index >= 0 && index < field.options.size) field.options[index] else field.value
        }
        FieldType.MULTI_SELECT -> {
            val selectedValues = field.value.split(",").filter { it.isNotBlank() }
            selectedValues.mapNotNull { v ->
                val idx = field.optionValues.indexOf(v)
                if (idx >= 0) field.options.getOrNull(idx) else null
            }.joinToString(", ").ifBlank { field.value }
        }
        FieldType.DATE -> parseIsoToDisplay(field.value)
        FieldType.PHONE -> formatPhoneForDisplay(field.value)
        FieldType.NUMBER -> when (field.id) {
            "height" -> "${field.value} cm"
            "weight" -> "${field.value} kg"
            "distance" -> "${field.value} km"
            "travelTime" -> "${field.value} menit"
            else -> field.value
        }
        else -> field.value
    }
}
