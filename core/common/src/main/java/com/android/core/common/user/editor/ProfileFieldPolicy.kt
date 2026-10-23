package com.android.core.common.user.editor

data class ProfileFieldPolicy(
    val identityNumbersEditable: Boolean,
    val accountFieldsEditable: Boolean,
    val enrollmentFieldsEditable: Boolean,
    val schoolRecordFieldsVisible: Boolean = false,
    val welfareFieldsVisible: Boolean = false,
    val welfareFieldsEditable: Boolean = false,
    val rules: ProfileFieldRules = ProfileFieldRules.SelfService,
) {
    companion object {
        val SelfService = ProfileFieldPolicy(
            identityNumbersEditable = false,
            accountFieldsEditable = false,
            enrollmentFieldsEditable = false,
        )

        fun admin(canManageAll: Boolean) = ProfileFieldPolicy(
            identityNumbersEditable = true,
            accountFieldsEditable = true,
            enrollmentFieldsEditable = true,
            schoolRecordFieldsVisible = true,
            welfareFieldsVisible = true,
            welfareFieldsEditable = canManageAll,
            rules = ProfileFieldRules.Server,
        )
    }
}
