package com.android.core.designsystem.components.userfield

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.common.user.editor.EditProfileField
import com.android.core.designsystem.R
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

@Composable
fun ProfileFieldSectionCard(
    fields: List<EditProfileField>,
    onFieldClick: (EditProfileField) -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null,
) {
    SectionCardSurface(modifier = modifier) {
        if (notice != null) {
            SectionNotice(text = notice)
            FieldDivider()
        }
        fields.forEachIndexed { index, field ->
            ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
            if (index < fields.lastIndex) FieldDivider()
        }
    }
}

/**
 * Relatives are told apart by field-id prefix (`father_`, `mother_`, `guardian_`), as
 * ProfileFieldBuilder emits.
 */
@Composable
fun ProfileFieldFamilyCard(
    fields: List<EditProfileField>,
    onFieldClick: (EditProfileField) -> Unit,
    modifier: Modifier = Modifier,
    guardianToggle: GuardianToggle? = null,
) {
    val generalFields = fields.filter { field -> RELATIVE_PREFIXES.none { field.id.startsWith(it) } }
    val fatherFields = fields.filter { it.id.startsWith("father_") }
    val motherFields = fields.filter { it.id.startsWith("mother_") }
    val guardianFields = fields.filter { it.id.startsWith("guardian_") }

    SectionCardSurface(modifier = modifier) {
        val hasRelatives =
            fatherFields.isNotEmpty() || motherFields.isNotEmpty() || guardianFields.isNotEmpty()

        generalFields.forEachIndexed { index, field ->
            ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
            if (index < generalFields.lastIndex || hasRelatives) FieldDivider()
        }

        if (fatherFields.isNotEmpty()) {
            FamilySubHeading(title = "Data Ayah")
            fatherFields.forEachIndexed { index, field ->
                ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
                if (index < fatherFields.lastIndex ||
                    motherFields.isNotEmpty() ||
                    guardianFields.isNotEmpty()
                ) {
                    FieldDivider()
                }
            }
        }

        if (motherFields.isNotEmpty()) {
            FamilySubHeading(title = "Data Ibu")
            motherFields.forEachIndexed { index, field ->
                ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
                if (index < motherFields.lastIndex || guardianFields.isNotEmpty()) FieldDivider()
            }
        }

        if (guardianFields.isNotEmpty()) {
            if (guardianToggle == null) {
                FamilySubHeading(title = "Data Wali")
                guardianFields.forEachIndexed { index, field ->
                    ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
                    if (index < guardianFields.lastIndex) FieldDivider()
                }
            } else {
                FamilySubHeading(
                    title = "Data Wali",
                    trailing = {
                        Text(
                            text = if (guardianToggle.enabled) "Ada" else "Tidak Ada",
                            fontSize = 12.sp,
                            fontFamily = CustomFontFamily,
                            color = if (guardianToggle.enabled) Primary else TextSecondaryLight
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = guardianToggle.enabled,
                            onCheckedChange = { guardianToggle.onToggle() },
                        )
                    }
                )
                AnimatedVisibility(visible = guardianToggle.enabled) {
                    Column {
                        guardianFields.forEach { field ->
                            FieldDivider()
                            ProfileFieldItem(field = field, onClick = field.clickHandler(onFieldClick))
                        }
                    }
                }
            }
        }
    }
}

data class GuardianToggle(val enabled: Boolean, val onToggle: () -> Unit)

@Composable
private fun SectionCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

@Composable
private fun SectionNotice(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Warning.copy(alpha = 0.08f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_warning_24),
            contentDescription = null,
            tint = Warning,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontFamily = CustomFontFamily,
            color = Warning
        )
    }
}

@Composable
private fun FamilySubHeading(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundBodySolid)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
private fun FieldDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = DividerLight,
        thickness = 0.5.dp
    )
}

private val RELATIVE_PREFIXES = listOf("father_", "mother_", "guardian_")

private fun EditProfileField.clickHandler(
    onFieldClick: (EditProfileField) -> Unit,
): (() -> Unit)? = if (isEditable) ({ onFieldClick(this) }) else null
