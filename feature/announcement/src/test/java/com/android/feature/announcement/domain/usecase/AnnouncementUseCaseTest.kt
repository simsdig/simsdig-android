package com.android.feature.announcement.domain.usecase

import com.android.core.common.Resource
import com.android.feature.announcement.FakeAnnouncementRepository
import com.android.feature.announcement.announcementDetail
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The use cases forward and nothing else, which leaves exactly one thing worth pinning: the window
 * a caller gets when it asks for none. Core's feed route defaults `limit` to 10, so a default of
 * "whatever the server likes" would quietly cost the eleventh announcement of the page.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncementUseCaseTest {

    private val repository = FakeAnnouncementRepository()

    @Test
    fun `asking for the feed without a window still asks for a whole page`() = runTest {
        GetAnnouncementsUseCase(repository)().toList()

        assertEquals(listOf(FakeAnnouncementRepository.FeedCall(page = 1, limit = 15)), repository.feedCalls)
    }

    @Test
    fun `a stated window is passed through untouched`() = runTest {
        GetAnnouncementsUseCase(repository)(page = 4, limit = 15).toList()

        assertEquals(listOf(FakeAnnouncementRepository.FeedCall(page = 4, limit = 15)), repository.feedCalls)
    }

    @Test
    fun `a refresh reaches the repository as a refresh`() = runTest {
        GetAnnouncementsUseCase(repository)(page = 1, limit = 15, forceRefresh = true).toList()

        assertEquals(
            listOf(FakeAnnouncementRepository.FeedCall(page = 1, limit = 15, forceRefresh = true)),
            repository.feedCalls,
        )
    }

    @Test
    fun `the detail use case carries the slug and hands back what the repository said`() = runTest {
        repository.detailAnswer = { Resource.Success(announcementDetail(slug = "libur-idul-adha-2026")) }

        val emissions = GetAnnouncementBySlugUseCase(repository)("libur-idul-adha-2026").toList()

        assertEquals(listOf("libur-idul-adha-2026"), repository.slugCalls)
        assertEquals("libur-idul-adha-2026", (emissions.last() as Resource.Success).data!!.slug)
    }
}
