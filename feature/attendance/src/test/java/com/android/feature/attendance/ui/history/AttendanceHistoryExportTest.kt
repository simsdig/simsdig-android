package com.android.feature.attendance.ui.history

import com.android.core.common.Resource
import com.android.feature.attendance.FakeAttendanceRepository
import com.android.feature.attendance.TODAY
import com.android.feature.attendance.attendanceConfig
import com.android.feature.attendance.attendanceRecord
import com.android.feature.attendance.domain.model.AttendanceExportSchool
import com.android.feature.attendance.domain.model.AttendanceExportSummary
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.domain.model.AttendancePersonalExport
import com.android.feature.attendance.domain.usecase.GetAttendanceConfigUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceExportUseCase
import com.android.feature.attendance.domain.usecase.GetAttendanceRecordsUseCase
import com.android.feature.attendance.silenceAndroidLog
import com.android.feature.attendance.util.export.AttendanceExportFormat
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.YearMonth

/**
 * Riwayat presensi's download (Figma "History (download)" and "History (preparing)") and the row
 * that leads the current month while today still owes a punch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceHistoryExportTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAttendanceRepository()
    private val written = mutableListOf<Pair<AttendanceExportFormat, YearMonth>>()
    private var writerGate: CompletableDeferred<Unit>? = null
    private val file = File("presensi_saya.pdf")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        silenceAndroidLog()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun export() = AttendancePersonalExport(
        school = AttendanceExportSchool("SMAN 1 Samarinda", null, "Asia/Makassar"),
        from = "2026-07-01",
        to = "2026-07-31",
        days = emptyList(),
        summary = AttendanceExportSummary("Malik", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null)
    )

    private fun TestScope.started(): AttendanceHistoryViewModel = AttendanceHistoryViewModel(
        getAttendanceRecordsUseCase = GetAttendanceRecordsUseCase(repository),
        getAttendanceConfigUseCase = GetAttendanceConfigUseCase(repository),
        getAttendanceExportUseCase = GetAttendanceExportUseCase(repository),
        exportWriter = { format, month, _ ->
            written += format to month
            file
        },
        workDispatcher = dispatcher
    ).also { advanceUntilIdle() }

    @Test
    fun `a download asks for the month on screen, builds its file and hands it to the share sheet`() = runTest {
        repository.exportAnswer = { Resource.Success(export()) }
        val vm = started()
        val effects = mutableListOf<AttendanceHistoryEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.toList(effects) }
        vm.selectMonth(YearMonth.of(2026, 7))
        advanceUntilIdle()

        vm.export(AttendanceExportFormat.XLSX)
        runCurrent()
        // The bar is full while the dialog holds, so it is seen filled before the share sheet.
        assertEquals(1f, vm.uiState.value.export?.progress)
        advanceUntilIdle()

        assertEquals(listOf(YearMonth.of(2026, 7)), repository.exportMonths)
        assertEquals(listOf(AttendanceExportFormat.XLSX to YearMonth.of(2026, 7)), written)
        assertEquals(listOf(AttendanceHistoryEffect.Share(file, AttendanceExportFormat.XLSX)), effects)
        assertNull(vm.uiState.value.export)
    }

    @Test
    fun `a refused month says why in the Gagal dialog and builds nothing`() = runTest {
        repository.exportAnswer = { Resource.Error("Tidak ada data presensi pada periode ini. (E-170032)") }
        val vm = started()

        vm.export(AttendanceExportFormat.PDF)
        advanceUntilIdle()

        assertEquals("Tidak ada data presensi pada periode ini. (E-170032)", vm.uiState.value.exportError)
        assertNull(vm.uiState.value.export)
        assertTrue(written.isEmpty())

        vm.dismissExportError()
        assertNull(vm.uiState.value.exportError)
    }

    @Test
    fun `offline, the download says it needs the network`() = runTest {
        repository.exportAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }
        val vm = started()

        vm.export(AttendanceExportFormat.CSV)
        advanceUntilIdle()

        assertEquals("Tidak ada koneksi internet. Unduhan butuh koneksi.", vm.uiState.value.exportError)
    }

    @Test
    fun `Batal in the hold stops the share sheet and shows no error`() = runTest {
        repository.exportAnswer = { Resource.Success(export()) }
        val vm = started()
        val effects = mutableListOf<AttendanceHistoryEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.toList(effects) }

        vm.export(AttendanceExportFormat.PDF)
        runCurrent()
        advanceTimeBy(AttendanceHistoryViewModel.EXPORT_FINISH_HOLD_MILLIS / 2)
        vm.cancelExport()
        advanceUntilIdle()

        assertTrue(effects.isEmpty())
        assertNull(vm.uiState.value.export)
        assertNull(vm.uiState.value.exportError)
    }

    @Test
    fun `a second tap while one download is being built starts no other`() = runTest {
        repository.exportAnswer = { Resource.Success(export()) }
        val vm = started()

        vm.export(AttendanceExportFormat.PDF)
        vm.export(AttendanceExportFormat.CSV)
        advanceUntilIdle()

        assertEquals(listOf(AttendanceExportFormat.PDF), written.map { it.first })
    }

    // ---- today ------------------------------------------------------------------------------

    private fun TestScope.onToday(): AttendanceHistoryViewModel = started().also {
        it.selectMonth(YearMonth.parse(TODAY.take(7)))
        advanceUntilIdle()
    }

    @Test
    fun `today leads the current month as Belum Presensi until it is on record`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord(id = "a", date = "2026-07-30"))) }

        val rows = onToday().uiState.value.rows

        assertEquals(listOf(TODAY, "2026-07-30"), rows.map { it.date })
        assertEquals("Belum Presensi", rows.first().badge.label)
        assertEquals("–", rows.first().subtitle)
        assertFalse(rows.first().isOpenable)
    }

    @Test
    fun `no today row once today is on record, under a filter, or on a day that owes nothing`() = runTest {
        repository.historyAnswer = { Resource.Success(listOf(attendanceRecord(id = "a", date = TODAY))) }
        assertEquals(listOf(TODAY), onToday().uiState.value.rows.map { it.date })

        repository.historyAnswer = { Resource.Success(emptyList()) }
        val filtered = onToday().apply { selectFilter(AttendanceOutcome.SICK) }
        assertTrue(filtered.uiState.value.rows.isEmpty())

        repository.configAnswer = { Resource.Success(attendanceConfig(slots = emptyList())) }
        assertTrue(onToday().uiState.value.rows.isEmpty())
    }
}
