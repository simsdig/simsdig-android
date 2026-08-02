package com.android.core.designsystem.components.userfield

import androidx.annotation.DrawableRes
import androidx.compose.ui.text.input.KeyboardType
import com.android.core.designsystem.R
import com.android.core.common.user.editor.FieldIcon
import com.android.core.common.user.editor.FieldKeyboard

/**
 * The platform half of the profile-field model.
 *
 * `:core:common` describes a field's icon and keyboard semantically ([FieldIcon], [FieldKeyboard])
 * so the field list stays Compose-free and unit-testable; this is where those choices become a
 * drawable and a `KeyboardType`.
 */

@DrawableRes
fun FieldIcon.drawableRes(): Int = when (this) {
    FieldIcon.PERSON -> R.drawable.ic_person_24
    FieldIcon.EMAIL -> R.drawable.ic_email_24
    FieldIcon.BADGE -> R.drawable.ic_badge_24
    FieldIcon.CARD -> R.drawable.ic_card_24
    FieldIcon.CALENDAR -> R.drawable.ic_calendar_24
    FieldIcon.SCHOOL -> R.drawable.ic_school_24
    FieldIcon.CHURCH -> R.drawable.ic_church_24
    FieldIcon.MOSQUE -> R.drawable.ic_mosque
    FieldIcon.PHONE -> R.drawable.ic_phone_24
    FieldIcon.HOME -> R.drawable.ic_home_24
    FieldIcon.LOCATION -> R.drawable.ic_location_24
    FieldIcon.MONEY -> R.drawable.ic_money_24
    FieldIcon.WORK -> R.drawable.ic_work_24
    FieldIcon.FAMILY -> R.drawable.ic_family_24
    FieldIcon.SPORTS -> R.drawable.ic_sports_24
    FieldIcon.STAR -> R.drawable.ic_star_24
    FieldIcon.DESCRIPTION -> R.drawable.ic_description_24
    FieldIcon.DIRECTIONS -> R.drawable.ic_directions_24
    FieldIcon.DISTANCE -> R.drawable.ic_distance_24
    FieldIcon.TIME -> R.drawable.ic_time_24
    FieldIcon.VERIFIED -> R.drawable.ic_verified_24
    FieldIcon.HEIGHT -> R.drawable.ic_height_24
    FieldIcon.WEIGHT -> R.drawable.ic_weight_24
    FieldIcon.FAVORITE -> R.drawable.ic_favorite_24
    FieldIcon.GENDER -> R.drawable.ic_gender
}

fun FieldKeyboard.toKeyboardType(): KeyboardType = when (this) {
    FieldKeyboard.TEXT -> KeyboardType.Text
    FieldKeyboard.EMAIL -> KeyboardType.Email
    FieldKeyboard.NUMBER -> KeyboardType.Number
    FieldKeyboard.PHONE -> KeyboardType.Phone
}
