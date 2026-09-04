package com.android.feature.extracurricular.ui

import androidx.compose.runtime.Composable
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularFaq
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.MemberStatus
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailContent
import com.android.feature.extracurricular.ui.detail.ExtracurricularDetailUiState
import com.android.feature.extracurricular.ui.list.ExtracurricularListContent
import com.android.feature.extracurricular.ui.list.ExtracurricularListUiState

// ============================================================================
// SG-38: the catalogue and one club's page at the three window widths. The poster is the card,
// at a fixed 16:9, which is exactly what a stretched container ruins — so the compact preview
// beside the two wide ones is the comparison that matters. No network, so every cover falls
// back to its initials panel.
// ============================================================================

private fun schedule(day: Int, start: String = "15:30", end: String = "17:00") =
    ExtracurricularSchedule(
        dayOfWeek = day,
        dayLabel = ExtracurricularSchedule.dayLabel(day),
        startTime = start,
        endTime = end,
        location = "Lapangan Basket",
    )

private fun club(id: String, title: String, advisor: String?, days: List<Int>) = Extracurricular(
    id = id,
    slug = title.lowercase().replace(' ', '-'),
    title = title,
    shortDescription = "Latihan rutin, turnamen antar sekolah, dan pembinaan tim inti.",
    imageUrl = null,
    advisorName = advisor,
    advisorPhotoUrl = null,
    schedules = days.map { schedule(it) },
)

private val catalogue = listOf(
    club("1", "Bola Basket", "Andi Prasetyo, S.Pd.", listOf(1, 4)),
    club("2", "Robotik dan Kecerdasan Buatan", "Rina Kusuma, M.Kom.", listOf(3, 6)),
    club("3", "Paskibra", null, emptyList()),
    club("4", "Palang Merah Remaja", "Sri Wahyuni, S.Kep.", listOf(2, 5)),
    club("5", "Karya Ilmiah Remaja", "Budi Santoso, M.Pd.", listOf(3)),
    club("6", "Teater dan Seni Peran", "Dewi Lestari, S.Sn.", listOf(6)),
)

@AdaptivePreviews
@Composable
private fun ExtracurricularListContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExtracurricularListContent(
            uiState = ExtracurricularListUiState(all = catalogue),
            onQueryChange = {},
            onRefresh = {},
            onBack = {},
            onOpenDetail = { _, _ -> },
            onRetry = {},
        )
    }
}

@AdaptivePreviews
@Composable
private fun ExtracurricularListLoadingPreview() {
    CoreAppTheme(darkTheme = false) {
        ExtracurricularListContent(
            uiState = ExtracurricularListUiState(isLoading = true),
            onQueryChange = {},
            onRefresh = {},
            onBack = {},
            onOpenDetail = { _, _ -> },
            onRetry = {},
        )
    }
}

private fun member(name: String, role: ExtracurricularRole) = ExtracurricularMember(
    id = name,
    userId = name,
    name = name,
    role = role,
    roleLabel = null,
    photoUrl = null,
    status = MemberStatus.APPROVED,
    rejectionNote = null,
)

private val basketDetail = ExtracurricularDetail(
    id = "1",
    slug = "bola-basket",
    title = "Bola Basket",
    shortDescription = "Latihan rutin, turnamen antar sekolah, dan pembinaan tim inti.",
    contentHtml = "<p>Ekstrakurikuler Bola Basket membina siswa dari dasar sampai tim inti " +
        "sekolah. Latihan mencakup teknik dribbling, shooting, dan strategi pertandingan, " +
        "ditutup dengan sesi pertandingan internal setiap akhir bulan.</p>",
    visionHtml = "<p>Menjadi tim basket sekolah yang diperhitungkan di tingkat provinsi.</p>",
    missionHtml = "<ul><li>Latihan disiplin dua kali sepekan</li><li>Mengikuti minimal tiga " +
        "turnamen setiap tahun</li></ul>",
    imageUrl = null,
    imageKey = null,
    isPublished = true,
    registrationUrl = null,
    contactPhone = "0541-123456",
    contactEmail = "basket@sman1samarinda.sch.id",
    instagramUrl = "https://instagram.invalid/basket",
    whatsappUrl = null,
    youtubeUrl = null,
    facebookUrl = null,
    advisorId = null,
    advisorName = "Andi Prasetyo, S.Pd.",
    advisorPhotoUrl = null,
    schedules = listOf(schedule(1), schedule(4)),
    programs = listOf(
        ExtracurricularProgram(
            title = "Kompetisi Antar Kelas",
            description = "Turnamen internal setiap awal semester untuk menjaring pemain baru.",
            imageUrl = null,
        ),
        ExtracurricularProgram(
            title = "Pemusatan Latihan",
            description = "Latihan intensif dua pekan sebelum kejuaraan provinsi.",
            imageUrl = null,
        ),
    ),
    members = listOf(
        member("Nadia Putri", ExtracurricularRole.HEAD),
        member("Rafi Adhitama", ExtracurricularRole.MEMBER),
        member("Bagas Nugroho", ExtracurricularRole.MEMBER),
        member("Salsa Ramadhani", ExtracurricularRole.MEMBER),
    ),
    faqs = listOf(
        ExtracurricularFaq(
            question = "Apakah harus sudah bisa bermain basket?",
            answer = "Tidak. Latihan dimulai dari teknik dasar, jadi pemula tetap diterima.",
        ),
        ExtracurricularFaq(
            question = "Perlu membawa peralatan sendiri?",
            answer = "Sekolah menyediakan bola. Bawa sepatu olahraga dan pakaian latihan.",
        ),
    ),
)

/** A student who has not applied yet, so the join bar carries the primary action. */
@AdaptivePreviews
@Composable
private fun ExtracurricularDetailContentPreview() {
    CoreAppTheme(darkTheme = false) {
        ExtracurricularDetailContent(
            uiState = ExtracurricularDetailUiState(detail = basketDetail, canJoin = true),
            onBack = {},
            onApplyClick = {},
            onConfirmApply = {},
            onDismissConfirm = {},
            onRetry = {},
            onManageClick = {},
        )
    }
}

/** A turned-down application: the advisor's note and the way back in are both in the bottom bar. */
@AdaptivePreviews
@Composable
private fun ExtracurricularDetailRejectedPreview() {
    CoreAppTheme(darkTheme = false) {
        ExtracurricularDetailContent(
            uiState = ExtracurricularDetailUiState(
                detail = basketDetail,
                canJoin = true,
                joinState = JoinState.Rejected,
                rejectionNote = "Kuota tim inti sudah penuh semester ini. Ajukan lagi setelah " +
                    "seleksi berikutnya dibuka.",
            ),
            onBack = {},
            onApplyClick = {},
            onConfirmApply = {},
            onDismissConfirm = {},
            onRetry = {},
            onManageClick = {},
        )
    }
}
