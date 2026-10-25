package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.LetterType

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
