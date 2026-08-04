package com.android.feature.extracurricular.ui.manage

import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularFaq
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.MemberStatus

enum class ManageTab(val label: String) {
    MEMBERS("Anggota"),
    ACTIVITIES("Kegiatan"),
    PROFILE("Profil"),
}

/** Which image an upload is for, so one progress flag can serve both pickers. */
enum class ImageTarget { BANNER, PROGRAM }

data class ExtracurricularManageUiState(
    val isLoading: Boolean = false,
    val club: ExtracurricularDetail? = null,
    val error: String? = null,
    val tab: ManageTab = ManageTab.MEMBERS,

    /**
     * The membership row a write is in flight for. Row-scoped rather than screen-scoped so
     * approving one applicant does not freeze the buttons next to all the others.
     */
    val busyMemberId: String? = null,

    /**
     * The club as it is being edited. Held apart from [club] because it is edited for a while and
     * only then sent: [club] stays the server's answer, and this is the draft laid over it.
     */
    val draft: ExtracurricularDraft? = null,
    val isSaving: Boolean = false,
    val uploading: ImageTarget? = null,

    val dialog: ManageDialog? = null,
    val isDialogSubmitting: Boolean = false,
) {
    val pendingMembers: List<ExtracurricularMember>
        get() = club?.members.orEmpty().filter { it.status == MemberStatus.PENDING }

    val approvedMembers: List<ExtracurricularMember>
        get() = club?.members.orEmpty().filter { it.status == MemberStatus.APPROVED }

    /**
     * Turned-down applicants. Shown because the advisor is the only one who can see why each was
     * refused — the applicants themselves may re-apply whenever they like, so this is a record
     * rather than a gate.
     */
    val rejectedMembers: List<ExtracurricularMember>
        get() = club?.members.orEmpty().filter { it.status == MemberStatus.REJECTED }

    val schedules: List<ExtracurricularSchedule> get() = draft?.schedules.orEmpty()
    val programs: List<ExtracurricularProgram> get() = draft?.programs.orEmpty()
    val faqs: List<ExtracurricularFaq> get() = draft?.faqs.orEmpty()

    /** True once the draft has drifted from the record it was built from. */
    val hasUnsavedChanges: Boolean
        get() = club != null && draft != null && draft != ExtracurricularDraft.from(club)

    val showError: Boolean get() = !isLoading && club == null && error != null

    /** No edit may start while a save is in flight — the request already carries a snapshot. */
    val isEditable: Boolean get() = !isSaving && uploading == null
}

/**
 * One at a time — this screen never has two of these open at once, so the form each one is
 * carrying can live in the state beside it rather than in the composable that draws it.
 */
sealed interface ManageDialog {
    data class Reject(val member: ExtracurricularMember, val note: String = "", val error: String? = null) :
        ManageDialog

    data class RemoveMember(val member: ExtracurricularMember) : ManageDialog
    data class EditRole(val member: ExtracurricularMember, val draft: MemberDraft) : ManageDialog
    data class AddMember(val draft: MemberDraft = MemberDraft()) : ManageDialog

    /** [index] null = a new entry; otherwise the position being rewritten. */
    data class EditSchedule(val index: Int?, val draft: ScheduleDraft) : ManageDialog
    data class EditProgram(val index: Int?, val draft: ProgramDraft) : ManageDialog
    data class EditFaq(val index: Int?, val draft: FaqDraft) : ManageDialog

    /**
     * Whether this dialog still has something to act on after a reload. A member-shaped dialog
     * whose row has left the record — settled by another pembina, or removed — can only fail from
     * here, so it is dismissed rather than left to 404 on every attempt.
     */
    fun survives(club: ExtracurricularDetail): Boolean {
        val memberId = when (this) {
            is Reject -> member.id
            is RemoveMember -> member.id
            is EditRole -> member.id
            else -> return true
        }
        return memberId == null || club.members.any { it.id == memberId }
    }
}

/**
 * The server's own length caps, mirrored so an overrun is caught in the sheet the user is looking
 * at. Left unchecked they come back as a 400 whose top-level message is English boilerplate.
 */
