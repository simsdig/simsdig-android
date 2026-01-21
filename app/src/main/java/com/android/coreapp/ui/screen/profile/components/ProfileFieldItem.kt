package com.android.coreapp.ui.screen.profile.components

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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.FormConstants
import com.android.coreapp.ui.screen.profile.edit.EditProfileField
import com.android.coreapp.ui.screen.profile.edit.FieldType
import com.android.coreapp.ui.screen.profile.edit.formatPhoneForDisplay
import com.android.coreapp.ui.screen.profile.edit.parseIsoToDisplay
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@Composable
fun ProfileFieldItem(
    field: EditProfileField,
    icon: Painter,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val displayValue = if (field.value.isBlank()) {
        field.placeholder
    } else {
        getDisplayValue(field)
    }

    val valueColor = when {
        field.value.isBlank() -> TextSecondaryLight.copy(alpha = 0.6f)
        !field.isEditable -> TextSecondaryLight
        else -> TextPrimaryLight
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(
                horizontal = FormConstants.SECTION_HEADER_PADDING,
                vertical = FormConstants.FIELD_VERTICAL_PADDING
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon Container
        Box(
            modifier = Modifier
                .size(FormConstants.ICON_CONTAINER_SIZE)
                .clip(RoundedCornerShape(FormConstants.ICON_CONTAINER_RADIUS))
                .background(if (field.isEditable) Primary.copy(alpha = 0.1f) else DividerLight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = if (field.isEditable) Primary else TextSecondaryLight,
                modifier = Modifier.size(FormConstants.ICON_SIZE)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = field.label,
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = displayValue,
                fontSize = 15.sp,
                fontWeight = if (field.value.isBlank()) FontWeight.Normal else FontWeight.Medium,
                fontFamily = CustomFontFamily,
                color = valueColor
            )
        }

        if (field.isEditable) {
            Icon(
                painter = painterResource(id = R.drawable.ic_edit_24),
                contentDescription = "Edit ${field.label}",
                tint = Primary.copy(alpha = 0.7f),
                modifier = Modifier.size(FormConstants.ICON_SIZE)
            )
        }
    }
}

private fun getDisplayValue(field: EditProfileField): String {
    if (field.value.isBlank()) return field.placeholder

    return when (field.fieldType) {
        FieldType.DROPDOWN -> {
            val index = field.optionValues.indexOf(field.value)
            if (index >= 0 && index < field.options.size) {
                field.options[index]
            } else {
                field.value
            }
        }
        FieldType.DATE -> parseIsoToDisplay(field.value)
        FieldType.PHONE -> formatPhoneForDisplay(field.value)
        FieldType.NUMBER -> {
            when (field.id) {
                "height" -> "${field.value} cm"
                "weight" -> "${field.value} kg"
                "distance" -> "${field.value} km"
                "travelTime" -> "${field.value} menit"
                else -> field.value
            }
        }
        else -> field.value
    }
}
