package com.android.feature.letter.ui.disposition.forward

import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.ui.disposition.components.SelectedRecipient

const val FORWARD_NOTE_MAX = 1000

object ForwardField {
    const val RECIPIENT = "recipient"
    const val INSTRUCTION = "instruction"
    const val NOTE = "note"
}

data class DispositionForwardUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val dispositionId: String? = null,
    val holderId: String? = null,
    val subject: String = "",
    /** ISO date; shown read-only, because only the principal sets a deadline. */
    val deadline: String? = null,
    val recipient: SelectedRecipient? = null,
    val instruction: Instruction? = null,
    val note: String = "",
    val errors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
) {
    val canSubmit: Boolean get() = !isSubmitting && !isLoading && loadError == null && dispositionId != null
}

sealed interface DispositionForwardEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionForwardEffect
    data object NavigateBack : DispositionForwardEffect
    data object Done : DispositionForwardEffect
}
