package com.android.feature.announcement.ui.list

import com.android.feature.announcement.announcement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The feed is one list rendered as two sections, and the split is derived here rather than stored:
 * pinned announcements are lifted to the top and taken out of the feed below, so nothing appears
 * twice — until a search is typed, at which point there are no sections at all and every match has
 * to be in the one list that remains.
 */
class AnnouncementListUiStateTest {

    private val sample = listOf(
        announcement("a1", title = "Libur Idul Adha", excerpt = "Sekolah libur tiga hari", pinned = true),
        announcement("a2", title = "Jadwal ujian tengah semester", excerpt = "Dimulai Senin depan"),
        announcement("a3", title = "Lomba kebersihan kelas", excerpt = "Diikuti seluruh rombel"),
    )

    @Test
    fun `a pinned announcement is shown at the top and not again below`() {
        val state = AnnouncementListUiState(announcements = sample)

        assertFalse(state.isFiltering)
        assertEquals(listOf("a1"), state.pinned.map { it.id })
        assertEquals(listOf("a2", "a3"), state.feedAnnouncements.map { it.id })
    }

    @Test
    fun `a search dissolves the pinned section and keeps its match in the results`() {
        val state = AnnouncementListUiState(announcements = sample, searchQuery = "libur")

        assertTrue(state.isFiltering)
        assertEquals("the pinned card would otherwise vanish from its own search", emptyList<Any>(), state.pinned)
        assertEquals(listOf("a1"), state.feedAnnouncements.map { it.id })
    }

    @Test
    fun `the search reads the excerpt as well as the title`() {
        val state = AnnouncementListUiState(announcements = sample, searchQuery = "Senin")

        assertEquals(listOf("a2"), state.feedAnnouncements.map { it.id })
    }

    @Test
    fun `the search ignores case`() {
        val state = AnnouncementListUiState(announcements = sample, searchQuery = "LOMBA")

        assertEquals(listOf("a3"), state.feedAnnouncements.map { it.id })
    }

    @Test
    fun `whitespace alone is not a search`() {
        val state = AnnouncementListUiState(announcements = sample, searchQuery = "   ")

        assertFalse(state.isFiltering)
        assertEquals(listOf("a1"), state.pinned.map { it.id })
        assertEquals(listOf("a2", "a3"), state.feedAnnouncements.map { it.id })
    }

    @Test
    fun `a search nothing matches empties the list without emptying the feed behind it`() {
        val state = AnnouncementListUiState(announcements = sample, searchQuery = "zzz")

        assertEquals(emptyList<Any>(), state.feedAnnouncements)
        assertEquals("clearing the box must bring the feed back", 3, state.announcements.size)
    }

    @Test
    fun `an empty feed has neither section`() {
        val state = AnnouncementListUiState()

        assertEquals(emptyList<Any>(), state.pinned)
        assertEquals(emptyList<Any>(), state.feedAnnouncements)
    }

    /** Every announcement pinned means the feed below is empty, not a repeat of the section above. */
    @Test
    fun `a feed of nothing but pinned announcements leaves the list below empty`() {
        val state = AnnouncementListUiState(
            announcements = listOf(announcement("a1", pinned = true), announcement("a2", pinned = true)),
        )

        assertEquals(listOf("a1", "a2"), state.pinned.map { it.id })
        assertEquals(emptyList<Any>(), state.feedAnnouncements)
    }

    @Test
    fun `the list rows count the section headers above the feed`() {
        assertEquals("Disematkan, its row, Terbaru and two rows", 5, AnnouncementListUiState(announcements = sample).listRowCount)
        assertEquals("a search has no sections", 1, AnnouncementListUiState(announcements = sample, searchQuery = "libur").listRowCount)
        assertEquals(0, AnnouncementListUiState(announcements = sample, searchQuery = "zzz").listRowCount)
    }

    @Test
    fun `any page in flight makes the list busy`() {
        assertFalse(AnnouncementListUiState().isBusy)
        assertTrue(AnnouncementListUiState(isLoading = true).isBusy)
        assertTrue(AnnouncementListUiState(isLoadingMore = true).isBusy)
        assertTrue(AnnouncementListUiState(isRefreshing = true).isBusy)
    }
}
