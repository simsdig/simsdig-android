package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.attendanceConfig
import com.android.coreapp.attendanceSlot
import com.android.coreapp.calendarEntry
import com.android.coreapp.homeTest
import com.android.coreapp.pendingPunch
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.scheduleEntry
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
import com.android.coreapp.ui.screen.home.components.TodayAction
import com.android.coreapp.ui.screen.home.components.todayAction
import com.android.feature.attendance.domain.model.AttendanceHoliday
import com.android.feature.attendance.domain.model.HolidayKind
import com.android.feature.calendar.domain.model.EntryKind
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Beranda's agenda reads and the offline queue the Presensi card follows (SG-206).
 *
 * The agenda has two reads — today's lessons and today's Kegiatan — that run side by side, and a
 * third input, today's holiday, that rides on the attendance config. A failed read keeps what it had
 * only when that is the same day's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeAgendaTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = HomeViewModelHarness()

    /** Senin 17 Agustus 2026. Core numbers Senin 1, as ISO does. */
    private val senin: LocalDate = LocalDate.of(2026, 8, 17)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        resetProcessWideState()
        unmockkAll()
    }

    private fun pinToday(date: LocalDate) {
        mockkStatic(LocalDate::class)
        every { LocalDate.now() } returns date
        // Beranda asks for the school zone's day once the config names it.
        every { LocalDate.now(any<ZoneId>()) } returns date
    }

    // ---- The two reads ----------------------------------------------------------------------

    @Test
    fun `the calendar is asked for today's month and only today's Kegiatan are kept`() = harness.homeTest {
        pinToday(senin)
        harness.calendarAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        calendarEntry(id = "upacara", title = "Upacara Bendera", startDate = senin),
                        // Another group's Libur: the agenda takes the holiday from the config only.
                        calendarEntry(id = "libur", kind = EntryKind.HOLIDAY, startDate = senin),
                        calendarEntry(id = "besok", startDate = senin.plusDays(1)),
                        calendarEntry(id = "pekan", startDate = senin.minusDays(2), endDate = senin.plusDays(2)),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        assertEquals(listOf(YearMonth.of(2026, 8) to false), harness.calendarCalls)
        assertEquals(listOf("upacara", "pekan"), vm.uiState.value.todayEvents.map { it.id })
        assertFalse(vm.uiState.value.isEventsLoading)
        assertFalse(vm.uiState.value.isEventsFailed)
    }

    @Test
    fun `the two reads run together - Kegiatan land while the lessons are still loading`() = harness.homeTest {
        pinToday(senin)
        val lessonsGate = CompletableDeferred<Unit>()
        harness.scheduleAnswer = {
            flow {
                emit(Resource.Loading())
                lessonsGate.await()
                emit(Resource.Success(listOf(scheduleEntry(dayOfWeek = 1))))
            }
        }
        harness.calendarAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(calendarEntry(startDate = senin))))
        }

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.isScheduleLoading)
        assertEquals(1, vm.uiState.value.todayEvents.size)

        lessonsGate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.todaySchedule.size)
    }

    @Test
    fun `a failed lessons read keeps the Kegiatan on screen`() = harness.homeTest {
        pinToday(senin)
        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        harness.calendarAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(calendarEntry(startDate = senin))))
        }

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.isScheduleFailed)
        assertEquals(1, vm.uiState.value.todayEvents.size)
        assertFalse(vm.uiState.value.isEventsFailed)
    }

    @Test
    fun `a failed calendar read keeps the lessons on screen`() = harness.homeTest {
        pinToday(senin)
        harness.scheduleAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(scheduleEntry(dayOfWeek = 1))))
        }
        harness.calendarAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.isEventsFailed)
        assertEquals(1, vm.uiState.value.todaySchedule.size)
        assertFalse(vm.uiState.value.isScheduleFailed)
    }

    @Test
    fun `pull-to-refresh forces the calendar past its cache too`() = harness.homeTest {
        pinToday(senin)
        val vm = startHome(harness)

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertEquals(listOf(false, true), harness.calendarCalls.map { it.second })
    }

    // ---- Same-day rule ----------------------------------------------------------------------

    @Test
    fun `a failed refresh keeps the same day's lessons and Kegiatan`() = harness.homeTest {
        pinToday(senin)
        harness.scheduleAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(scheduleEntry(dayOfWeek = 1))))
        }
        harness.calendarAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(calendarEntry(startDate = senin))))
        }
        val vm = startHome(harness)

        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
        harness.calendarAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isScheduleFailed)
        assertTrue(state.isEventsFailed)
        assertEquals(1, state.todaySchedule.size)
        assertEquals(1, state.todayEvents.size)
    }

    @Test
    fun `a failed read on a later day drops the previous day's values`() = harness.homeTest {
        pinToday(senin)
        harness.scheduleAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(scheduleEntry(dayOfWeek = 1))))
        }
        harness.calendarAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(calendarEntry(startDate = senin))))
        }
        val vm = startHome(harness)
        assertEquals(1, vm.uiState.value.todaySchedule.size)

        // The next morning, offline: resuming asks again for the new day, and both reads fail.
        every { LocalDate.now() } returns senin.plusDays(1)
        every { LocalDate.now(any<ZoneId>()) } returns senin.plusDays(1)
        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
        harness.calendarAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
        vm.onResume()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.todaySchedule.isEmpty())
        assertTrue(state.todayEvents.isEmpty())
        assertTrue(state.isScheduleFailed)
        assertTrue(state.isEventsFailed)
    }

    @Test
    fun `resuming on the same day does not read the agenda again`() = harness.homeTest {
        pinToday(senin)
        val vm = startHome(harness)

        vm.onResume()
        advanceUntilIdle()

        assertEquals(listOf(false), harness.scheduleCalls)
        assertEquals(1, harness.calendarCalls.size)
    }

    @Test
    fun `the agenda is asked for the school's day, not the phone's`() = harness.homeTest {
        // The phone's zone is still on Senin; the school's (Asia/Jakarta here) is already Selasa.
        mockkStatic(LocalDate::class)
        every { LocalDate.now() } returns senin
        every { LocalDate.now(any<ZoneId>()) } answers {
            if (firstArg<ZoneId>().id == "Asia/Jakarta") senin.plusDays(1) else senin
        }
        harness.attendanceAnswer = {
            flowOf(Resource.Loading(), Resource.Success(attendanceConfig(timeZone = "Asia/Jakarta")))
        }
        harness.scheduleAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        scheduleEntry(id = "senin", dayOfWeek = 1),
                        scheduleEntry(id = "selasa", dayOfWeek = 2),
                    ),
                ),
            )
        }
        harness.calendarAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        calendarEntry(id = "senin", startDate = senin),
                        calendarEntry(id = "selasa", startDate = senin.plusDays(1)),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        // Asked again once the config named the school's zone; the read made for the phone's
        // Senin answers nothing onto Selasa's agenda.
        assertEquals(2, harness.scheduleCalls.size)
        assertEquals(listOf("selasa"), vm.uiState.value.todaySchedule.map { it.id })
        assertEquals(listOf("selasa"), vm.uiState.value.todayEvents.map { it.id })
    }

    // ---- Holiday ----------------------------------------------------------------------------

    @Test
    fun `today's holiday comes from the attendance config`() = harness.homeTest {
        val holiday = AttendanceHoliday("2026-08-17", HolidayKind.NATIONAL_HOLIDAY, "Hari Kemerdekaan RI")
        harness.attendanceAnswer = {
            flowOf(Resource.Loading(), Resource.Success(attendanceConfig(slots = emptyList(), holiday = holiday)))
        }

        val vm = startHome(harness)

        assertEquals(holiday, vm.uiState.value.todayHoliday)
        assertNull(vm.uiState.value.todayAttendance)
    }

    // ---- Offline queue ----------------------------------------------------------------------

    @Test
    fun `a Masuk queued today for the card's slot is followed`() = harness.homeTest {
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.queuedCheckIn)
        assertFalse(vm.uiState.value.queuedCheckOut)
    }

    @Test
    fun `after an offline Masuk with check-out not open the card shows Presensi pulang disabled`() =
        harness.homeTest {
            val vm = startHome(harness)
            // Nothing punched or queued, check-in open: the card offers Masuk.
            assertEquals("Presensi masuk", vm.uiState.value.cardAction().label)

            // Tapped offline on the Presensi screen; the config read cannot know it, and the server
            // still says CHECK_IN (attendanceSlot's state) while check-out has not opened.
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
            vm.onResume()
            advanceUntilIdle()

            assertEquals(
                TodayAction(
                    "Presensi pulang",
                    arrival = false,
                    enabled = false,
                    helper = "Presensi pulang dibuka 14.00 – 17.00",
                ),
                vm.uiState.value.cardAction(),
            )
        }

    @Test
    fun `a queued Pulang reads Selesai on the card`() = harness.homeTest {
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true), pendingPunch(isCheckIn = false))

        val vm = startHome(harness)

        assertEquals(
            TodayAction("Presensi selesai", arrival = null, enabled = false, helper = null),
            vm.uiState.value.cardAction(),
        )
    }

    /** The button the Beranda card draws from this state, as HomeContent passes it in. */
    private fun HomeUiState.cardAction(): TodayAction =
        todayAction(todayAttendance, queuedCheckIn, queuedCheckOut)

    @Test
    fun `a Pulang queued today is followed`() = harness.homeTest {
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true), pendingPunch(isCheckIn = false))

        val vm = startHome(harness)

        assertTrue(vm.uiState.value.queuedCheckIn)
        assertTrue(vm.uiState.value.queuedCheckOut)
    }

    @Test
    fun `a punch queued on another day or for another slot is not this card's`() = harness.homeTest {
        val twoDaysAgo = System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1000L
        harness.queuedPunches = listOf(
            pendingPunch(isCheckIn = true, tappedAtMillis = twoDaysAgo),
            pendingPunch(isCheckIn = false, slotId = "slot-lain"),
        )

        val vm = startHome(harness)

        assertFalse(vm.uiState.value.queuedCheckIn)
        assertFalse(vm.uiState.value.queuedCheckOut)
    }

    @Test
    fun `coming back to Beranda after an offline Masuk reads the queue again`() = harness.homeTest {
        val vm = startHome(harness)
        assertFalse(vm.uiState.value.queuedCheckIn)

        // Tapped offline on the Presensi screen; the config read cannot know it.
        harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
        harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
        vm.onResume()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.queuedCheckIn)
        assertEquals(attendanceSlot().slotId, vm.uiState.value.todayAttendance?.slotId)
    }

    @Test
    fun `a punch leaving the queue keeps the card where it is until a fresh config shows it`() =
        harness.homeTest {
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            val vm = startHome(harness)
            assertTrue(vm.uiState.value.queuedCheckIn)
            assertEquals(1, harness.attendanceCalls.size)

            // The replay sent the Masuk and emptied the queue, inside the 30 s the config is kept.
            val configGate = CompletableDeferred<Unit>()
            harness.queuedPunches = emptyList()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    configGate.await()
                    emit(
                        Resource.Success(
                            attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = "07:05"))),
                        ),
                    )
                }
            }
            vm.onResume()
            advanceUntilIdle()

            // The config is read past its 30 s window, and Masuk is not offered meanwhile.
            assertEquals(2, harness.attendanceCalls.size)
            assertTrue(vm.uiState.value.queuedCheckIn)

            configGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.queuedCheckIn)
            assertEquals("07:05", vm.uiState.value.todayAttendance?.checkInAt)
        }

    @Test
    fun `a punch queued after one left the queue is followed even when the config read fails`() =
        harness.homeTest {
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            val vm = startHome(harness)

            // The Masuk was replayed, then a Pulang was tapped offline.
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = false))
            harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
            vm.onResume()
            advanceUntilIdle()

            assertTrue(vm.uiState.value.queuedCheckIn)
            assertTrue(vm.uiState.value.queuedCheckOut)
        }

    @Test
    fun `a punch replayed while a config read is in flight keeps its flag until a later read shows it`() =
        harness.homeTest {
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            val vm = startHome(harness)
            assertTrue(vm.uiState.value.queuedCheckIn)

            // The server answers this read before it takes the replayed Masuk...
            val staleGate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    staleGate.await()
                    emit(Resource.Success(attendanceConfig()))
                }
            }
            vm.onEvent(HomeEvent.LoadAttendanceStatus)
            advanceUntilIdle()
            assertEquals(2, harness.attendanceCalls.size)

            // ...and the worker empties the queue before that answer lands.
            harness.queuedPunches = emptyList()
            val freshGate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    freshGate.await()
                    emit(
                        Resource.Success(
                            attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = "07:05"))),
                        ),
                    )
                }
            }
            staleGate.complete(Unit)
            advanceUntilIdle()

            // The stale answer does not show the Masuk, so it is not offered again; the config is
            // read once more instead.
            assertNull(vm.uiState.value.todayAttendance?.checkInAt)
            assertTrue(vm.uiState.value.queuedCheckIn)
            assertEquals(3, harness.attendanceCalls.size)

            freshGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.queuedCheckIn)
            assertEquals("07:05", vm.uiState.value.todayAttendance?.checkInAt)
            assertEquals(3, harness.attendanceCalls.size)
        }

    @Test
    fun `a punch rewritten in place is still the same queued punch`() = harness.homeTest {
        val masuk = pendingPunch(isCheckIn = true)
        harness.queuedPunches = listOf(masuk)
        val vm = startHome(harness)
        assertEquals(1, harness.attendanceCalls.size)

        // The app saw the clock move and marked the entry; it has not left the queue.
        harness.queuedPunches = listOf(masuk.copy(isClockChanged = true))
        vm.onResume()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.queuedCheckIn)
        assertEquals(1, harness.attendanceCalls.size)
    }

    @Test
    fun `a resume that forces a config read for a replayed punch reads the config once`() =
        harness.homeTest {
            // A failed read never opens the 30 s window, so every resume reads the config.
            harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("offline")) }
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            val vm = startHome(harness)
            assertEquals(1, harness.attendanceCalls.size)

            harness.queuedPunches = emptyList()
            harness.attendanceAnswer = {
                flowOf(
                    Resource.Loading(),
                    Resource.Success(attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = "07:05")))),
                )
            }
            vm.onResume()
            advanceUntilIdle()

            assertEquals(2, harness.attendanceCalls.size)
            assertFalse(vm.uiState.value.queuedCheckIn)
        }

    @Test
    fun `a cold start whose queue read comes after the replay still does not offer the Masuk again`() =
        harness.homeTest {
            // The config read is sent with the Masuk still queued; the worker replays it before
            // the queue is read on its own, and the server answers that read before taking it.
            var queueReads = 0
            harness.queueAnswer = { if (queueReads++ == 0) listOf(pendingPunch(isCheckIn = true)) else emptyList() }
            val freshGate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                if (harness.attendanceCalls.size == 1) {
                    flowOf(Resource.Loading(), Resource.Success(attendanceConfig()))
                } else {
                    flow {
                        emit(Resource.Loading())
                        freshGate.await()
                        emit(
                            Resource.Success(
                                attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = "07:05"))),
                            ),
                        )
                    }
                }
            }

            val vm = startHome(harness)

            // The flag was never up, yet the stale answer raises it rather than offering Masuk.
            assertNull(vm.uiState.value.todayAttendance?.checkInAt)
            assertTrue(vm.uiState.value.queuedCheckIn)
            assertEquals(2, harness.attendanceCalls.size)

            freshGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.queuedCheckIn)
            assertEquals("07:05", vm.uiState.value.todayAttendance?.checkInAt)
            assertEquals(2, harness.attendanceCalls.size)
        }

    @Test
    fun `a resume between a replay and a stale config answer does not drop the punch`() =
        harness.homeTest {
            val vm = startHome(harness)
            assertFalse(vm.uiState.value.queuedCheckIn)

            // Tapped offline, then a pull-to-refresh reads the config with the Masuk queued...
            harness.queuedPunches = listOf(pendingPunch(isCheckIn = true))
            val staleGate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    staleGate.await()
                    emit(Resource.Success(attendanceConfig()))
                }
            }
            vm.onEvent(HomeEvent.LoadAttendanceStatus)
            advanceUntilIdle()

            // ...the worker replays it, and Beranda resumes before that read answers. The resume
            // never saw the Masuk queued, so it has nothing to keep.
            harness.queuedPunches = emptyList()
            vm.onResume()
            advanceUntilIdle()
            assertEquals(2, harness.attendanceCalls.size)

            val freshGate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    freshGate.await()
                    emit(
                        Resource.Success(
                            attendanceConfig(slots = listOf(attendanceSlot().copy(checkInAt = "07:05"))),
                        ),
                    )
                }
            }
            staleGate.complete(Unit)
            advanceUntilIdle()

            // The stale answer does not show the Masuk: it is followed again and read once more.
            assertNull(vm.uiState.value.todayAttendance?.checkInAt)
            assertTrue(vm.uiState.value.queuedCheckIn)
            assertEquals(3, harness.attendanceCalls.size)

            freshGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.queuedCheckIn)
            assertEquals("07:05", vm.uiState.value.todayAttendance?.checkInAt)
        }
}
