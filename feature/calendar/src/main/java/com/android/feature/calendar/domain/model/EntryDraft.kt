package com.android.feature.calendar.domain.model

import java.time.LocalDate

/** An entry as the form holds it, before it is saved. */
data class EntryDraft(
    val kind: EntryKind,
    val title: String,
    /** Blank means none. */
    val description: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    /** Semua. Ignored on a Kegiatan. */
    val allGroups: Boolean,
    /** The targeted groups when not [allGroups]. Ignored on a Kegiatan. */
    val groupIds: Set<String>,
) {
    val hasTarget: Boolean get() = allGroups || groupIds.isNotEmpty()

    /**
     * What a PATCH has to send to turn [original] into this draft: only the fields that differ,
     * since the server merges the request over what it stores. A cleared description travels as an
     * empty string — a null would not reach the server at all.
     */
    fun changesFrom(original: CalendarEntry): EntryChanges {
        val kindChanged = kind != original.kind
        val originalTarget = original.target
        val targetChanged = kind == EntryKind.HOLIDAY && (
            kindChanged ||
                originalTarget == null ||
                allGroups != originalTarget.allGroups ||
                (!allGroups && groupIds != originalTarget.groups.map { it.id }.toSet())
            )
        return EntryChanges(
            kind = kind.takeIf { kindChanged },
            title = title.trim().takeIf { it != original.title },
            description = description.trim().takeIf { it != original.description.orEmpty() },
            startDate = startDate.takeIf { it != original.startDate },
            endDate = endDate.takeIf { it != original.endDate },
            target = if (targetChanged) TargetChange(allGroups, if (allGroups) emptySet() else groupIds) else null,
        )
    }
}

data class TargetChange(val allGroups: Boolean, val groupIds: Set<String>)

/** The fields of a PATCH. A null field is left as stored. */
data class EntryChanges(
    val kind: EntryKind? = null,
    val title: String? = null,
    val description: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val target: TargetChange? = null,
) {
    val isEmpty: Boolean
        get() = kind == null && title == null && description == null &&
            startDate == null && endDate == null && target == null

    /**
     * Whether the change can move anybody's holiday. A title or description edit cannot, which is
     * why the server moves nobody for it (rule 25) and the app asks no preview first.
     */
    val movesDates: Boolean
        get() = kind != null || startDate != null || endDate != null || target != null
}

/** The save a preview is asked about. */
sealed interface ImpactAction {
    data class Create(val draft: EntryDraft) : ImpactAction
    data class Update(val entryId: String, val changes: EntryChanges) : ImpactAction
    data class Delete(val entryId: String) : ImpactAction
}

/** How a write ended when it did not fail. */
sealed interface WriteOutcome {
    /** Saved. [entry] is the stored entry, null after a delete. */
    data class Done(val entry: CalendarEntry?) : WriteOutcome

    /**
     * Refused until confirmed (`409 E-420010`): the change reaches today or a past date and moves
     * somebody's attendance. Happens when attendance changed between the preview and the save.
     */
    data class NeedsConfirmation(val impact: CalendarImpact) : WriteOutcome
}
