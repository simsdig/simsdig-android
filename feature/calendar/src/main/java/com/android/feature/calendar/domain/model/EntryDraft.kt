package com.android.feature.calendar.domain.model

import java.time.LocalDate

data class EntryDraft(
    val kind: EntryKind,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val allGroups: Boolean,
    val groupIds: Set<String>,
) {
    val hasTarget: Boolean get() = allGroups || groupIds.isNotEmpty()

    /**
     * Only the changed fields: the server merges the request over what it stores and decides from them
     * whether anybody's holiday moves.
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
            startDate = startDate.takeIf { it != original.startDate },
            endDate = endDate.takeIf { it != original.endDate },
            target = if (targetChanged) TargetChange(allGroups, if (allGroups) emptySet() else groupIds) else null,
        )
    }
}

data class TargetChange(val allGroups: Boolean, val groupIds: Set<String>)

data class EntryChanges(
    val kind: EntryKind? = null,
    val title: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val target: TargetChange? = null,
) {
    val isEmpty: Boolean
        get() = kind == null && title == null && startDate == null && endDate == null && target == null

    val movesDates: Boolean
        get() = kind != null || startDate != null || endDate != null || target != null
}

sealed interface ImpactAction {
    data class Create(val draft: EntryDraft) : ImpactAction
    data class Update(val entryId: String, val changes: EntryChanges) : ImpactAction
    data class Delete(val entryId: String) : ImpactAction
}

sealed interface WriteOutcome {
    data class Done(val entry: CalendarEntry?) : WriteOutcome

    data class NeedsConfirmation(val impact: CalendarImpact) : WriteOutcome
}
