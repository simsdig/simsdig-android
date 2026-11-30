package com.android.feature.letter.ui.create

import com.android.feature.letter.domain.model.request.RequestCategory
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.ui.components.DropdownOption
import com.android.feature.letter.ui.request.form.FormApplicant
import com.android.feature.letter.ui.request.form.FormHost
import com.android.feature.letter.ui.request.form.RequestFormState

enum class CreateStep { PICKER, FORM }

/** The types of one category, under its heading. */
data class TypeGroup(val category: RequestCategory, val heading: String, val types: List<RequestType>)

data class LetterCreateUiState(
    val step: CreateStep = CreateStep.PICKER,
    val isLoadingTypes: Boolean = true,
    val typesError: String? = null,
    val types: List<RequestType> = emptyList(),
    override val form: RequestFormState = RequestFormState(),
    override val errors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val submitSuccess: Boolean = false,
    val studentOptions: List<DropdownOption<String>> = emptyList(),
    val isSearchingRecipients: Boolean = false,
    val applicant: FormApplicant? = null,
) : FormHost<LetterCreateUiState> {

    override fun withForm(form: RequestFormState, errors: Map<String, String>): LetterCreateUiState =
        copy(form = form, errors = errors)

    /** Murid, Alumni and GTK in that order, then anything else; empty groups are left out. */
    val groups: List<TypeGroup>
        get() = CATEGORY_ORDER.mapNotNull { (category, heading) ->
            types.filter { it.category == category }.takeIf { it.isNotEmpty() }?.let { TypeGroup(category, heading, it) }
        }

    val isTypesEmpty: Boolean get() = !isLoadingTypes && typesError == null && types.isEmpty()

    private companion object {
        val CATEGORY_ORDER = listOf(
            RequestCategory.STUDENT to "Murid",
            RequestCategory.ALUMNI to "Alumni",
            RequestCategory.STAFF to "GTK",
            RequestCategory.OTHER to "Lainnya",
        )
    }
}

sealed interface LetterCreateEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : LetterCreateEffect
    data object NavigateBack : LetterCreateEffect
}
