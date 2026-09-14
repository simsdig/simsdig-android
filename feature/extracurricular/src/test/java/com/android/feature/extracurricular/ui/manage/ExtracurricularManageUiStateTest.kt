package com.android.feature.extracurricular.ui.manage

import com.android.feature.extracurricular.club
import com.android.feature.extracurricular.draftOf
import com.android.feature.extracurricular.faq
import com.android.feature.extracurricular.member
import com.android.feature.extracurricular.program
import com.android.feature.extracurricular.schedule
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularRole
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.domain.model.MemberStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The manage screen's derived state, and the four little forms behind its dialogs.
 *
 * These are the cheapest things in the module to get wrong and the most expensive to notice: a
 * predicate that answers the wrong way does not draw a wrong pixel, it draws a button the pembina
 * cannot use, and a validator that measures the wrong string sends a request the server refuses
 * with English boilerplate.
 */
class ExtracurricularManageUiStateTest {

    private val pending = member(id = "m-1", name = "Budi", status = MemberStatus.PENDING)
    private val approved = member(id = "m-2", name = "Sari", status = MemberStatus.APPROVED)
    private val rejected = member(
        id = "m-3",
        name = "Andi",
        status = MemberStatus.REJECTED,
        rejectionNote = "Kuota penuh",
    )

    private fun state(
        club: ExtracurricularDetail? = null,
        draft: ExtracurricularDraft? = null,
        isLoading: Boolean = false,
        error: String? = null,
        isSaving: Boolean = false,
        uploading: ImageTarget? = null,
    ) = ExtracurricularManageUiState(
        isLoading = isLoading,
        club = club,
        error = error,
        draft = draft,
        isSaving = isSaving,
        uploading = uploading,
    )

    // ---------- the roster ----------

    @Test
    fun `the roster is split three ways by status`() {
        val ui = state(club = club(members = listOf(pending, approved, rejected)))

        assertEquals(listOf("Budi"), ui.pendingMembers.map { it.name })
        assertEquals(listOf("Sari"), ui.approvedMembers.map { it.name })
        assertEquals(listOf("Andi"), ui.rejectedMembers.map { it.name })
    }

    /** A club that has not loaded has no roster, rather than a null one to guard against. */
    @Test
    fun `an unloaded club has three empty lists`() {
        val ui = state()

        assertTrue(ui.pendingMembers.isEmpty())
        assertTrue(ui.approvedMembers.isEmpty())
        assertTrue(ui.rejectedMembers.isEmpty())
        assertTrue(ui.schedules.isEmpty())
        assertTrue(ui.programs.isEmpty())
        assertTrue(ui.faqs.isEmpty())
    }

    @Test
    fun `the three editable lists are read off the draft, not off the record`() {
        val record = club(schedules = listOf(schedule()), programs = listOf(program()), faqs = listOf(faq()))
        val ui = state(club = record, draft = draftOf(record).copy(schedules = emptyList()))

        assertTrue("the draft is what the editor is looking at", ui.schedules.isEmpty())
        assertEquals(1, ui.programs.size)
        assertEquals(1, ui.faqs.size)
    }

    /**
     * The record's own two derived fields, both read by this screen: the roster shows a member's
     * custom title where they have one, and the contact block is drawn only when there is something
     * in it — a club with every link empty would otherwise render an empty card.
     */
    @Test
    fun `a member is titled by their label where they have one`() {
        assertEquals("Ketua", member(role = ExtracurricularRole.HEAD).displayRole)
        assertEquals("Kapten", member(role = ExtracurricularRole.HEAD, roleLabel = "Kapten").displayRole)
        assertEquals("Anggota", member(roleLabel = "   ").displayRole)
    }

    @Test
    fun `the contact block is drawn only when there is a contact in it`() {
        val bare = club(
            contactPhone = null,
            contactEmail = null,
            instagramUrl = null,
            whatsappUrl = null,
            youtubeUrl = null,
            facebookUrl = null,
        )

        assertFalse(bare.hasContact)
        assertFalse("a blank link is not a link", bare.copy(whatsappUrl = "   ").hasContact)
        assertTrue(bare.copy(contactPhone = "08120000000").hasContact)
        assertTrue(bare.copy(youtubeUrl = "https://youtube.com/@basket").hasContact)
        assertTrue(club().hasContact)
    }

    @Test
    fun `the record hands the roster over whole, and names the approved half itself`() {
        val record = club(members = listOf(pending, approved, rejected))

        assertEquals(3, record.members.size)
        assertEquals(listOf("Sari"), record.approvedMembers.map { it.name })
    }

    // ---------- hasUnsavedChanges / isEditable / showError ----------

