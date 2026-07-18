package com.android.feature.extracurricular.domain.model

/** Halaman lengkap satu ekstrakurikuler (proyeksi publik: hanya anggota APPROVED). */
data class ExtracurricularDetail(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val contentHtml: String,
    val visionHtml: String?,
    val missionHtml: String?,
    val imageUrl: String?,
    val registrationUrl: String?,
    val contactPhone: String?,
    val contactEmail: String?,
    val instagramUrl: String?,
    val whatsappUrl: String?,
    val youtubeUrl: String?,
    val facebookUrl: String?,
    val advisorName: String,
    val advisorPhotoUrl: String?,
    val schedules: List<ExtracurricularSchedule>,
    val programs: List<ExtracurricularProgram>,
    val members: List<ExtracurricularMember>,
    val faqs: List<ExtracurricularFaq>,
) {
    val hasContact: Boolean
        get() = !contactPhone.isNullOrBlank() || !contactEmail.isNullOrBlank() ||
            !instagramUrl.isNullOrBlank() || !whatsappUrl.isNullOrBlank() ||
            !youtubeUrl.isNullOrBlank() || !facebookUrl.isNullOrBlank()
}

data class ExtracurricularMember(
    val name: String,
    val role: ExtracurricularRole,
    val roleLabel: String?,
    val photoUrl: String?,
) {
    val displayRole: String get() = roleLabel?.takeIf { it.isNotBlank() } ?: role.label
}

data class ExtracurricularSchedule(
    val dayOfWeek: Int,
    val dayLabel: String,
    val startTime: String,
    val endTime: String,
    val location: String?,
)

data class ExtracurricularProgram(
    val title: String,
    val description: String?,
    val imageUrl: String?,
)

data class ExtracurricularFaq(
    val question: String,
    val answer: String,
)
