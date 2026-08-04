package com.android.feature.extracurricular.domain.model

/** Halaman lengkap satu ekstrakurikuler. */
data class ExtracurricularDetail(
    val id: String,
    val slug: String,
    val title: String,
    val shortDescription: String,
    val contentHtml: String,
    val visionHtml: String?,
    val missionHtml: String?,
    val imageUrl: String?,
    /** The banner's storage key, for the same round-trip reason as [ExtracurricularProgram.imageKey]. */
    val imageKey: String?,
    /** False when the club is still a DRAFT — invisible to students, and unable to accept a join. */
    val isPublished: Boolean,
    val registrationUrl: String?,
    val contactPhone: String?,
    val contactEmail: String?,
    val instagramUrl: String?,
    val whatsappUrl: String?,
    val youtubeUrl: String?,
    val facebookUrl: String?,
    /**
     * Whose club this is. Null on the student projection, which never says — so a null means
     * "unknown", never "nobody's", and the management surface stays shut rather than guessing.
     */
    val advisorId: String?,
    val advisorName: String,
    val advisorPhotoUrl: String?,
    val schedules: List<ExtracurricularSchedule>,
    val programs: List<ExtracurricularProgram>,
    /**
     * Every membership row the record carried, in whatever state. The student routes only ever
     * return approved ones; the advisor's record returns the review queue as well, which is the
     * whole point of the management screen — so the filtering belongs at the screen that displays
     * them, not here.
     */
    val members: List<ExtracurricularMember>,
    val faqs: List<ExtracurricularFaq>,
) {
    /** The club's actual members — the only ones a reader outside the review queue should see. */
    val approvedMembers: List<ExtracurricularMember>
        get() = members.filter { it.status == MemberStatus.APPROVED }

    val hasContact: Boolean
        get() = !contactPhone.isNullOrBlank() || !contactEmail.isNullOrBlank() ||
            !instagramUrl.isNullOrBlank() || !whatsappUrl.isNullOrBlank() ||
            !youtubeUrl.isNullOrBlank() || !facebookUrl.isNullOrBlank()
}

data class ExtracurricularMember(
    /**
     * The membership row's id, which every write is addressed to. Null on the student projection,
     * which does not expose one — a row without it can be shown but not acted on.
     */
    val id: String?,
    /** The account behind the row, when the member has one. Null for an external member. */
    val userId: String?,
    val name: String,
    val role: ExtracurricularRole,
    val roleLabel: String?,
    val photoUrl: String?,
    val status: MemberStatus,
    /** Why the application was turned down, when it was and the advisor said. */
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
        /** 1 = Senin … 7 = Minggu, the range the club schedule's `dayOfWeek` is validated against. */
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
    /**
     * The storage key exactly as stored, kept beside the display URL so an untouched program can be
     * written back unchanged. The server prefixes the CDN host itself, so a saved URL would come
     * back doubled. Null when the record handed over a resolved URL instead (the student
     * projection), which is also the only case where nothing here is editable.
     */
    val imageKey: String? = null,
)

data class ExtracurricularFaq(
    val question: String,
    val answer: String,
)

/**
 * The club as the pembina is editing it — every field this app lets them change, and nothing else.
 *
 * Deliberately absent: the rich-text `tentang`, `visi` and `misi`. Each is stored twice, as
 * sanitized HTML and as the document the web editor reads, and writing one without the other
 * leaves the next web edit loading a stale copy and overwriting what was typed here. Without a
 * rich-text editor to keep both in step, the honest thing is to show them and leave them alone.
 *
 * `advisorId` is absent for a different reason: only an admin may hand a club to someone else
 * (`EXTRACURRICULAR_ADVISOR_CHANGE_FORBIDDEN`), and there is no directory here to pick from.
 */
data class ExtracurricularDraft(
    val title: String,
    val shortDescription: String,
    val isPublished: Boolean,
    /** Storage key, never a URL — see [ExtracurricularProgram.imageKey]. Null = no banner. */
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
