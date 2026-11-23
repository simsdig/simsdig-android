package com.android.feature.letter.ui.revise

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.request.RevisionItem
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.request.form.FormApplicant
import com.android.feature.letter.ui.request.form.FormHost
import com.android.feature.letter.ui.request.form.RequestFormState

data class LetterReviseUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    /** Why the letter could not be read; the form is not shown then. */
    val error: String? = null,
    val submitSuccess: Boolean = false,
    override val form: RequestFormState = RequestFormState(),
    override val errors: Map<String, String> = emptyMap(),
    /** What TU wrote when it returned the request: the general note, then one remark per item. */
    val tuNote: String? = null,
    val tuItems: List<RevisionItem> = emptyList(),
    /** The remarks that name a field or a requirement of the form, by the key to show them under. */
    val itemNotes: Map<String, String> = emptyMap(),
    val studentOptions: List<DropdownOption<String>> = emptyList(),
    val isSearchingRecipients: Boolean = false,
    val applicant: FormApplicant? = null,
    /** Who the picker may offer: the type's kind, or the older letter's own kind. */
    val recipientLetterType: LetterType? = null,
) : FormHost<LetterReviseUiState> {

    override fun withForm(form: RequestFormState, errors: Map<String, String>): LetterReviseUiState =
        copy(form = form, errors = errors)

    val hasTuNotes: Boolean get() = !tuNote.isNullOrBlank() || tuItems.isNotEmpty()
}

sealed interface LetterReviseEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterReviseEffect
    data object NavigateBack : LetterReviseEffect
}
