package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.LetterType

/**
 * Immutable holder of the public callbacks the stateless [LetterCreateContent] invokes. Keeping the
 * (action-heavy) create form's lambdas in one previewable data class — instead of threading many
 * parameters — is the blueprint-recommended pattern for form screens (mirrors achievement's
 * `AchievementCreateActions`). Each member maps 1:1 to a public function on [LetterCreateViewModel].
 *
 * The file picker launcher lives in the stateful [LetterCreateScreen], so the pick trigger
 * ([LetterCreateContent]'s `onPickAttachment`) is supplied to the content separately.
 */
data class LetterCreateActions(
    val onUpdateLetterType: (LetterType) -> Unit,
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
