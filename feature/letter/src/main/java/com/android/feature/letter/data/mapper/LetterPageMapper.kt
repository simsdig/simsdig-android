package com.android.feature.letter.data.mapper

import com.android.feature.letter.data.remote.dto.LetterEnvelope
import com.android.feature.letter.domain.model.LetterPage

object LetterPageMapper {

    fun <D, T> toPage(
        envelope: LetterEnvelope<List<D?>>,
        requestedPage: Int,
        map: (D) -> T?,
    ): LetterPage<T> {
        val items = envelope.result.orEmpty().filterNotNull().mapNotNull(map)
        val page = envelope.meta?.page ?: requestedPage
        val limit = envelope.meta?.limit
        // Without meta the best guess for "is there more" is a full page.
        val total = envelope.meta?.total ?: ((page - 1) * (limit ?: items.size) + items.size)
        val hasMore = if (envelope.meta?.total != null && limit != null) {
            page * limit < total
        } else {
            false
        }
        return LetterPage(items = items, page = page, total = total, hasMore = hasMore)
    }
}
