package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.LetterEnvelope
import com.android.feature.letter.data.remote.dto.PageMetaDto
import com.android.feature.letter.domain.model.LetterPage

object LetterPageMapper {

    fun <D, T> toPage(
        envelope: LetterEnvelope<List<D?>>,
        requestedPage: Int,
        map: (D) -> T?,
    ): LetterPage<T> {
        val items = envelope.result.orEmpty().filterNotNull().mapNotNull(map)
        return toPage(items, envelope.meta, requestedPage)
    }

    fun <T> toPage(items: List<T>, meta: PageMetaDto?, requestedPage: Int): LetterPage<T> {
        val page = meta?.page ?: requestedPage
        val limit = meta?.limit
        val total = meta?.total ?: ((page - 1) * (limit ?: items.size) + items.size)
        val hasMore = meta?.total != null && limit != null && page * limit < total
        return LetterPage(items = items, page = page, total = total, hasMore = hasMore)
    }
}
