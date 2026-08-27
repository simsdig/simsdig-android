package com.android.feature.extracurricular.ui.list

import com.android.feature.extracurricular.CLUB_ID
import com.android.feature.extracurricular.listItem
import com.android.feature.extracurricular.ui.JoinState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The card list's derived state. Two maps answer the same question here, and which of them wins is
 * the only thing between a badge that is merely stale and one that is wrong.
 */
class ExtracurricularListUiStateTest {

    private val basket = listItem(id = CLUB_ID, title = "Basket", shortDescription = "Klub basket sekolah")
    private val paskibra = listItem(
        id = "club-2",
        slug = "paskibra",
        title = "Paskibra",
        shortDescription = "Pasukan pengibar BENDERA",
    )

    // ---------- joinStateOf ----------

    /** Until `me` has answered, the locally recorded outcome is all there is — and it stands in. */
    @Test
    fun `a recorded join shows through until the server answers`() {
        val ui = ExtracurricularListUiState(
            all = listOf(basket),
            joinStates = mapOf(CLUB_ID to JoinState.Pending),
        )

        assertEquals(JoinState.Pending, ui.joinStateOf(CLUB_ID))
        assertEquals(JoinState.Idle, ui.joinStateOf("club-2"))
    }

    /**
     * Once `me` has answered it is the whole truth, absences included: a club missing from it is one
     * the student is not in, whatever a stale local record says.
     */
    @Test
    fun `an answered server map overrides the local record, absences included`() {
        val ui = ExtracurricularListUiState(
            all = listOf(basket, paskibra),
            joinStates = mapOf(CLUB_ID to JoinState.Joined, "club-2" to JoinState.Pending),
            serverJoinStates = mapOf(CLUB_ID to JoinState.Rejected),
            serverMembershipsLoaded = true,
        )

        assertEquals(JoinState.Rejected, ui.joinStateOf(CLUB_ID))
        assertEquals(
            "the advisor removed the row, so the local Pending is not the truth any more",
            JoinState.Idle,
            ui.joinStateOf("club-2"),
        )
    }

    /** An empty answer means "no memberships", never "unknown" — that is what the flag is for. */
    @Test
    fun `an empty answered map is an answer`() {
        val ui = ExtracurricularListUiState(
            joinStates = mapOf(CLUB_ID to JoinState.Joined),
            serverJoinStates = emptyMap(),
            serverMembershipsLoaded = true,
        )

        assertEquals(JoinState.Idle, ui.joinStateOf(CLUB_ID))
    }

    // ---------- visible ----------

    @Test
    fun `a blank query shows everything`() {
        val ui = ExtracurricularListUiState(all = listOf(basket, paskibra), query = "   ")

        assertEquals(listOf(basket, paskibra), ui.visible)
    }

    @Test
    fun `the filter is case-insensitive over the title and the short description`() {
        val ui = ExtracurricularListUiState(all = listOf(basket, paskibra))

        assertEquals(listOf(basket), ui.copy(query = "BASKET").visible)
        assertEquals(listOf(basket), ui.copy(query = "bas").visible)
        assertEquals(
            "the description counts too",
            listOf(paskibra),
            ui.copy(query = "bendera").visible,
        )
        assertTrue(ui.copy(query = "renang").visible.isEmpty())
    }

    // ---------- isEmpty / showError ----------

    @Test
    fun `an empty screen is only empty once it has loaded and not failed`() {
        assertTrue(ExtracurricularListUiState().isEmpty)
        assertFalse(ExtracurricularListUiState(isLoading = true).isEmpty)
        assertFalse(ExtracurricularListUiState(error = "Gagal memuat").isEmpty)
        assertFalse(ExtracurricularListUiState(all = listOf(basket)).isEmpty)
    }

    /** A query with no matches is an empty screen, not a failed one. */
    @Test
    fun `a search that matches nothing reads as empty`() {
        val ui = ExtracurricularListUiState(all = listOf(basket), query = "renang")

        assertTrue(ui.isEmpty)
        assertFalse(ui.showError)
    }

    @Test
    fun `the error card is only for a screen with no cards on it`() {
        assertTrue(ExtracurricularListUiState(error = "Gagal memuat").showError)
        assertFalse(ExtracurricularListUiState(error = "Gagal memuat", isLoading = true).showError)
        assertFalse(
            "a failed refresh behind a list already on screen is a toast, not a card",
            ExtracurricularListUiState(error = "Gagal memuat", all = listOf(basket)).showError,
        )
        assertFalse(ExtracurricularListUiState().showError)
    }
}
