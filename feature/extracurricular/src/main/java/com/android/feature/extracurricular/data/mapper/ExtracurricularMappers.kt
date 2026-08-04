package com.android.feature.extracurricular.data.mapper

import com.android.core.common.Constant
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularDetailDto
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularItemDto
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularListResponse
import com.android.feature.extracurricular.data.remote.dto.ExtracurricularMembershipListResponse
import com.android.feature.extracurricular.data.remote.dto.FaqDto
import com.android.feature.extracurricular.data.remote.dto.MemberDto
import com.android.feature.extracurricular.data.remote.dto.MembershipItemDto
import com.android.feature.extracurricular.data.remote.dto.ProgramDto
import com.android.feature.extracurricular.data.remote.dto.ScheduleDto
import com.android.feature.extracurricular.domain.model.Extracurricular
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularFaq
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularMembership
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.MemberStatus

/** Dto -> domain. All nullability is absorbed here so the domain stays null-free. */
object ExtracurricularMappers {

    fun toDomainList(response: ExtracurricularListResponse): List<Extracurricular> =
        response.result?.mapNotNull { it.toDomain() } ?: emptyList()

    fun toMembershipList(response: ExtracurricularMembershipListResponse): List<ExtracurricularMembership> =
        response.result?.mapNotNull { it?.toDomain() } ?: emptyList()

    private fun MembershipItemDto.toDomain(): ExtracurricularMembership? {
        // Keyed by club: a membership we cannot attach to a club tells the UI nothing.
        val clubId = extracurricular?.id ?: return null
        return ExtracurricularMembership(
            extracurricularId = clubId,
            status = MemberStatus.fromApiKey(status),
            rejectionNote = rejectionNote?.takeIf { it.isNotBlank() },
        )
    }

    private fun ExtracurricularItemDto.toDomain(): Extracurricular? {
        val safeId = id ?: return null
        val safeSlug = slug ?: return null
        return Extracurricular(
            id = safeId,
            slug = safeSlug,
            title = title.orEmpty(),
            shortDescription = shortDescription.orEmpty(),
            imageUrl = imageUrl.toAssetUrl(),
            advisorName = advisor?.name?.takeIf { it.isNotBlank() },
            advisorPhotoUrl = advisor?.photoUrl.toAssetUrl(),
            schedules = schedules?.mapNotNull { it?.toDomain() } ?: emptyList(),
        )
    }

    fun toDomain(dto: ExtracurricularDetailDto): ExtracurricularDetail =
        ExtracurricularDetail(
            id = dto.id.orEmpty(),
            slug = dto.slug.orEmpty(),
            title = dto.title.orEmpty(),
            shortDescription = dto.shortDescription.orEmpty(),
            contentHtml = dto.contentHtml.orEmpty(),
            visionHtml = dto.visionHtml?.takeIf { it.isNotBlank() },
            missionHtml = dto.missionHtml?.takeIf { it.isNotBlank() },
            imageUrl = dto.imageUrl.toAssetUrl(),
            registrationUrl = dto.registrationUrl?.takeIf { it.isNotBlank() },
            contactPhone = dto.contactPhone?.takeIf { it.isNotBlank() },
            contactEmail = dto.contactEmail?.takeIf { it.isNotBlank() },
            instagramUrl = dto.instagramUrl?.takeIf { it.isNotBlank() },
            whatsappUrl = dto.whatsappUrl?.takeIf { it.isNotBlank() },
            youtubeUrl = dto.youtubeUrl?.takeIf { it.isNotBlank() },
            facebookUrl = dto.facebookUrl?.takeIf { it.isNotBlank() },
            advisorName = dto.advisor?.name.orEmpty(),
            advisorPhotoUrl = dto.advisor?.photoUrl.toAssetUrl(),
            schedules = dto.schedules?.mapNotNull { it?.toDomain() } ?: emptyList(),
            programs = dto.programs?.mapNotNull { it?.toDomain() } ?: emptyList(),
            members = dto.members?.mapNotNull { it?.toDomain() } ?: emptyList(),
            faqs = dto.faqs?.mapNotNull { it?.toDomain() } ?: emptyList(),
        )

    private fun MemberDto.toDomain(): ExtracurricularMember? {
        val safeName = name?.takeIf { it.isNotBlank() } ?: return null
        // The advisor's record lists everyone who ever applied. Only the approved ones are members
        // of the club; the rest belong to a review queue this screen does not have.
        if (status != null && MemberStatus.fromApiKey(status) != MemberStatus.APPROVED) return null
        return ExtracurricularMember(
            name = safeName,
            role = ExtracurricularRole.fromApiKey(role),
            roleLabel = roleLabel?.takeIf { it.isNotBlank() },
            photoUrl = photoUrl.toAssetUrl(),
        )
    }

    private fun ScheduleDto.toDomain(): ExtracurricularSchedule? {
        val day = dayOfWeek ?: return null
        return ExtracurricularSchedule(
            dayOfWeek = day,
            dayLabel = dayLabel(day),
            startTime = startTime.orEmpty(),
            endTime = endTime.orEmpty(),
            location = location?.takeIf { it.isNotBlank() },
        )
    }

    private fun ProgramDto.toDomain(): ExtracurricularProgram? {
        val safeTitle = title?.takeIf { it.isNotBlank() } ?: return null
        return ExtracurricularProgram(
            title = safeTitle,
            description = description?.takeIf { it.isNotBlank() },
            imageUrl = imageUrl.toAssetUrl(),
        )
    }

    private fun FaqDto.toDomain(): ExtracurricularFaq? {
        val q = question?.takeIf { it.isNotBlank() } ?: return null
        val a = answer?.takeIf { it.isNotBlank() } ?: return null
        return ExtracurricularFaq(question = q, answer = a)
    }

    private fun String?.toAssetUrl(): String? =
        this?.takeIf { it.isNotBlank() }?.let { Constant.getAssetUrl(it) }

    private fun dayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Senin"
        2 -> "Selasa"
        3 -> "Rabu"
        4 -> "Kamis"
        5 -> "Jumat"
        6 -> "Sabtu"
        7 -> "Minggu"
        else -> "-"
    }
}
