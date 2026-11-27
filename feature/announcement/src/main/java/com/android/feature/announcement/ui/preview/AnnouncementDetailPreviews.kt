package com.android.feature.announcement.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.announcement.domain.model.AnnouncementDetail
import com.android.feature.announcement.domain.model.PostAttachment
import com.android.feature.announcement.domain.model.PostCategory
import com.android.feature.announcement.ui.detail.AnnouncementDetailContent
import com.android.feature.announcement.ui.detail.AnnouncementDetailUiState

// Core keeps only letters, digits, `.`, `_` and `-` in a stored file name, so the names here do too.
private const val CDN = "https://cdn01-sgp.janjianaja.net/core/posts/1764100000000-0a1b2c3d4e5f6a7b"

private val withAttachments = AnnouncementDetail(
    id = "contoh",
    slug = "jadwal-ujian-akhir-semester",
    title = "Jadwal Ujian Akhir Semester Ganjil",
    excerpt = "Jadwal dan denah ruang ujian.",
    coverImageUrl = null,
    pinned = true,
    publishedAt = "2026-11-20T07:00:00.000Z",
    category = PostCategory(id = "akademik", slug = "akademik", name = "Akademik"),
    tags = emptyList(),
    contentHtml = "<p>Ujian akhir semester dimulai Senin, 1 Desember 2026. Jadwal dan denah ruang terlampir.</p>",
    attachments = listOf(
        PostAttachment(type = "PHOTO", url = "$CDN/denah-ruang.jpg"),
        PostAttachment(type = "PHOTO", url = "$CDN/jadwal.png"),
        PostAttachment(type = "DOCUMENT", url = "$CDN/Jadwal_UAS_Ganjil.pdf"),
        PostAttachment(type = "DOCUMENT", url = "$CDN/tata-tertib-ujian.docx"),
    )
)

@Preview(name = "Light", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(
    name = "Dark",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
private annotation class DetailPreviews

@DetailPreviews
@Composable
private fun DetailWithAttachmentsPreview() {
    CoreAppTheme {
        AnnouncementDetailContent(
            uiState = AnnouncementDetailUiState(announcement = withAttachments),
            onBack = {},
            onOpenAttachment = {}
        )
    }
}

@DetailPreviews
@Composable
private fun DetailWithoutAttachmentsPreview() {
    CoreAppTheme {
        AnnouncementDetailContent(
            uiState = AnnouncementDetailUiState(announcement = withAttachments.copy(attachments = emptyList())),
            onBack = {},
            onOpenAttachment = {}
        )
    }
}

@DetailPreviews
@Composable
private fun DetailNotFoundPreview() {
    CoreAppTheme {
        AnnouncementDetailContent(
            uiState = AnnouncementDetailUiState(isNotFound = true),
            onBack = {},
            onOpenAttachment = {}
        )
    }
}
