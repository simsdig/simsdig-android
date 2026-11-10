package com.android.feature.letter.ui

import com.android.feature.letter.domain.model.LetterType
import com.android.feature.letter.domain.model.ListRecipients
import com.android.feature.letter.ui.components.DropdownOption
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal const val RECIPIENT_SEARCH_DEBOUNCE_MS = 300L

/** What the "Nama dalam Surat" picker asks the server for: the typed text and the letter type. */
internal data class RecipientQuery(val search: String, val letterType: LetterType?)

/**
 * The picker searches on the server, as the web does (SG-457): a school can hold more users than
 * one page, so filtering a downloaded list on the phone loses everyone past it.
 *
 * Typing is debounced; an empty box is not, so opening the picker or clearing it answers at once.
 */
@OptIn(FlowPreview::class)
internal fun recipientQueries(
    search: Flow<String>,
    letterType: Flow<LetterType?>
): Flow<RecipientQuery> =
    combine(
        search.map { it.trim() }.debounce { if (it.isEmpty()) 0L else RECIPIENT_SEARCH_DEBOUNCE_MS },
        letterType
    ) { text, type -> RecipientQuery(text, type) }
        .distinctUntilChanged()

/** Candidates the picker can show: named, with an id, and never the applicant (CR-741). */
internal fun List<ListRecipients>.toRecipientOptions(applicantId: String?): List<DropdownOption<String>> =
    mapNotNull { recipient ->
        val id = recipient.id ?: return@mapNotNull null
        val name = recipient.name ?: return@mapNotNull null
        DropdownOption(id, name)
    }.filter { it.value != applicantId }