object FieldLimits {
    const val TITLE_MIN = 3
    const val TITLE = 255
    const val SHORT_DESCRIPTION = 500
    const val MEMBER_NAME = 255
    const val ROLE_LABEL = 100
    const val REVIEW_NOTE = 1000
    const val PROGRAM_TITLE = 255
    const val PROGRAM_DESCRIPTION = 2000
    const val LOCATION = 255
    const val QUESTION = 500
    const val ANSWER = 5000
    const val CONTACT_PHONE = 32
    const val CONTACT_EMAIL = 255
    const val URL = 2048
}

data class ScheduleDraft(
    val dayOfWeek: Int = 1,
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val error: String? = null,
) {
    fun validate(): ScheduleDraft = copy(
        error = when {
            startTime.isBlank() || endTime.isBlank() -> "Jam mulai dan jam selesai wajib diisi"
            // "HH:mm" compares lexically, which is the same check the server makes.
            endTime <= startTime -> "Jam selesai harus setelah jam mulai"
            location.trim().length > FieldLimits.LOCATION ->
                "Lokasi maksimal ${FieldLimits.LOCATION} karakter"
            else -> null
        }
    )

    fun toSchedule(): ExtracurricularSchedule = ExtracurricularSchedule(
        dayOfWeek = dayOfWeek,
        dayLabel = ExtracurricularSchedule.dayLabel(dayOfWeek),
        startTime = startTime,
        endTime = endTime,
        location = location.trim().takeIf { it.isNotBlank() },
    )

    companion object {
        fun from(schedule: ExtracurricularSchedule) = ScheduleDraft(
            dayOfWeek = schedule.dayOfWeek,
            startTime = schedule.startTime,
            endTime = schedule.endTime,
            location = schedule.location.orEmpty(),
        )
    }
}

data class ProgramDraft(
    val title: String = "",
    val description: String = "",
    /** Storage key of the program's picture, carried through untouched unless a new one is picked. */
    val imageKey: String? = null,
    /** What to render as the picture: the CDN URL from the record, or a just-picked local file. */
    val imageUrl: String? = null,
    val error: String? = null,
) {
    fun validate(): ProgramDraft = copy(
        error = when {
            title.isBlank() -> "Judul program wajib diisi"
            title.trim().length > FieldLimits.PROGRAM_TITLE ->
                "Judul maksimal ${FieldLimits.PROGRAM_TITLE} karakter"
            description.trim().length > FieldLimits.PROGRAM_DESCRIPTION ->
                "Deskripsi maksimal ${FieldLimits.PROGRAM_DESCRIPTION} karakter"
            else -> null
        }
    )

    fun toProgram(): ExtracurricularProgram = ExtracurricularProgram(
        title = title.trim(),
        description = description.trim().takeIf { it.isNotBlank() },
        imageUrl = imageUrl,
        imageKey = imageKey,
    )

    companion object {
        fun from(program: ExtracurricularProgram) = ProgramDraft(
            title = program.title,
            description = program.description.orEmpty(),
            imageKey = program.imageKey,
            imageUrl = program.imageUrl,
        )
    }
}

data class FaqDraft(
    val question: String = "",
    val answer: String = "",
    val error: String? = null,
) {
    fun validate(): FaqDraft = copy(
        error = when {
            question.isBlank() -> "Pertanyaan wajib diisi"
            answer.isBlank() -> "Jawaban wajib diisi"
            question.trim().length > FieldLimits.QUESTION ->
                "Pertanyaan maksimal ${FieldLimits.QUESTION} karakter"
            answer.trim().length > FieldLimits.ANSWER ->
                "Jawaban maksimal ${FieldLimits.ANSWER} karakter"
            else -> null
        }
    )

    fun toFaq(): ExtracurricularFaq = ExtracurricularFaq(
        question = question.trim(),
        answer = answer.trim(),
    )

    companion object {
        fun from(faq: ExtracurricularFaq) = FaqDraft(question = faq.question, answer = faq.answer)
    }
}

/** The form behind both "Tambah Anggota" and "Ubah Peran". */
data class MemberDraft(
    val name: String = "",
    val role: ExtracurricularRole = ExtracurricularRole.MEMBER,
    val roleLabel: String = "",
    val error: String? = null,
)

sealed interface ExtracurricularManageEffect {
    data class ShowToast(val message: String, val isError: Boolean = false) : ExtracurricularManageEffect
}
