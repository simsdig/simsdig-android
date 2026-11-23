package com.android.feature.letter.ui.disposition.dispose

import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.android.feature.letter.ui.disposition.components.SelectedRecipient

const val DISPOSITION_NOTE_MAX = 1000

object DisposeField {
    const val RECIPIENT = "recipient"
    const val INSTRUCTION = "instruction"
    const val NOTE = "note"
    const val DEADLINE = "deadline"
}

val SELECTABLE_NATURES = listOf(Nature.ORDINARY, Nature.URGENT, Nature.VERY_URGENT)

data class DispositionDisposeUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val letter: IncomingLetter? = null,
    val defaultDeadlines: Map<Nature, String> = emptyMap(),
    val nature: Nature = Nature.ORDINARY,
    val recipient: SelectedRecipient? = null,
    val instruction: Instruction? = null,
    val note: String = "",
    /** ISO date (yyyy-MM-dd) or empty. */
    val deadline: String = "",
    /** Once the user picks a date themselves, a nature change stops overwriting it. */
    val deadlineEdited: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
) {
    val noteLeft: Int get() = DISPOSITION_NOTE_MAX - note.length

    val canSubmit: Boolean get() = !isSubmitting && !isLoading && loadError == null
}

sealed interface DispositionDisposeEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionDisposeEffect
    data object NavigateBack : DispositionDisposeEffect
    data object Done : DispositionDisposeEffect
}