    @Test
    fun `a draft rebuilt from the record it came from is not a change`() {
        val record = club()

        assertFalse(state(club = record, draft = draftOf(record)).hasUnsavedChanges)
    }

    @Test
    fun `one edited field is enough to count as unsaved`() {
        val record = club()

        assertTrue(state(club = record, draft = draftOf(record).copy(title = "Basket Putri")).hasUnsavedChanges)
    }

    /**
     * The comparison rebuilds `ExtracurricularDraft.from(club)` on every read, so a nested row that
     * was edited in place counts just as much as a scalar.
     */
    @Test
    fun `an edited nested row counts as unsaved too`() {
        val record = club(faqs = listOf(faq()))
        val edited = draftOf(record).copy(faqs = listOf(faq(answer = "Kelas X dan XI.")))

        assertTrue(state(club = record, draft = edited).hasUnsavedChanges)
    }

    @Test
    fun `nothing is unsaved before the record or the draft exists`() {
        assertFalse(state(club = club(), draft = null).hasUnsavedChanges)
        assertFalse(state(club = null, draft = draftOf()).hasUnsavedChanges)
    }

    /** No edit may start while a save is in flight — the request already carries a snapshot. */
    @Test
    fun `a save or an upload closes the form`() {
        assertTrue(state().isEditable)
        assertFalse(state(isSaving = true).isEditable)
        assertFalse(state(uploading = ImageTarget.BANNER).isEditable)
        assertFalse(state(uploading = ImageTarget.PROGRAM).isEditable)
    }

    /** The error card only replaces the screen; a failed refetch behind a loaded club is a toast. */
    @Test
    fun `the error card is only for a screen with nothing on it`() {
        assertTrue(state(error = "Gagal memuat").showError)
        assertFalse("still loading", state(error = "Gagal memuat", isLoading = true).showError)
        assertFalse("the record is on screen", state(club = club(), error = "Gagal memuat").showError)
        assertFalse("no error at all", state().showError)
    }

    // ---------- ManageDialog.survives ----------

    @Test
    fun `a member-shaped dialog goes with the member it was about`() {
        val record = club(members = listOf(pending))

        assertTrue(ManageDialog.Reject(pending).survives(record))
        assertTrue(ManageDialog.RemoveMember(pending).survives(record))
        assertTrue(ManageDialog.EditRole(pending, MemberDraft(name = "Budi")).survives(record))

        val without = club(members = listOf(approved))
        assertFalse(ManageDialog.Reject(pending).survives(without))
        assertFalse(ManageDialog.RemoveMember(pending).survives(without))
        assertFalse(ManageDialog.EditRole(pending, MemberDraft(name = "Budi")).survives(without))
    }

    /**
     * A row with no id was never addressable in the first place, so its dialog has nothing to be
     * dropped for — the write refuses on its own with a clearer message than a vanished form.
     */
    @Test
    fun `a dialog about a row that never had an id is left alone`() {
        val idless = member(id = null)

        assertTrue(ManageDialog.Reject(idless).survives(club(members = emptyList())))
    }

    @Test
    fun `the list editors and the add form survive any reload`() {
        val empty = club(members = emptyList())

        assertTrue(ManageDialog.AddMember().survives(empty))
        assertTrue(ManageDialog.EditSchedule(index = 3, draft = ScheduleDraft()).survives(empty))
        assertTrue(ManageDialog.EditProgram(index = null, draft = ProgramDraft()).survives(empty))
        assertTrue(ManageDialog.EditFaq(index = 0, draft = FaqDraft()).survives(empty))
    }

    // ---------- ScheduleDraft ----------

    @Test
    fun `a schedule with no times is refused before anything else`() {
        assertEquals(
            "Jam mulai dan jam selesai wajib diisi",
            ScheduleDraft(startTime = "", endTime = "17:00").validate().error,
        )
        assertEquals(
            "Jam mulai dan jam selesai wajib diisi",
            ScheduleDraft(startTime = "15:00", endTime = "   ").validate().error,
        )
    }

    @Test
    fun `a schedule that ends before or when it starts is refused`() {
        assertEquals(
            "Jam selesai harus setelah jam mulai",
            ScheduleDraft(startTime = "17:00", endTime = "15:00").validate().error,
        )
        assertEquals(
            "Jam selesai harus setelah jam mulai",
            ScheduleDraft(startTime = "15:00", endTime = "15:00").validate().error,
        )
    }

