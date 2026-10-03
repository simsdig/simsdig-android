package com.android.feature.calendar.data.mapper

import com.android.feature.calendar.data.remote.dto.CalendarEntryDto
import com.android.feature.calendar.data.remote.dto.CalendarImpactDto
import com.android.feature.calendar.data.remote.dto.CalendarTargetDto
import com.android.feature.calendar.data.remote.dto.CalendarTargetRequest
import com.android.feature.calendar.data.remote.dto.CreateEntryRequest
import com.android.feature.calendar.data.remote.dto.ImpactRequest
import com.android.feature.calendar.data.remote.dto.TargetGroupDto
import com.android.feature.calendar.data.remote.dto.UpdateEntryRequest
import com.android.feature.calendar.domain.model.AttendanceStatus
import com.android.feature.calendar.domain.model.CalendarEntry
import com.android.feature.calendar.domain.model.CalendarImpact
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryDraft
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.EntryTarget
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.domain.model.StatusCount
import com.android.feature.calendar.domain.model.TargetGroup
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** DTO ↔ domain. Every nullable the server could send is absorbed here; the domain is null-free. */
object CalendarMappers {

    /** Drops what cannot be drawn: no id, no kind, or no readable dates. */
    fun CalendarEntryDto.toDomainOrNull(): CalendarEntry? {
        val entryId = id?.takeIf { it.isNotBlank() } ?: return null
        val entryKind = kind.toKindOrNull() ?: return null
        val start = parseDate(startDate) ?: return null
        val end = parseDate(endDate)?.takeIf { !it.isBefore(start) } ?: start
        return CalendarEntry(
            id = entryId,
            kind = entryKind,
            title = title?.trim().orEmpty(),
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            startDate = start,
            endDate = end,
            target = if (entryKind == EntryKind.HOLIDAY) target.toDomain() else null,
            hasStarted = entryKind == EntryKind.HOLIDAY && hasStarted == true,
        )
    }

    fun List<CalendarEntryDto>?.toDomainList(): List<CalendarEntry> = orEmpty().mapNotNull { it.toDomainOrNull() }

    fun List<TargetGroupDto>?.toGroups(): List<TargetGroup> = orEmpty().mapNotNull { it.toDomainOrNull() }

    fun CalendarImpactDto.toDomain(): CalendarImpact = CalendarImpact(
        touchesPastOrToday = touchesPastOrToday == true,
        liftsStartedHoliday = liftsStartedHoliday == true,
        startsToday = startsToday == true,
        held = held?.byStatus.toCounts(),
        released = released?.byStatus.toCounts(),
        requiresConfirmation = requiresConfirmation == true,
    )

    /** Non-zero counts in [AttendanceStatus] order; a status this build does not know is skipped. */
    private fun Map<String, Int?>?.toCounts(): List<StatusCount> {
        val byStatus = orEmpty().entries.mapNotNull { (raw, count) ->
            AttendanceStatus.from(raw)?.let { it to (count ?: 0) }
        }.toMap()
        return AttendanceStatus.entries.mapNotNull { status ->
            byStatus[status]?.takeIf { it > 0 }?.let { StatusCount(status, it) }
        }
    }

    fun EntryDraft.toCreateRequest(confirm: Boolean? = null): CreateEntryRequest = CreateEntryRequest(
        kind = kind.name,
        title = title.trim(),
        description = description.trim().takeIf { it.isNotEmpty() },
        startDate = startDate.format(ISO_DATE),
        endDate = endDate.format(ISO_DATE),
        target = if (kind == EntryKind.HOLIDAY) {
            CalendarTargetRequest(allGroups = allGroups, groupIds = if (allGroups) emptyList() else groupIds.sorted())
        } else {
            null
        },
        confirm = confirm,
    )

    fun EntryChanges.toUpdateRequest(confirm: Boolean? = null): UpdateEntryRequest = UpdateEntryRequest(
        kind = kind?.name,
        title = title,
        description = description,
        startDate = startDate?.format(ISO_DATE),
        endDate = endDate?.format(ISO_DATE),
        target = target?.let { CalendarTargetRequest(allGroups = it.allGroups, groupIds = it.groupIds.sorted()) },
        confirm = confirm,
    )

    fun ImpactAction.toRequest(): ImpactRequest = when (this) {
        is ImpactAction.Create -> ImpactRequest(action = "CREATE", entry = draft.toCreateRequest())
        is ImpactAction.Update -> ImpactRequest(action = "UPDATE", id = entryId, changes = changes.toUpdateRequest())
        is ImpactAction.Delete -> ImpactRequest(action = "DELETE", id = entryId)
    }

    fun LocalDate.toApiDate(): String = format(ISO_DATE)

    /**
     * Read as sent. A Libur always names its target, so an empty one (no Semua, no group) is left
     * empty rather than guessed as Semua; the screens show it as having no target.
     */
    private fun CalendarTargetDto?.toDomain(): EntryTarget {
        val all = this?.allGroups == true
        val groups = if (all) emptyList() else this?.groups.orEmpty().mapNotNull { it?.toDomainOrNull() }
        return EntryTarget(allGroups = all, groups = groups)
    }

    private fun TargetGroupDto.toDomainOrNull(): TargetGroup? {
        val groupId = id?.takeIf { it.isNotBlank() } ?: return null
        return TargetGroup(id = groupId, name = name?.trim()?.takeIf { it.isNotEmpty() } ?: groupId)
    }

    private fun String?.toKindOrNull(): EntryKind? = EntryKind.entries.find { it.name.equals(this?.trim(), ignoreCase = true) }

    /** `yyyy-MM-dd`; a full instant is read by its date part, which is the school-zone date. */
    private fun parseDate(raw: String?): LocalDate? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < ISO_DATE_LENGTH) return null
        return runCatching { LocalDate.parse(trimmed.substring(0, ISO_DATE_LENGTH)) }.getOrNull()
    }

    private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private const val ISO_DATE_LENGTH = 10
}
