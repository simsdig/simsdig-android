package com.android.feature.extracurricular.domain.model

data class ExtracurricularDetail(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val contentHtml: String,
    val visionHtml: String?,
    val missionHtml: String?,
    val imageUrl: String?,
    val imageKey: String?,
    val isPublished: Boolean,
    val registrationUrl: String?,
    val contactPhone: String?,
    val contactEmail: String?,
    val instagramUrl: String?,
    val whatsappUrl: String?,
    val youtubeUrl: String?,
    val facebookUrl: String?,
    /** Null on the student projection means unknown, never nobody's; the management surface stays shut. */
    val advisorId: String?,
    val advisorName: String,
    val advisorPhotoUrl: String?,
    val schedules: List<ExtracurricularSchedule>,
    val programs: List<ExtracurricularProgram>,
    val members: List<ExtracurricularMember>,
    val faqs: List<ExtracurricularFaq>,
) {
    val approvedMembers: List<ExtracurricularMember>
        get() = members.filter { it.status == MemberStatus.APPROVED }

    val hasContact: Boolean
        get() = !contactPhone.isNullOrBlank() || !contactEmail.isNullOrBlank() ||
            !instagramUrl.isNullOrBlank() || !whatsappUrl.isNullOrBlank() ||
            !youtubeUrl.isNullOrBlank() || !facebookUrl.isNullOrBlank()
}

data class ExtracurricularMember(
    val id: String?,
    val userId: String?,
    val name: String,
    val role: ExtracurricularRole,
    val roleLabel: String?,
    val photoUrl: String?,
    val status: MemberStatus,
    val rejectionNote: String?,
) {
    val displayRole: String get() = roleLabel?.takeIf { it.isNotBlank() } ?: role.label
}

data class ExtracurricularSchedule(
    val dayOfWeek: Int,
    val dayLabel: String,
    val startTime: String,
    val endTime: String,
    val location: String?,
) {
    companion object {
        val DAYS: List<Pair<Int, String>> = listOf(
            1 to "Senin",
            2 to "Selasa",
            3 to "Rabu",
            4 to "Kamis",
            5 to "Jumat",
            6 to "Sabtu",
            7 to "Minggu",
        )

        fun dayLabel(dayOfWeek: Int): String = DAYS.firstOrNull { it.first == dayOfWeek }?.second ?: "-"
    }
}

data class ExtracurricularProgram(
    val title: String,
    val description: String?,
    val imageUrl: String?,
    /** Raw storage key kept beside the URL; the server prefixes the CDN host, so a saved URL would be doubled. */
    val imageKey: String? = null,
)

data class ExtracurricularFaq(
    val question: String,
    val answer: String,
)

data class ExtracurricularDraft(
    val title: String,
    val shortDescription: String,
    val isPublished: Boolean,
    val imageKey: String?,
    val imageUrl: String?,
    val registrationUrl: String?,
    val contactPhone: String?,
    val contactEmail: String?,
    val instagramUrl: String?,
    val whatsappUrl: String?,
    val youtubeUrl: String?,
    val facebookUrl: String?,
    val schedules: List<ExtracurricularSchedule>,
    val programs: List<ExtracurricularProgram>,
    val faqs: List<ExtracurricularFaq>,
) {
    companion object {
        fun from(detail: ExtracurricularDetail) = ExtracurricularDraft(
            title = detail.title,
            shortDescription = detail.shortDescription,
            isPublished = detail.isPublished,
            imageKey = detail.imageKey,
            imageUrl = detail.imageUrl,
            registrationUrl = detail.registrationUrl,
            contactPhone = detail.contactPhone,
            contactEmail = detail.contactEmail,
            instagramUrl = detail.instagramUrl,
            whatsappUrl = detail.whatsappUrl,
            youtubeUrl = detail.youtubeUrl,
            facebookUrl = detail.facebookUrl,
            schedules = detail.schedules,
            programs = detail.programs,
            faqs = detail.faqs,
        )
    }
}
