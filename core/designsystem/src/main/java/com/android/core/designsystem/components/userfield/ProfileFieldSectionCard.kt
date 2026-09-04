package com.android.core.designsystem.components.userfield

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import com.android.core.common.user.editor.FieldIcon
import com.android.core.designsystem.R
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

/**
 * The rounded card one section of a profile editor renders into: a divided list of
 * [ProfileFieldItem]s, optionally preceded by a warning strip.
 *
 * Lifted out of `:feature:profile`'s `EditProfileContent` when the admin editor in
 * `:feature:directory` needed the same three cards. `:feature:*` may not depend on `:feature:*`
 * (`.docs/ARCHITECTURE.md`), and the alternative was a second copy of two hundred lines of card
 * chrome that would drift the first time a divider moved.
 *
 * @param notice shown above the fields in the warning colour — the address section uses it to say
 *   the cascade has changed but nothing is saved yet. Null renders no strip.
 */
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
 * The "Data Keluarga" card: the section's own fields, then a sub-headed block per relative.
 *
 * The relatives are told apart by field-id prefix (`father_`, `mother_`, `guardian_`) rather than
 * by a separate model, which is what [com.android.core.common.user.editor.ProfileFieldBuilder]
 * emits.
 *
 * @param guardianToggle when non-null, the wali block gets a switch and collapses while it is off —
 *   a student record may simply have no wali. Pass null where there is nothing to toggle (guru and
 *   tendik carry ayah and ibu only).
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

/** The wali switch's state and callback, kept together so the card takes one nullable parameter. */
data class GuardianToggle(val enabled: Boolean, val onToggle: () -> Unit)

@Composable
private fun SectionCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // Cap before the chrome, so shadow, clip and border hug the 640dp card on a tablet
            // rather than the full-width strip behind it; a no-op on a phone.
            .contentWidth()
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

/** A read-only field is not a tap target — the card decides that once, for every caller. */
private fun EditProfileField.clickHandler(
    onFieldClick: (EditProfileField) -> Unit,
): (() -> Unit)? = if (isEditable) ({ onFieldClick(this) }) else null

@AdaptivePreviews
@Composable
private fun ProfileFieldCardsPreview() {
    CoreAppTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(Dimens.CONTENT_HORIZONTAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProfileFieldSectionCard(
                fields = listOf(
                    EditProfileField(id = "name", label = "Nama lengkap", value = "Siti Rahma", icon = FieldIcon.PERSON),
                    EditProfileField(id = "email", label = "Email", value = "", icon = FieldIcon.EMAIL),
                    EditProfileField(id = "nisn", label = "NISN", value = "0051234567", icon = FieldIcon.BADGE, isEditable = false),
                ),
                onFieldClick = {},
                notice = "Alamat berubah, belum disimpan"
            )
            ProfileFieldFamilyCard(
                fields = listOf(
                    EditProfileField(id = "father_name", label = "Nama ayah", value = "Budi Santoso", icon = FieldIcon.PERSON),
                    EditProfileField(id = "mother_name", label = "Nama ibu", value = "Ani Lestari", icon = FieldIcon.PERSON),
                    EditProfileField(id = "guardian_name", label = "Nama wali", value = "", icon = FieldIcon.PERSON),
                ),
                onFieldClick = {},
                guardianToggle = GuardianToggle(enabled = true, onToggle = {})
            )
        }
    }
}
