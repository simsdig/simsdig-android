package com.android.core.assessment.integrity

import org.junit.Assert.assertEquals
import org.junit.Test

private fun strict(limit: Int, count: Int) =
    BackOutCost.of(strict = true, appSwitchLimit = limit, appSwitchCount = count)

/**
 * What the leave dialog tells a student a back-out costs (SG-273). The server locks once the count
 * reaches the limit, so the back-out that would bring it there is the one that locks.
 */
class BackOutCostTest {

    @Test
    fun `a back-out with warnings to spare says how many are left after it`() {
        assertEquals(BackOutCost.Counted(warningsLeft = 2), strict(limit = 3, count = 0))
        assertEquals(BackOutCost.Counted(warningsLeft = 1), strict(limit = 3, count = 1))
    }

    @Test
    fun `the back-out that reaches the limit locks`() {
        assertEquals(BackOutCost.Locks, strict(limit = 3, count = 2))
        assertEquals(BackOutCost.Locks, strict(limit = 1, count = 0))
    }

    /** A teacher may lower the limit under an open attempt's count; its next report locks it. */
    @Test
    fun `a count already past a lowered limit locks too`() {
        assertEquals(BackOutCost.Locks, strict(limit = 2, count = 5))
    }

    /** A missing limit maps to 0, which must not read as "this back-out locks". */
    @Test
    fun `an unknown limit counts the back-out without a number`() {
        assertEquals(BackOutCost.Counted(warningsLeft = null), strict(limit = 0, count = 0))
    }

    @Test
    fun `a loose attempt costs nothing`() {
        assertEquals(BackOutCost.Free, BackOutCost.of(strict = false, appSwitchLimit = 3, appSwitchCount = 2))
    }

    @Test
    fun `the dialog text follows the cost`() {
        val free = "Kamu masih bisa melanjutkan ujian ini nanti sebelum waktu habis."

        assertEquals(free, BackOutCost.Free.dialogText("ujian", free))
        assertEquals(
            "Keluar dihitung sebagai pelanggaran. Sisa peringatan setelah ini: 2. $free",
            BackOutCost.Counted(warningsLeft = 2).dialogText("ujian", free),
        )
        assertEquals(
            "Keluar dihitung sebagai pelanggaran. $free",
            BackOutCost.Counted(warningsLeft = null).dialogText("ujian", free),
        )
        assertEquals(
            "Keluar dihitung sebagai pelanggaran dan ini kesempatan terakhirmu: ujian akan langsung terkunci.",
            BackOutCost.Locks.dialogText("ujian", free),
        )
    }

    /** With one warning left the next leave reaches the limit, and Core never answers 0 without the lock. */
    @Test
    fun `the warning after a leave says when the next one locks`() {
        assertEquals("Pelanggaran terdeteksi! Sisa peringatan: 2.", appSwitchWarningText("kuis", 2))
        assertEquals("Pelanggaran terakhir! Kuis otomatis terkunci jika terulang.", appSwitchWarningText("kuis", 1))
        assertEquals("Pelanggaran terakhir! Ujian otomatis terkunci jika terulang.", appSwitchWarningText("ujian", 0))
    }

    @Test
    fun `a failed back-out blames the connection only when it dropped`() {
        assertEquals("Gagal keluar dari kuis. Periksa koneksi internet lalu coba lagi.", backOutFailedMessage("kuis", true))
        assertEquals(
            "Gagal keluar dari ujian karena belum tercatat. Coba lagi sebentar lagi.",
            backOutFailedMessage("ujian", false),
        )
    }
}