    /**
     * The comparison is lexical on the raw strings and never checks the format, which is the same
     * check the server makes — so an hour written without its leading zero sorts after every padded
     * one, and a perfectly sensible 9:00–10:00 is refused. Pinned because it is a real refusal a
     * pembina can hit, not a hypothetical one.
     */
    @Test
    fun `an unpadded hour is rejected, because the times are compared as text`() {
        assertEquals(
            "Jam selesai harus setelah jam mulai",
            ScheduleDraft(startTime = "9:00", endTime = "10:00").validate().error,
        )
        assertNull(
            "the same window written HH:mm is accepted",
            ScheduleDraft(startTime = "09:00", endTime = "10:00").validate().error,
        )
    }

    @Test
    fun `a schedule location is capped at the server's own limit`() {
        val long = "G".repeat(FieldLimits.LOCATION + 1)

        assertEquals(
            "Lokasi maksimal ${FieldLimits.LOCATION} karakter",
            ScheduleDraft(startTime = "15:00", endTime = "17:00", location = long).validate().error,
        )
        assertNull(
            ScheduleDraft(startTime = "15:00", endTime = "17:00", location = "G".repeat(FieldLimits.LOCATION))
                .validate().error,
        )
    }

    /**
     * `dayOfWeek` is 1-based here — `ExtracurricularSchedule.DAYS` runs 1 = Senin to 7 = Minggu —
     * where `:feature:jadwal` reads 0 as Minggu. The draft's default is 1, so a schedule added
     * without touching the picker is a Monday, and 0 is not a day at all.
     */
    @Test
    fun `the day picker is one-based, and zero is not a day`() {
        assertEquals(1, ScheduleDraft().dayOfWeek)
        assertEquals("-", ExtracurricularSchedule.dayLabel(0))
        assertEquals("Senin", ExtracurricularSchedule.dayLabel(1))
        assertEquals("Minggu", ExtracurricularSchedule.dayLabel(7))
        assertEquals("-", ExtracurricularSchedule.dayLabel(8))
    }

    @Test
    fun `a schedule round trips through its draft`() {
        val original = schedule(dayOfWeek = 3, startTime = "14:00", endTime = "16:00", location = "Lapangan")

        assertEquals(original, ScheduleDraft.from(original).toSchedule())
    }

    @Test
    fun `a schedule draft trims its location and drops a blank one`() {
        val built = ScheduleDraft(dayOfWeek = 2, startTime = "15:00", endTime = "17:00", location = "  GOR  ")
            .toSchedule()

        assertEquals("GOR", built.location)
        assertEquals("Selasa", built.dayLabel)
        assertNull(ScheduleDraft(startTime = "15:00", endTime = "17:00", location = "   ").toSchedule().location)
    }

    @Test
    fun `a schedule with no location arrives at the form as an empty field`() {
        assertEquals("", ScheduleDraft.from(schedule(location = null)).location)
    }

    // ---------- ProgramDraft ----------

    @Test
    fun `a program needs a title and stays inside the server's limits`() {
        assertEquals("Judul program wajib diisi", ProgramDraft(title = "   ").validate().error)
        assertEquals(
            "Judul maksimal ${FieldLimits.PROGRAM_TITLE} karakter",
            ProgramDraft(title = "L".repeat(FieldLimits.PROGRAM_TITLE + 1)).validate().error,
        )
        assertEquals(
            "Deskripsi maksimal ${FieldLimits.PROGRAM_DESCRIPTION} karakter",
            ProgramDraft(title = "Latihan", description = "D".repeat(FieldLimits.PROGRAM_DESCRIPTION + 1))
                .validate().error,
        )
        assertNull(ProgramDraft(title = "Latihan", description = "Rutin").validate().error)
    }

    /** The storage key is carried through untouched — it is the only half the server can store. */
    @Test
    fun `a program round trips through its draft, key and all`() {
        val original = program(imageKey = "core/extracurricular/latihan.webp")

        assertEquals(original, ProgramDraft.from(original).toProgram())
    }

    @Test
    fun `a program draft trims what it builds and drops a blank description`() {
        val built = ProgramDraft(title = "  Latihan  ", description = "   ", imageKey = "k", imageUrl = "u")
            .toProgram()

        assertEquals("Latihan", built.title)
        assertNull(built.description)
        assertEquals("k", built.imageKey)
        assertEquals("u", built.imageUrl)
    }

    @Test
    fun `a program with no description arrives at the form as an empty field`() {
        assertEquals("", ProgramDraft.from(program(description = null)).description)
    }

    // ---------- FaqDraft ----------

