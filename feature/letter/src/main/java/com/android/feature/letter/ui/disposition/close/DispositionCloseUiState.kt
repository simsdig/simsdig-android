package com.android.feature.letter.ui.disposition.close

import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionResult
import com.android.feature.letter.domain.model.disposition.IncomingLetter
import com.android.feature.letter.domain.model.disposition.Person

const val POINTS_MAX = 2000
const val CLOSE_NOTE_MAX = 1000
const val MAX_PROOFS = 10
const val MAX_ASSIGNEES = 50

object CloseField {
    const val POINTS = "points"
    const val ASSIGNEES = "assigneeIds"
    const val NOTE = "note"
    const val DECISION = "decision"
    const val PROOFS = "proofs"
}

enum class ProofStatus { UPLOADING, DONE }

data class ProofFile(
    val id: Int,
    val name: String,
    val type: DispositionFileType,
    val status: ProofStatus,
    val key: String? = null,
)

private val ALL_RESULTS = listOf(
    DispositionResult.REPLIED,
    DispositionResult.ASSIGNED,
    DispositionResult.EXECUTED,
    DispositionResult.ARCHIVED,
)

data class DispositionCloseUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val dispositionId: String? = null,
    val letter: IncomingLetter? = null,
    val result: DispositionResult = DispositionResult.REPLIED,
    val points: String = "",
    val decision: Decision? = null,
    val assignees: List<Person> = emptyList(),
    val note: String = "",
    val proofs: List<ProofFile> = emptyList(),
    val errors: Map<String, String> = emptyMap(),
    val isSubmitting: Boolean = false,
) {
    /** A data request can only be answered, so it offers Dibalas alone. */
    val resultOptions: List<DispositionResult>
        get() = if (letter?.isDataRequest == true) listOf(DispositionResult.REPLIED) else ALL_RESULTS

    val needsDecision: Boolean get() = result == DispositionResult.REPLIED && letter?.needsDecision == true

    val decisionOptions: List<Pair<Decision, String>>
        get() = listOf(
            Decision.GRANTED to if (letter?.isDataRequest == true) "Dilayani" else "Diizinkan",
            Decision.DECLINED to "Ditolak",
        )

    val takesPoints: Boolean get() = result == DispositionResult.REPLIED || result == DispositionResult.ASSIGNED
    val takesAssignees: Boolean get() = result == DispositionResult.ASSIGNED
    val takesProofs: Boolean get() = result == DispositionResult.EXECUTED

    val submitLabel: String
        get() = when (result) {
            DispositionResult.REPLIED, DispositionResult.ASSIGNED -> "Kirim ke TU untuk dibuatkan balasan"
            DispositionResult.ARCHIVED -> "Sudah diketahui"
            else -> "Tutup Disposisi"
        }

    val isUploading: Boolean get() = proofs.any { it.status == ProofStatus.UPLOADING }
    val remainingProofSlots: Int get() = (MAX_PROOFS - proofs.size).coerceAtLeast(0)

    val canSubmit: Boolean get() = !isSubmitting && !isLoading && loadError == null && dispositionId != null

    fun validate(): Map<String, String> = buildMap {
        when (result) {
            DispositionResult.REPLIED, DispositionResult.ASSIGNED -> {
                if (points.isBlank()) put(CloseField.POINTS, "Poin jawaban wajib diisi")
                else if (points.length > POINTS_MAX) put(CloseField.POINTS, "Maksimal $POINTS_MAX karakter")
                if (needsDecision && decision == null) put(CloseField.DECISION, "Pilih keputusan")
                if (takesAssignees && assignees.isEmpty()) put(CloseField.ASSIGNEES, "Pilih minimal satu petugas")
                if (takesAssignees && assignees.size > MAX_ASSIGNEES) put(CloseField.ASSIGNEES, "Maksimal $MAX_ASSIGNEES petugas")
            }
            DispositionResult.EXECUTED -> {
                if (note.isBlank()) put(CloseField.NOTE, "Catatan pelaksanaan wajib diisi")
                else if (note.length > CLOSE_NOTE_MAX) put(CloseField.NOTE, "Maksimal $CLOSE_NOTE_MAX karakter")
                if (isUploading) put(CloseField.PROOFS, "Tunggu sampai unggahan selesai")
            }
            DispositionResult.ARCHIVED ->
                if (note.length > CLOSE_NOTE_MAX) put(CloseField.NOTE, "Maksimal $CLOSE_NOTE_MAX karakter")
            DispositionResult.UNKNOWN -> Unit
        }
    }

    /** Valid input only. `draftByHolder` is always sent as false (the server default, made explicit) because Android never offers "buat draf sendiri". */
    fun toPayload(): CloseDisposition? = when (result) {
        DispositionResult.REPLIED -> CloseDisposition.Replied(points.trim(), decision.takeIf { needsDecision })
        DispositionResult.ASSIGNED -> CloseDisposition.Assigned(points.trim(), assignees.map { it.id })
        DispositionResult.EXECUTED -> CloseDisposition.Executed(
            note = note.trim(),
            proofs = proofs.mapNotNull { proof -> proof.key?.let { DispositionFile(proof.type, it) } },
        )
        DispositionResult.ARCHIVED -> CloseDisposition.Archived(note.trim().ifEmpty { null })
        DispositionResult.UNKNOWN -> null
    }
}

sealed interface DispositionCloseEffect {
    data class ShowToast(val message: String, val isError: Boolean = true) : DispositionCloseEffect
    data object NavigateBack : DispositionCloseEffect
    data object Done : DispositionCloseEffect
}
