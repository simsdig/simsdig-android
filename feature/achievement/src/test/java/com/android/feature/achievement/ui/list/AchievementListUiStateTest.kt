package com.android.feature.achievement.ui.list

import com.android.feature.achievement.ui.components.AchievementStatusFilter
import com.android.feature.achievement.ui.components.FILTER_ALL
import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementListUiStateTest {

    private val ownEmpty =
        "Anda belum memiliki prestasi.\nAjukan prestasi baru dengan menekan tombol di bawah."

    @Test
    fun `a verifier with no filter is told nothing has been submitted`() {
        val state = AchievementListUiState(isVerifier = true)

        assertEquals("Belum ada prestasi yang diajukan.", state.emptyDescription)
    }

    @Test
    fun `a verifier with a status filter is told the filter matched nothing`() {
        val state = AchievementListUiState(
            isVerifier = true,
            selectedStatus = AchievementStatusFilter.PENDING
        )

        assertEquals("Tidak ada prestasi yang sesuai dengan filter ini.", state.emptyDescription)
    }

    @Test
    fun `a verifier with a category filter is told the filter matched nothing`() {
        val state = AchievementListUiState(isVerifier = true, selectedFilter = "Sains")

        assertEquals("Tidak ada prestasi yang sesuai dengan filter ini.", state.emptyDescription)
    }

    @Test
    fun `someone without the grant keeps the personal empty text whatever the filter`() {
        assertEquals(ownEmpty, AchievementListUiState().emptyDescription)
        assertEquals(ownEmpty, AchievementListUiState(selectedFilter = "Sains").emptyDescription)
        assertEquals(FILTER_ALL, AchievementListUiState().selectedFilter)
    }
}
