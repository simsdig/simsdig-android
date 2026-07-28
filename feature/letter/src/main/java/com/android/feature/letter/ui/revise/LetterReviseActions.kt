package com.android.feature.letter.ui.revise

/**
 * Immutable holder of the public callbacks the stateless [LetterReviseContent] invokes. Same
 * form-screen pattern as [com.android.feature.letter.ui.create.LetterCreateActions]; each member
 * maps 1:1 to a public function on [LetterReviseViewModel]. The file picker launcher lives in the
 * stateful [LetterReviseScreen], so its trigger is supplied to the content separately.
 */
data class LetterReviseActions(
    val onUpdateTitle: (String) -> Unit,
    val onUpdateDescription: (String) -> Unit,
    val onUpdateCcList: (List<String>) -> Unit,
    val onUpdateIsPrinted: (Boolean) -> Unit,
    val onSelectStartDate: (String) -> Unit,
    val onSelectEndDate: (String) -> Unit,
    val onSelectStartTime: (String) -> Unit,
    val onSelectEndTime: (String) -> Unit,
    val onRemoveAttachment: (Int) -> Unit,
    val onSubmit: () -> Unit,
    val onNavigateBack: () -> Unit,
)
