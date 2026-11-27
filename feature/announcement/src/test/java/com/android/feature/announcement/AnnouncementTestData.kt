package com.android.feature.announcement

import com.android.core.common.Resource
import com.android.feature.announcement.domain.model.Announcement
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.model.PostAttachment
import com.android.feature.announcement.domain.model.PostCategory
import com.android.feature.announcement.domain.model.PostTag
import com.android.feature.announcement.domain.repository.AnnouncementRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * Collects everything a flow emits for the rest of the test.
 *
 * Both the background scope and the unconfined dispatcher are load-bearing: a plain `launch` would
 * keep `runTest` waiting forever on a flow that never completes, and a confined collector starts
 * too late to see the first effect, leaving the list silently empty.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.record(flow: Flow<T>): List<T> {
    val items = mutableListOf<T>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { items += it } }
    return items
}

fun announcement(
    id: String,
    slug: String = "pengumuman-$id",
    title: String = "Pengumuman $id",
    excerpt: String = "Ringkasan $id",
    coverImageUrl: String? = null,
    pinned: Boolean = false,
    publishedAt: String = "2026-08-16T07:00:00.000Z",
    category: PostCategory? = null,
    tags: List<PostTag> = emptyList(),
) = Announcement(
    id = id,
    slug = slug,
    title = title,
    excerpt = excerpt,
    coverImageUrl = coverImageUrl,
    pinned = pinned,
    publishedAt = publishedAt,
    category = category,
    tags = tags,
)

fun announcementDetail(
    id: String = "a1",
    slug: String = "pengumuman-$id",
    title: String = "Pengumuman $id",
    excerpt: String = "Ringkasan $id",
    coverImageUrl: String? = null,
    pinned: Boolean = false,
    publishedAt: String = "2026-08-16T07:00:00.000Z",
    category: PostCategory? = null,
    tags: List<PostTag> = emptyList(),
    contentHtml: String = "<p>Isi pengumuman</p>",
    attachments: List<PostAttachment> = emptyList(),
) = AnnouncementDetail(
    id = id,
    slug = slug,
    title = title,
    excerpt = excerpt,
    coverImageUrl = coverImageUrl,
    pinned = pinned,
    publishedAt = publishedAt,
    category = category,
    tags = tags,
    contentHtml = contentHtml,
    attachments = attachments,
)

/**
 * Records every call and answers from a settable lambda, so a test states the server's reply and
 * then asserts what the ViewModel asked for — the page number above all, which is the only thing
 * standing between a reader and a feed that either repeats itself or skips a page.
 */
class FakeAnnouncementRepository : AnnouncementRepository {

    data class FeedCall(val page: Int, val limit: Int, val forceRefresh: Boolean = false)

    val feedCalls = mutableListOf<FeedCall>()
    val slugCalls = mutableListOf<String>()
    val idCalls = mutableListOf<String>()

    var feedAnswer: (Int) -> Resource<List<Announcement>> = { Resource.Success(emptyList()) }
    var detailAnswer: () -> Resource<AnnouncementDetail> = { Resource.Success(announcementDetail()) }

    /**
     * When set, a read stops after [Resource.Loading] until the deferred is completed. That is the
     * difference between a request that is merely queued and one that is genuinely in flight, which
     * is the only state in which the ViewModel's "already loading" guard means anything.
     */
    var inFlight: CompletableDeferred<Unit>? = null

    val pageGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    override fun getAnnouncements(
        page: Int,
        limit: Int,
        forceRefresh: Boolean,
    ): Flow<Resource<List<Announcement>>> = flow {
        feedCalls += FeedCall(page, limit, forceRefresh)
        emit(Resource.Loading())
        inFlight?.await()
        pageGates[page]?.await()
        emit(feedAnswer(page))
    }

    override fun getAnnouncementBySlug(slug: String): Flow<Resource<AnnouncementDetail>> = flow {
        slugCalls += slug
        emit(Resource.Loading())
        inFlight?.await()
        emit(detailAnswer())
    }

    override fun getAnnouncementById(postId: String): Flow<Resource<AnnouncementDetail>> = flow {
        idCalls += postId
        emit(Resource.Loading())
        inFlight?.await()
        emit(detailAnswer())
    }
}
