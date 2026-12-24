package com.android.core.common.user.editor

/** The codes a multi-select column holds, stored in [EditProfileField.value] separated by commas. */
private fun codesIn(value: String): Set<String> = value.split(",").filter { it.isNotBlank() }.toSet()

/**
 * The rows of a multi-select while [editing] is the value on screen. A stored code without a name here gets a row too,
 * on top and under the code itself, or it could not be seen or taken off. Its row stays after it is unticked.
 */
fun EditProfileField.multiSelectRows(editing: String): List<ProfileOption> {
    val known = options.mapIndexed { index, label -> ProfileOption(optionValues.getOrElse(index) { label }, label) }
    val unknown = codesIn(value) + codesIn(editing) - known.map { it.value }.toSet()
    return unknown.map { ProfileOption(it, it) } + known
}

fun multiSelectHas(value: String, code: String): Boolean = code in codesIn(value)

fun multiSelectToggled(value: String, code: String): String {
    val codes = codesIn(value)
    return (if (code in codes) codes - code else codes + code).joinToString(",")
}

/** Every stored need by name, and by its code when it has none here. */
fun EditProfileField.multiSelectText(): String =
    ProfileOptions.labelsFor(multiSelectRows(value), codesIn(value).toList()) ?: value
