package com.android.feature.calendar

import com.android.core.common.Resource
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
import com.android.feature.calendar.domain.model.WriteOutcome
import com.android.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** "Today" in every test: 16 December 2026, as the Figma frames draw it. */
val TODAY: LocalDate = LocalDate.of(2026, 12, 16)

val FIXED_CLOCK: Clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.of("Asia/Makassar")).toInstant(), ZoneId.of("Asia/Makassar"))

val SISWA = TargetGroup("g-siswa", "Siswa")
val GURU = TargetGroup("g-guru", "Guru")

fun entry(
    id: String = "e-1",
    kind: EntryKind = EntryKind.HOLIDAY,
    title: String = "Libur",
    start: LocalDate = TODAY,
    end: LocalDate = start,
    target: EntryTarget? = if (kind == EntryKind.HOLIDAY) EntryTarget(allGroups = true, groups = emptyList()) else null,
    hasStarted: Boolean = false,
) = CalendarEntry(id, kind, title, start, end, target, hasStarted)

fun draft(
    kind: EntryKind = EntryKind.HOLIDAY,
    title: String = "Libur",
    start: LocalDate = TODAY,
    end: LocalDate = start,
    allGroups: Boolean = true,
    groupIds: Set<String> = emptySet(),
) = EntryDraft(kind, title, start, end, allGroups, groupIds)

fun impact(
    held: List<StatusCount> = emptyList(),
    released: List<StatusCount> = emptyList(),
    startsToday: Boolean = false,
    liftsStartedHoliday: Boolean = false,
    requiresConfirmation: Boolean = held.isNotEmpty() || released.isNotEmpty() || startsToday,
) = CalendarImpact(
    touchesPastOrToday = held.isNotEmpty() || released.isNotEmpty() || startsToday,
    liftsStartedHoliday = liftsStartedHoliday,
    startsToday = startsToday,
    held = held,
    released = released,
    requiresConfirmation = requiresConfirmation,
)

fun present(count: Int) = StatusCount(AttendanceStatus.PRESENT, count)

/** Collects [flow] for the rest of the test, eagerly, so a `trySend` is seen at once. */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

/** A repository whose answers each test sets, recording every call it is asked. */
class FakeCalendarRepository : CalendarRepository {
    var entries: (LocalDate, LocalDate) -> Resource<List<CalendarEntry>> = { _, _ -> Resource.Success(emptyList()) }

    /** Holds a month's answer until completed, to let a test page away while it is out. */
    val entriesGates = mutableMapOf<LocalDate, CompletableDeferred<Unit>>()
    var entry: (String) -> Resource<CalendarEntry> = { Resource.Error("not set") }
    var groups: Resource<List<TargetGroup>> = Resource.Success(listOf(SISWA, GURU))
    var impactAnswer: (ImpactAction) -> Resource<CalendarImpact> = { Resource.Success(impact()) }
    var writeAnswer: Resource<WriteOutcome> = Resource.Success(WriteOutcome.Done(null))

    val entryReads = mutableListOf<Pair<LocalDate, LocalDate>>()
    val forcedReads = mutableListOf<Boolean>()
    val previews = mutableListOf<ImpactAction>()
    val creates = mutableListOf<Pair<EntryDraft, Boolean>>()
    val updates = mutableListOf<Triple<String, EntryChanges, Boolean>>()
    val deletes = mutableListOf<Pair<String, Boolean>>()

    override fun getEntries(from: LocalDate, to: LocalDate, forceRefresh: Boolean): Flow<Resource<List<CalendarEntry>>> = flow {
        entryReads += from to to
        forcedReads += forceRefresh
        emit(Resource.Loading())
        entriesGates[from]?.await()
        emit(entries(from, to))
    }

    override fun getEntry(entryId: String) = answer { entry(entryId) }

    override fun getTargetGroups() = answer { groups }

    override fun previewImpact(action: ImpactAction) = answer {
        previews += action
        impactAnswer(action)
    }

    override fun createEntry(draft: EntryDraft, confirm: Boolean) = answer {
        creates += draft to confirm
        writeAnswer
    }

    override fun updateEntry(entryId: String, changes: EntryChanges, confirm: Boolean) = answer {
        updates += Triple(entryId, changes, confirm)
        writeAnswer
    }

    override fun deleteEntry(entryId: String, confirm: Boolean) = answer {
        deletes += entryId to confirm
        writeAnswer
    }

    private fun <T> answer(block: () -> Resource<T>): Flow<Resource<T>> = flow {
        emit(Resource.Loading())
        emit(block())
    }
}