    @Test
    fun `a faq needs both halves and stays inside the server's limits`() {
        assertEquals("Pertanyaan wajib diisi", FaqDraft(question = "  ", answer = "Ya").validate().error)
        assertEquals("Jawaban wajib diisi", FaqDraft(question = "Boleh?", answer = "  ").validate().error)
        assertEquals(
            "Pertanyaan maksimal ${FieldLimits.QUESTION} karakter",
            FaqDraft(question = "Q".repeat(FieldLimits.QUESTION + 1), answer = "Ya").validate().error,
        )
        assertEquals(
            "Jawaban maksimal ${FieldLimits.ANSWER} karakter",
            FaqDraft(question = "Boleh?", answer = "A".repeat(FieldLimits.ANSWER + 1)).validate().error,
        )
        assertNull(FaqDraft(question = "Boleh?", answer = "Ya").validate().error)
    }

    @Test
    fun `a faq round trips through its draft and is trimmed on the way out`() {
        val original = faq()

        assertEquals(original, FaqDraft.from(original).toFaq())
        assertEquals(
            faq(question = "Boleh?", answer = "Ya"),
            FaqDraft(question = "  Boleh?  ", answer = "  Ya  ").toFaq(),
        )
    }

    // ---------- ExtracurricularDraft.from ----------

    @Test
    fun `the club draft carries every field the pembina may edit and nothing else`() {
        val record = club(
            title = "Basket",
            shortDescription = "Klub basket sekolah",
            isPublished = false,
            imageKey = "core/extracurricular/basket.webp",
            imageUrl = "https://cdn/basket.webp",
            registrationUrl = "https://forms.test/daftar",
            contactPhone = "08120000000",
            contactEmail = "basket@sman1samarinda.sch.id",
            instagramUrl = "https://instagram.com/basket",
            whatsappUrl = "https://wa.me/62812",
            youtubeUrl = "https://youtube.com/@basket",
            facebookUrl = "https://facebook.com/basket",
            schedules = listOf(schedule()),
            programs = listOf(program()),
            faqs = listOf(faq()),
        )

        val draft = draftOf(record)

        assertEquals(record.title, draft.title)
        assertEquals(record.shortDescription, draft.shortDescription)
        assertEquals(record.isPublished, draft.isPublished)
        assertEquals(record.imageKey, draft.imageKey)
        assertEquals(record.imageUrl, draft.imageUrl)
        assertEquals(record.registrationUrl, draft.registrationUrl)
        assertEquals(record.contactPhone, draft.contactPhone)
        assertEquals(record.contactEmail, draft.contactEmail)
        assertEquals(record.instagramUrl, draft.instagramUrl)
        assertEquals(record.whatsappUrl, draft.whatsappUrl)
        assertEquals(record.youtubeUrl, draft.youtubeUrl)
        assertEquals(record.facebookUrl, draft.facebookUrl)
        assertEquals(record.schedules, draft.schedules)
        assertEquals(record.programs, draft.programs)
        assertEquals(record.faqs, draft.faqs)
    }

    /** Two reads of the same record produce equal drafts — the whole `hasUnsavedChanges` idea. */
    @Test
    fun `two drafts built from the same record are equal`() {
        val record = club()

        assertEquals(draftOf(record), draftOf(record))
    }

    // ---------- MemberDraft ----------

    @Test
    fun `a member draft starts as an ordinary member with nothing typed`() {
        val fresh = MemberDraft()

        assertEquals("", fresh.name)
        assertEquals(ExtracurricularRole.MEMBER, fresh.role)
        assertEquals("", fresh.roleLabel)
        assertNull(fresh.error)
    }

    // ---------- PickedImage ----------

    /**
     * `ByteArray` gives a data class reference equality, so two reads of the same file would compare
     * unequal — and the state that holds one is compared on every recomposition.
     */
    @Test
    fun `two reads of the same file are the same picked image`() {
        val first = PickedImage("banner.jpg", "image/jpeg", byteArrayOf(1, 2, 3), "content://media/42")
        val second = PickedImage("banner.jpg", "image/jpeg", byteArrayOf(9, 9, 9), "content://media/42")

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertEquals(first, first)
    }

    @Test
    fun `a different file is a different picked image`() {
        val first = PickedImage("banner.jpg", "image/jpeg", byteArrayOf(1), "content://media/42")
        val other = PickedImage("banner.jpg", "image/jpeg", byteArrayOf(1), "content://media/43")

        assertNotEquals(first, other)
        assertFalse(first.equals("content://media/42"))
        assertFalse(first.equals(null))
    }

    // ---------- tabs ----------

    @Test
    fun `the three tabs are labelled in the reader's language`() {
        assertEquals(listOf("Anggota", "Kegiatan", "Profil"), ManageTab.entries.map { it.label })
        assertEquals(ManageTab.MEMBERS, ExtracurricularManageUiState().tab)
    }
}
