package com.android.coreapp.ui.screen.home

import com.android.core.common.Resource
import com.android.coreapp.HomeViewModelHarness
import com.android.coreapp.announcement
import com.android.coreapp.attendanceConfig
import com.android.coreapp.attendanceSlot
import com.android.coreapp.homeTest
import com.android.coreapp.resetProcessWideState
import com.android.coreapp.scheduleEntry
import com.android.coreapp.schoolSettings
import com.android.coreapp.silenceAndroidLog
import com.android.coreapp.startHome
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * The loads `init` fires, which fail independently — and only some of which have anywhere to put
 * their failure.
 *
 * `collectTodayAttendance()` writes `attendanceError`, the timetable read `isScheduleFailed`
 * (SG-206, for the agenda's failure line) and the announcement read `announcementsError` (SG-763).
 * The school-setting read only does `Log.e`. `refreshAll()` adds to it: the
 * pull-to-refresh spinner is lowered the moment attendance answers, while everything else is still
 * in flight.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeLoadsTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = HomeViewModelHarness()

    /** Minggu — the one day where Core's `0` and ISO's `7` have to be reconciled. */
    private val minggu: LocalDate = LocalDate.of(2026, 8, 30)

    /** Rabu — a day both numbering schemes already agree on. */
    private val rabu: LocalDate = LocalDate.of(2026, 8, 26)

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

    // ---- the 30-second attendance window ----

    @Test
    fun `the widget is read once on open and not again inside the window`() = harness.homeTest {
        val vm = startHome(harness)
        assertEquals(1, harness.attendanceCalls.size)
        assertEquals("slot-1", vm.uiState.value.todayAttendance?.slotId)
        assertEquals("Asia/Makassar", vm.uiState.value.attendanceTimeZone)

        vm.onResume()
        advanceUntilIdle()

        assertEquals(1, harness.attendanceCalls.size)
    }

    @Test
    fun `LoadAttendanceStatus forces a read the window would have skipped`() = harness.homeTest {
        val vm = startHome(harness)

        vm.onEvent(HomeEvent.LoadAttendanceStatus)
        advanceUntilIdle()

        assertEquals(2, harness.attendanceCalls.size)
    }

    /**
     * `lastAttendanceFetchTime` is stamped only on `Resource.Success`, so after a failure the
     * window never opens and every `onResume()` asks again.
     */
    @Test
    fun `a failed read never opens the window, so resuming asks again`() = harness.homeTest {
        harness.attendanceAnswer = { flowOf(Resource.Loading(), Resource.Error("Gagal memuat")) }

        val vm = startHome(harness)
        assertEquals(1, harness.attendanceCalls.size)
        assertEquals("Gagal memuat", vm.uiState.value.attendanceError)
        assertFalse(vm.uiState.value.isAttendanceLoading)

        vm.onResume()
        advanceUntilIdle()

        assertEquals(2, harness.attendanceCalls.size)
    }

    @Test
    fun `the widget spinner is up while the read is in flight and its error clears on the retry`() =
        harness.homeTest {
            val gate = CompletableDeferred<Unit>()
            harness.attendanceAnswer = {
                flow {
                    emit(Resource.Loading())
                    gate.await()
                    emit(Resource.Success(attendanceConfig()))
                }
            }

            val vm = startHome(harness)
            assertTrue(vm.uiState.value.isAttendanceLoading)
            assertNull(vm.uiState.value.attendanceError)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isAttendanceLoading)
            assertNull(vm.uiState.value.attendanceError)
        }

    @Test
    fun `a config with no slots leaves the widget with nothing rather than a stale slot`() =
        harness.homeTest {
            harness.attendanceAnswer = {
                flowOf(Resource.Loading(), Resource.Success(attendanceConfig(slots = emptyList())))
            }

            val vm = startHome(harness)

            assertNull(vm.uiState.value.todayAttendance)
            assertNull(vm.uiState.value.attendanceError)
        }

    /** More than one slot in the payload: the widget shows the first, never a chosen one. */
    @Test
    fun `the widget shows the first slot the config carries`() = harness.homeTest {
        harness.attendanceAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    attendanceConfig(
                        slots = listOf(attendanceSlot("slot-pagi"), attendanceSlot("slot-sore")),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        assertEquals("slot-pagi", vm.uiState.value.todayAttendance?.slotId)
    }

    // ---- refreshAll ----

    @Test
    fun `pull-to-refresh bypasses the window that onResume honours`() = harness.homeTest {
        val vm = startHome(harness)
        assertEquals(1, harness.attendanceCalls.size)

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertEquals(2, harness.attendanceCalls.size)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun `the refresh spinner is up for as long as attendance is in flight`() = harness.homeTest {
        val gate = CompletableDeferred<Unit>()
        harness.attendanceAnswer = {
            flow {
                emit(Resource.Loading())
                gate.await()
                emit(Resource.Success(attendanceConfig()))
            }
        }
        val vm = startHome(harness)

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isRefreshing)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isRefreshing)
    }

    /**
     * …and for no longer. `validateSession()`, `loadUserData()`, `loadTodaySchedule(force)` and
     * `loadAnnouncements()` all run in coroutines of their own, so the spinner tracks attendance
     * alone: it is already down while the timetable is still loading.
     */
    @Test
    fun `the refresh spinner tracks attendance alone, not the loads beside it`() = harness.homeTest {
        val scheduleGate = CompletableDeferred<Unit>()
        harness.scheduleAnswer = {
            flow {
                emit(Resource.Loading())
                scheduleGate.await()
                emit(Resource.Success(emptyList()))
            }
        }
        val vm = startHome(harness)

        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isRefreshing)
        assertTrue(vm.uiState.value.isScheduleLoading)
    }

    @Test
    fun `pull-to-refresh re-validates the session and forces the timetable past its cache`() =
        harness.homeTest {
            val vm = startHome(harness)
            assertEquals(listOf(false), harness.scheduleCalls)

            vm.onEvent(HomeEvent.Refresh)
            advanceUntilIdle()

            // The second read is the forced one, so a revoked permission and a changed timetable
            // both land on a pull rather than only at the next launch.
            assertEquals(listOf(false, true), harness.scheduleCalls)
            assertEquals(2, harness.announcementCalls.size)
            assertEquals("a pull must show a post published a minute ago", listOf(false, true), harness.announcementRefreshes)
        }

    // ---- failures with nowhere to go ----

    @Test
    fun `a failed timetable read lowers its flag and says it failed, apart from an empty day`() =
        harness.homeTest {
            harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }

            val vm = startHome(harness)

            assertFalse(vm.uiState.value.isScheduleLoading)
            assertTrue(vm.uiState.value.isScheduleFailed)
            assertTrue(vm.uiState.value.todaySchedule.isEmpty())
            assertTrue(vm.uiState.value.showScheduleError)
            assertNull(vm.uiState.value.attendanceError)
        }

    @Test
    fun `a day without lessons is no failed agenda, until a refresh fails`() = harness.homeTest {
        val vm = startHome(harness)

        assertTrue(vm.uiState.value.todaySchedule.isEmpty())
        assertFalse(vm.uiState.value.showScheduleError)

        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showScheduleError)
    }

    @Test
    fun `a failed announcement read lowers its flag and says why, apart from a school without posts`() =
        harness.homeTest {
            harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
            val failed = startHome(harness)

            assertFalse(failed.uiState.value.isAnnouncementsLoading)
            assertTrue(failed.uiState.value.announcements.isEmpty())
            assertEquals("500", failed.uiState.value.shownAnnouncementsError)
            assertTrue("the section says it, no toast does", harness.effects.none { it is HomeEffect.ShowToast })

            harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
            val empty = startHome(harness)

            assertTrue(empty.uiState.value.announcements.isEmpty())
            assertNull(empty.uiState.value.shownAnnouncementsError)

            harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
            empty.onEvent(HomeEvent.Refresh)
            advanceUntilIdle()

            assertEquals("a refresh that fails replaces a known empty list", "500", empty.uiState.value.shownAnnouncementsError)
        }

    @Test
    fun `a refused session shows its reason in the section and is not asked again by itself`() = harness.homeTest {
        harness.announcementAnswer = {
            flowOf(Resource.Loading(), Resource.Error("Sesi berakhir", isUnauthorized = true))
        }

        val vm = startHome(harness)

        assertEquals("Sesi berakhir", vm.uiState.value.shownAnnouncementsError)
        assertEquals(1, harness.announcementCalls.size)
    }

    @Test
    fun `while a failed section is read again it is loading, not failed`() = harness.homeTest {
        harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        val vm = startHome(harness)

        val gate = CompletableDeferred<Unit>()
        harness.announcementAnswer = { flow { emit(Resource.Loading()); gate.await(); emit(Resource.Error("500")) } }
        harness.scheduleAnswer = { flow { emit(Resource.Loading()); gate.await(); emit(Resource.Error("500")) } }
        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isAnnouncementsLoading)
        assertNull(vm.uiState.value.shownAnnouncementsError)
        assertTrue(vm.uiState.value.isScheduleLoading)
        assertFalse(vm.uiState.value.showScheduleError)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals("500", vm.uiState.value.shownAnnouncementsError)
        assertTrue(vm.uiState.value.showScheduleError)
    }

    @Test
    fun `a slow first read that fails cannot cover the empty answer that came after it`() = harness.homeTest {
        val gate = CompletableDeferred<Unit>()
        harness.announcementAnswer = { flow { emit(Resource.Loading()); gate.await(); emit(Resource.Error("500")) } }
        harness.scheduleAnswer = { flow { emit(Resource.Loading()); gate.await(); emit(Resource.Error("500")) } }
        val vm = startHome(harness)

        harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Success(emptyList())) }
        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertNull(vm.uiState.value.announcementsError)
        assertFalse(vm.uiState.value.isAnnouncementsLoading)
        assertFalse(vm.uiState.value.isScheduleFailed)
        assertFalse(vm.uiState.value.isScheduleLoading)
    }

    @Test
    fun `Coba Lagi reads an agenda that failed again too`() = harness.homeTest {
        pinToday(rabu)
        harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        harness.scheduleAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        val vm = startHome(harness)

        harness.scheduleAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(scheduleEntry(id = "rabu", dayOfWeek = 3))))
        }
        vm.onEvent(HomeEvent.RetryAnnouncements)
        advanceUntilIdle()

        assertEquals(listOf(false, true), harness.scheduleCalls)
        assertEquals(listOf("rabu"), vm.uiState.value.todaySchedule.map { it.id })
        assertFalse(vm.uiState.value.showScheduleError)
    }

    @Test
    fun `Coba Lagi reads the announcements past the cache and leaves a loaded agenda alone`() = harness.homeTest {
        harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        val vm = startHome(harness)

        harness.announcementAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(announcement(id = "post-1"))))
        }
        vm.onEvent(HomeEvent.RetryAnnouncements)
        advanceUntilIdle()

        assertEquals(listOf(false, true), harness.announcementRefreshes)
        assertEquals(listOf(false), harness.scheduleCalls)
        assertEquals(1, harness.attendanceCalls.size)
        assertEquals(listOf("post-1"), vm.uiState.value.announcements.map { it.id })
        assertNull(vm.uiState.value.shownAnnouncementsError)
    }

    @Test
    fun `announcements on screen stay when a refresh fails`() = harness.homeTest {
        harness.announcementAnswer = {
            flowOf(Resource.Loading(), Resource.Success(listOf(announcement(id = "post-1"))))
        }
        val vm = startHome(harness)

        harness.announcementAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }
        vm.onEvent(HomeEvent.Refresh)
        advanceUntilIdle()

        assertEquals(listOf("post-1"), vm.uiState.value.announcements.map { it.id })
        assertNull(vm.uiState.value.shownAnnouncementsError)
    }

    @Test
    fun `a failed school-settings read leaves the built-in name and logo standing`() = harness.homeTest {
        harness.settingsAnswer = { flowOf(Resource.Loading(), Resource.Error("500")) }

        val vm = startHome(harness)

        assertEquals("SIMSDIG", vm.uiState.value.appShortName)
        assertNull(vm.uiState.value.schoolLogoUrl)
    }

    // ---- announcements ----

    @Test
    fun `announcements are asked for five and cut down to three`() = harness.homeTest {
        harness.announcementAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success((1..5).map { announcement(id = "post-$it") }),
            )
        }

        val vm = startHome(harness)

        assertEquals(listOf(1 to 5), harness.announcementCalls)
        assertEquals(
            listOf("post-1", "post-2", "post-3"),
            vm.uiState.value.announcements.map { it.id },
        )
        assertFalse(vm.uiState.value.isAnnouncementsLoading)
    }

    // ---- school settings ----

    @Test
    fun `the school's own short name and logo replace the built-in ones`() = harness.homeTest {
        harness.settingsAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(schoolSettings(appShortName = "SMANSA", logoUrl = "logo.png")),
            )
        }

        val vm = startHome(harness)

        assertEquals("SMANSA", vm.uiState.value.appShortName)
        assertEquals("logo.png", vm.uiState.value.schoolLogoUrl)
    }

    @Test
    fun `an empty short name falls back to SIMSDIG rather than blanking the header`() = harness.homeTest {
        harness.settingsAnswer = {
            flowOf(Resource.Loading(), Resource.Success(schoolSettings(appShortName = "")))
        }

        val vm = startHome(harness)

        assertEquals("SIMSDIG", vm.uiState.value.appShortName)
    }

    // ---- todayOnly(), where two day numberings meet ----

    /**
     * Core numbers `dayOfWeek` `0=Minggu..6=Sabtu`; `LocalDate.now().dayOfWeek.value` is ISO
     * `1=Senin..7=Minggu`. They agree on Senin..Sabtu by coincidence — Minggu is the only day where
     * `DayOfWeekLabels.orderIndex` does any work, folding both `0` and `7` onto `7`. A naive
     * `it.dayOfWeek == todayIso` would silently show an empty Sunday.
     */
    @Test
    fun `on Minggu both the Core zero and the ISO seven are today`() = harness.homeTest {
        assertEquals(DayOfWeek.SUNDAY, minggu.dayOfWeek)
        pinToday(minggu)
        harness.scheduleAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        scheduleEntry(id = "minggu-core", dayOfWeek = 0, order = 2),
                        scheduleEntry(id = "senin", dayOfWeek = 1, order = 1),
                        scheduleEntry(id = "sabtu", dayOfWeek = 6, order = 1),
                        scheduleEntry(id = "minggu-iso", dayOfWeek = 7, order = 1),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        assertEquals(
            listOf("minggu-iso", "minggu-core"),
            vm.uiState.value.todaySchedule.map { it.id },
        )
    }

    @Test
    fun `on a weekday neither Minggu numbering is today`() = harness.homeTest {
        assertEquals(DayOfWeek.WEDNESDAY, rabu.dayOfWeek)
        pinToday(rabu)
        harness.scheduleAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        scheduleEntry(id = "minggu-core", dayOfWeek = 0),
                        scheduleEntry(id = "rabu", dayOfWeek = 3),
                        scheduleEntry(id = "minggu-iso", dayOfWeek = 7),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        assertEquals(listOf("rabu"), vm.uiState.value.todaySchedule.map { it.id })
        assertFalse(vm.uiState.value.isScheduleLoading)
    }

    @Test
    fun `today's periods are shown in lesson order, not in the order they arrived`() = harness.homeTest {
        pinToday(rabu)
        harness.scheduleAnswer = {
            flowOf(
                Resource.Loading(),
                Resource.Success(
                    listOf(
                        scheduleEntry(id = "jam-3", dayOfWeek = 3, order = 3),
                        scheduleEntry(id = "jam-1", dayOfWeek = 3, order = 1),
                        scheduleEntry(id = "jam-2", dayOfWeek = 3, order = 2),
                    ),
                ),
            )
        }

        val vm = startHome(harness)

        assertEquals(
            listOf("jam-1", "jam-2", "jam-3"),
            vm.uiState.value.todaySchedule.map { it.id },
        )
    }
}
