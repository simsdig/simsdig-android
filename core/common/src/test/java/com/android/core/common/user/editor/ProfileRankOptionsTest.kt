package com.android.core.common.user.editor

import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pangkat/Golongan is the one profile column the app used to send as free text while Core validated
 * it against a closed enum, so every save carrying it was rejected (AND-112). What this locks down
 * is the contract itself: the keys and labels are the server's, the field offers them as a picklist,
 * and the column stays clearable for honorer, who hold neither a pangkat nor a golongan.
 *
 * The expectation below is `RANK_LABELS` from `shared/utils/rank.ts` transcribed in order — the Core
 * source, not Apidog. A value the server would refuse must never reach the picker, and a key the
 * server accepts must never be missing from it.
 */
class ProfileRankOptionsTest {

    private val serverRanks = listOf(
        "JURU_MUDA" to "Juru Muda, I/a",
        "JURU_MUDA_TINGKAT_I" to "Juru Muda Tingkat I, I/b",
        "JURU" to "Juru, I/c",
        "JURU_TINGKAT_I" to "Juru Tingkat I, I/d",
        "PENGATUR_MUDA" to "Pengatur Muda, II/a",
        "PENGATUR_MUDA_TINGKAT_I" to "Pengatur Muda Tingkat I, II/b",
        "PENGATUR" to "Pengatur, II/c",
        "PENGATUR_TINGKAT_I" to "Pengatur Tingkat I, II/d",
        "PENATA_MUDA" to "Penata Muda, III/a",
        "PENATA_MUDA_TINGKAT_I" to "Penata Muda Tingkat I, III/b",
        "PENATA" to "Penata, III/c",
        "PENATA_TINGKAT_I" to "Penata Tingkat I, III/d",
        "PEMBINA" to "Pembina, IV/a",
        "PEMBINA_TINGKAT_I" to "Pembina Tingkat I, IV/b",
        "PEMBINA_UTAMA_MUDA" to "Pembina Utama Muda, IV/c",
        "PEMBINA_UTAMA_MADYA" to "Pembina Utama Madya, IV/d",
        "PEMBINA_UTAMA" to "Pembina Utama, IV/e",
        "PPPK_I" to "PPPK Golongan I",
        "PPPK_II" to "PPPK Golongan II",
        "PPPK_III" to "PPPK Golongan III",
        "PPPK_IV" to "PPPK Golongan IV",
        "PPPK_V" to "PPPK Golongan V",
        "PPPK_VI" to "PPPK Golongan VI",
        "PPPK_VII" to "PPPK Golongan VII",
        "PPPK_VIII" to "PPPK Golongan VIII",
        "PPPK_IX" to "PPPK Golongan IX",
        "PPPK_X" to "PPPK Golongan X",
        "PPPK_XI" to "PPPK Golongan XI",
        "PPPK_XII" to "PPPK Golongan XII",
        "PPPK_XIII" to "PPPK Golongan XIII",
        "PPPK_XIV" to "PPPK Golongan XIV",
        "PPPK_XV" to "PPPK Golongan XV",
        "PPPK_XVI" to "PPPK Golongan XVI",
        "PPPK_XVII" to "PPPK Golongan XVII",
    )

    @Test
    fun `the option table is the server enum, in seniority order`() {
        assertEquals(34, ProfileOptions.rank.size)
        assertEquals(serverRanks, ProfileOptions.rank.map { it.value to it.label })
    }

    @Test
    fun `the admin form offers pangkat as a picklist rather than free text`() {
        val field = adminFields(rank = "PENATA_MUDA").first { it.id == "rank" }

        assertEquals(FieldType.DROPDOWN, field.fieldType)
        assertEquals(ProfileOptions.rank.map { it.value }, field.optionValues.drop(1))
        assertEquals(ProfileOptions.rank.map { it.label }, field.options.drop(1))
    }

    /**
     * Honorer have no pangkat at all, and the column is nullable for exactly that reason — so the
     * picker keeps a leading entry whose value is the empty string, which the request assembly reads
     * as "clear this column" rather than as a value to store.
     */
    @Test
    fun `the pangkat can still be emptied`() {
        val field = adminFields(rank = "PEMBINA").first { it.id == "rank" }

        assertEquals("", field.optionValues.first())
        assertTrue(field.options.first().isNotBlank())
    }

    @Test
    fun `a stored key reads back as its label, and an unknown one as itself`() {
        assertEquals("Penata Muda, III/a", ProfileOptions.labelFor(ProfileOptions.rank, "PENATA_MUDA"))
        assertEquals("PPPK Golongan IX", ProfileOptions.labelFor(ProfileOptions.rank, "PPPK_IX"))
        // A row written before the enum existed still has to show something.
        assertEquals("III/a", ProfileOptions.labelFor(ProfileOptions.rank, "III/a"))
        assertNull(ProfileOptions.labelFor(ProfileOptions.rank, null))
    }

    private fun adminFields(rank: String?) = ProfileFieldBuilder(
        policy = ProfileFieldPolicy.admin(canManageAll = true),
    ).build(
        user = user,
        profile = teacher(rank),
        address = null,
    )

    private val user = UserInfo(
        id = "u1",
        name = "Budi",
        nickname = null,
        email = "budi@sman1samarinda.sch.id",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null,
    )

    private fun teacher(rank: String?) = UserProfile.Teacher(
        id = "t1",
        userId = "u1",
        nuptk = null,
        nik = null,
        nip = null,
        taxNumber = null,
        npwp = null,
        gender = null,
        birthPlace = null,
        birthDate = null,
        bloodType = null,
        religion = null,
        phone = null,
        landline = null,
        address = null,
        familyCardNumber = null,
        ptkType = null,
        ptkPosition = null,
        ptkStatus = null,
        assignmentDate = null,
        taxName = null,
        employmentStatus = null,
        rank = rank,
        maritalStatus = null,
        spouseName = null,
        spouseNip = null,
        spouseOccupation = null,
        nationality = null,
        specialNeeds = null,
        father = null,
        mother = null,
    )
}
