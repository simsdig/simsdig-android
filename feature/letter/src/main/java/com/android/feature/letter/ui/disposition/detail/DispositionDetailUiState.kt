package com.android.feature.letter.ui.disposition.detail

import com.android.feature.letter.domain.model.disposition.DispositionCan
import com.android.feature.letter.domain.model.disposition.Disposition
import com.android.feature.letter.domain.model.disposition.DispositionEvent
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.DispositionStatus
import com.android.feature.letter.domain.model.StatusChip
import com.android.feature.letter.domain.model.disposition.dispositionChip
import com.android.feature.letter.domain.model.disposition.DispositionView
import com.android.feature.letter.domain.model.disposition.IncomingLetter

const val COMMENT_MAX_LENGTH = 1000

data class DispositionDetailUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val letter: IncomingLetter? = null,
    val view: DispositionView? = null,
    val commentText: String = "",
    val isSendingComment: Boolean = false,
    /** Set once a child screen or a comment changed something, so going back tells the inbox to reload. */
    val changed: Boolean = false,
) {
    val disposition: Disposition? get() = view?.disposition

    val can: DispositionCan? get() = view?.can

    val chip: StatusChip? get() = disposition?.let { dispositionChip(it) }

    val showNotDisposed: Boolean get() = view != null && disposition == null && can?.dispose != true

    val canDispose: Boolean get() = can?.dispose == true && disposition == null
    val canForward: Boolean get() = can?.forward == true && disposition != null
    val canClose: Boolean get() = can?.close == true && disposition != null
    val canComment: Boolean get() = can?.comment == true && disposition != null

    val hasActions: Boolean get() = canDispose || canForward || canClose

    val canSendComment: Boolean
        get() = commentText.isNotBlank() && commentText.length <= COMMENT_MAX_LENGTH && !isSendingComment

    /** The server sends newest first; the screen reads like a story, oldest first. */
    val history: List<DispositionEvent> get() = disposition?.events.orEmpty().sortedBy { it.createdAt }

    val replyLetterLine: String?
        get() {
            val d = disposition ?: return null
            val reply = d.replyLetter ?: return null
            if (d.status != DispositionStatus.AWAITING_REPLY) return null
            val kind = if (d.result == DispositionResult.ASSIGNED) "tugas" else "balasan"
            return "Surat $kind: ${reply.status.label}"
        }
}

sealed interface DispositionDetailEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionDetailEffect
    data object NavigateBack : DispositionDetailEffect
    data object NavigateToDispose : DispositionDetailEffect
    data object NavigateToForward : DispositionDetailEffect
    data object NavigateToClose : DispositionDetailEffect
}
