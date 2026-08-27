package com.android.core.common.user.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [ProfileFieldBuilder] only attaches these lambdas; nothing invokes them until somebody types, so
 * the builder measures near 100% while the rules it hangs on the fields have never run.
 *
 * Several of them are odd on purpose and a test that "corrects" one is wrong: [ProfileFieldValidators.staffPhone]
 * reports the *minimum* for a number that is too long, [ProfileFieldValidators.parentPhone] reports
 * one string at either end, [ProfileFieldValidators.nuptk] counts characters rather than digits,
 * [ProfileFieldValidators.npwp] strips punctuation before counting, and [ProfileFieldValidators.nik]
 * reads a birth date out of the middle of the number with 40 added to the day for a woman. Each is
 * pinned here as it behaves, with the boundary on both sides.
 */
class ProfileFieldValidatorsTest {

    // region NIK — length, digits, and the Dukcapil birth date in digits 7-10

    @Test
    fun `nik accepts a well-formed number and both ways of writing the birth day`() {
        // 647201 | 01 | 03 | 050001 — day 01 of month 03: a male NIK.
        assertNull(ProfileFieldValidators.nik("6472010103050001"))
        // The same date on a female NIK: the day byte carries +40, so 41 reads as the 1st.
        assertNull(ProfileFieldValidators.nik("6472014103050001"))
    }

    @Test
    fun `nik rejects a day byte outside the month, at either end of the plus-forty rule`() {
        // 00 is nobody birthday.
        assertEquals(
            "Tanggal lahir pada NIK tidak valid",
            ProfileFieldValidators.nik("6472010003050001"),
        )
        // 72 - 40 = 32, one past the longest month.
        assertEquals(
            "Tanggal lahir pada NIK tidak valid",
            ProfileFieldValidators.nik("6472017203050001"),
        )
        // 71 - 40 = 31 is still a real day.
        assertNull(ProfileFieldValidators.nik("6472017103050001"))
    }

    @Test
    fun `nik rejects a month outside 1 to 12 on both sides`() {
        assertEquals(
            "Bulan lahir pada NIK tidak valid",
            ProfileFieldValidators.nik("6472010100050001"),
        )
        assertEquals(
            "Bulan lahir pada NIK tidak valid",
            ProfileFieldValidators.nik("6472010113050001"),
        )
        assertNull(ProfileFieldValidators.nik("6472010112050001"))
    }

    @Test
    fun `nik checks digits before length, and lets a blank field through`() {
        assertEquals("NIK hanya boleh berisi angka", ProfileFieldValidators.nik("6472-0101-0305"))
        assertEquals("NIK harus 16 digit", ProfileFieldValidators.nik("647201010305000"))
        assertEquals("NIK harus 16 digit", ProfileFieldValidators.nik("64720101030500011"))
        assertNull(ProfileFieldValidators.nik(""))
        assertNull(ProfileFieldValidators.nik("   "))
    }

    // endregion

    // region Phone numbers — four functions, three different ways of saying 10-15

    @Test
    fun `phone is inclusive at 10 and at 15 and names the end it failed`() {
        assertEquals("Minimal 10 digit", ProfileFieldValidators.phone("081234567"))
        assertNull(ProfileFieldValidators.phone("0812345678"))
        assertNull(ProfileFieldValidators.phone("081234567890123"))
        assertEquals("Maksimal 15 digit", ProfileFieldValidators.phone("0812345678901234"))
        assertNull(ProfileFieldValidators.phone(""))
    }

    /**
     * The tendik variant reports "Minimal 10 digit" for a number that is too *long*. The doc comment
     * on it says the quirk is kept deliberately so lifting the engine out of `EditProfileViewModel`
     * stayed behaviour-preserving — `phone` says "Maksimal 15 digit" for the very same input.
     */
    @Test
    fun `staffPhone reports the minimum even when the number is too long`() {
        assertEquals("Minimal 10 digit", ProfileFieldValidators.staffPhone("081234567"))
        assertEquals("Minimal 10 digit", ProfileFieldValidators.staffPhone("0812345678901234"))
        assertEquals("Maksimal 15 digit", ProfileFieldValidators.phone("0812345678901234"))
        assertNull(ProfileFieldValidators.staffPhone("0812345678"))
        assertNull(ProfileFieldValidators.staffPhone("081234567890123"))
        assertNull(ProfileFieldValidators.staffPhone(""))
    }

    @Test
    fun `landline accepts a shorter number than a mobile one, from 7`() {
        assertEquals("Minimal 7 digit", ProfileFieldValidators.landline("054154"))
        assertNull(ProfileFieldValidators.landline("0541541"))
        assertNull(ProfileFieldValidators.landline("054154154154154"))
        assertEquals("Maksimal 15 digit", ProfileFieldValidators.landline("0541541541541541"))
        assertNull(ProfileFieldValidators.landline(""))
    }

    @Test
    fun `parentPhone answers with the same range string at either end`() {
        assertEquals("7–15 digit", ProfileFieldValidators.parentPhone("081234"))
        assertEquals("7–15 digit", ProfileFieldValidators.parentPhone("0812345678901234"))
        assertNull(ProfileFieldValidators.parentPhone("0812345"))
        assertNull(ProfileFieldValidators.parentPhone("081234567890123"))
        assertNull(ProfileFieldValidators.parentPhone(""))
    }

    // endregion

    // region The school-issued numbers

    @Test
    fun `familyCardNumber wants sixteen digits and says which rule was broken`() {
        assertEquals(
            "Nomor KK hanya boleh berisi angka",
            ProfileFieldValidators.familyCardNumber("6472 0101 0305 0001"),
        )
        assertEquals("Nomor KK harus 16 digit", ProfileFieldValidators.familyCardNumber("647201010305000"))
        assertNull(ProfileFieldValidators.familyCardNumber("6472010103050001"))
        assertNull(ProfileFieldValidators.familyCardNumber(""))
    }

    /**
     * NPWP is printed with dots and a dash on the card and is typed that way. The rule counts the
     * digits it can find rather than the characters, so the printed form passes as-is — 15 digits
     * for the pre-2024 number, 16 for the NIK-based one.
     */
    @Test
    fun `npwp counts digits, so the dotted form on the card passes`() {
        assertNull(ProfileFieldValidators.npwp("09.254.294.3-407.000"))
        assertNull(ProfileFieldValidators.npwp("092542943407000"))
        assertNull(ProfileFieldValidators.npwp("6472010103050001"))
        assertEquals("NPWP harus 15 atau 16 digit", ProfileFieldValidators.npwp("09254294340700"))
        assertEquals("NPWP harus 15 atau 16 digit", ProfileFieldValidators.npwp("09254294340700012"))
        assertNull(ProfileFieldValidators.npwp(""))
    }

    /**
     * NUPTK checks the *length* only — unlike NIK and Nomor KK it never asks whether the characters
     * are digits, so sixteen letters are accepted. Pinned as-is: tightening it is a product decision,
     * not a tidy-up.
     */
    @Test
    fun `nuptk counts characters and never checks that they are digits`() {
        assertNull(ProfileFieldValidators.nuptk("1234567890123456"))
        assertNull(ProfileFieldValidators.nuptk("abcdefghijklmnop"))
        assertEquals("NUPTK harus 16 digit", ProfileFieldValidators.nuptk("123456789012345"))
        assertEquals("NUPTK harus 16 digit", ProfileFieldValidators.nuptk("12345678901234567"))
        assertNull(ProfileFieldValidators.nuptk(""))
    }

    // endregion

    // region The factories

    @Test
    fun `nonNegativeNumber refuses text and negatives but allows zero`() {
        val validate = ProfileFieldValidators.nonNegativeNumber("Jarak tidak valid")

        assertNull(validate(""))
        assertNull(validate("0"))
        assertNull(validate("12000"))
        assertEquals("Harus berupa angka", validate("dua"))
        assertEquals("Harus berupa angka", validate("1.5"))
        assertEquals("Jarak tidak valid", validate("-1"))
    }

    @Test
    fun `boundedNumber is inclusive at both limits`() {
        val validate = ProfileFieldValidators.boundedNumber(50, 250, "Tinggi tidak valid")

        assertNull(validate(""))
        assertNull(validate("50"))
        assertNull(validate("250"))
        assertEquals("Tinggi tidak valid", validate("49"))
        assertEquals("Tinggi tidak valid", validate("251"))
        assertEquals("Harus berupa angka", validate("seratus"))
    }

    @Test
    fun `digitsWithMaxLength caps the length and rejects anything that is not a digit`() {
        val validate = ProfileFieldValidators.digitsWithMaxLength(3, "Maksimal 3 angka")

        assertNull(validate(""))
        assertNull(validate("007"))
        assertEquals("Maksimal 3 angka", validate("0071"))
        assertEquals("Hanya boleh berisi angka", validate("00A"))
    }

    @Test
    fun `digitsWithExactLength wants exactly that many digits`() {
        val validate = ProfileFieldValidators.digitsWithExactLength(18, "NIP harus 18 digit")

        assertNull(validate(""))
        assertNull(validate("197001011990031001"))
        assertEquals("NIP harus 18 digit", validate("19700101199003100"))
        assertEquals("NIP harus 18 digit", validate("1970010119900310011"))
        assertEquals("Hanya boleh berisi angka", validate("19700101 19900310 01"))
    }

    @Test
    fun `digitsOnly only cares that every character is a digit`() {
        val validate = ProfileFieldValidators.digitsOnly("Hanya boleh angka")

        assertNull(validate(""))
        assertNull(validate("001"))
        assertNull(validate("0000000000000000000"))
        assertEquals("Hanya boleh angka", validate("RT 01"))
    }

    /**
     * Every one of them lets a blank value through: emptiness is "belum diisi", which the required
     * check owns, not a format complaint. A validator that answered here would put an error under a
     * field the reader has not reached yet.
     */
    @Test
    fun `a blank value is never a format error, in any of them`() {
        val validators = listOf<(String) -> String?>(
            ProfileFieldValidators::nik,
            ProfileFieldValidators::phone,
            ProfileFieldValidators::staffPhone,
            ProfileFieldValidators::landline,
            ProfileFieldValidators::parentPhone,
            ProfileFieldValidators::familyCardNumber,
            ProfileFieldValidators::npwp,
            ProfileFieldValidators::nuptk,
            ProfileFieldValidators.nonNegativeNumber("x"),
            ProfileFieldValidators.boundedNumber(1, 2, "x"),
            ProfileFieldValidators.digitsWithMaxLength(3, "x"),
            ProfileFieldValidators.digitsWithExactLength(3, "x"),
            ProfileFieldValidators.digitsOnly("x"),
        )

        validators.forEach { validate ->
            assertNull(validate(""))
            assertNull(validate("   "))
        }
    }

    // endregion

    // region Email

    /**
     * Only the emptiness half of `email` can run here. Its other branch reads
     * `android.util.Patterns.EMAIL_ADDRESS`, and this module's JVM unit tests run against AGP's
     * mockable `android.jar`, whose `Patterns.<clinit>` is a bare `return` — the field is null.
     * It cannot be filled either: it is `public static final`, so `Field.set` refuses it and a
     * `VarHandle` obtained from `Lookup.unreflectVarHandle` answers `UnsupportedOperationException`
     * on JDK 21, while MockK's `mockkStatic` intercepts static *methods*, never a `getstatic` on a
     * field. Reaching the matcher needs Robolectric, which this module does not carry.
     */
    @Test
    fun `email complains about an empty value only when the field is required`() {
        assertEquals("Email tidak boleh kosong", ProfileFieldValidators.email(required = true)(""))
        assertEquals("Email tidak boleh kosong", ProfileFieldValidators.email(required = true)("   "))
        assertNull(ProfileFieldValidators.email(required = false)(""))
        assertNull(ProfileFieldValidators.email(required = false)("   "))
    }

    // endregion

    // region The two policies, where their ranges disagree

    /**
     * These are about locking a range to the right policy rather than about lines. Edit Profil has
     * always validated tinggi against a human 50–250 cm; Core's `CreateStudentSchema` accepts
     * 30–500. Using the self-service range in the admin form would refuse a value the server would
     * have stored, which is why the range travels on the policy instead of living in the builder.
     */
    @Test
    fun `height is the human range for self-service and the schema range for the admin form`() {
        assertEquals("Tinggi tidak valid", ProfileFieldRules.SelfService.height("49"))
        assertEquals("Tinggi tidak valid", ProfileFieldRules.SelfService.height("251"))
        assertNull(ProfileFieldRules.SelfService.height("50"))
        assertNull(ProfileFieldRules.SelfService.height("250"))

        // The admin form stores what the server would have accepted anyway.
        assertNull(ProfileFieldRules.Server.height("49"))
        assertNull(ProfileFieldRules.Server.height("251"))
        assertNull(ProfileFieldRules.Server.height("30"))
        assertNull(ProfileFieldRules.Server.height("500"))
        assertEquals("Tinggi harus 30–500 cm", ProfileFieldRules.Server.height("29"))
        assertEquals("Tinggi harus 30–500 cm", ProfileFieldRules.Server.height("501"))
    }

    @Test
    fun `weight and head circumference widen the same way for the admin form`() {
        assertEquals("Berat tidak valid", ProfileFieldRules.SelfService.weight("9"))
        assertEquals("Berat tidak valid", ProfileFieldRules.SelfService.weight("301"))
        assertNull(ProfileFieldRules.Server.weight("9"))
        assertNull(ProfileFieldRules.Server.weight("301"))
        assertEquals("Berat harus 3–500 kg", ProfileFieldRules.Server.weight("2"))
        assertEquals("Berat harus 3–500 kg", ProfileFieldRules.Server.weight("501"))

        assertEquals("Lingkar kepala tidak valid", ProfileFieldRules.SelfService.headCircumference("29"))
        assertNull(ProfileFieldRules.Server.headCircumference("29"))
        assertEquals("Lingkar kepala harus 10–70 cm", ProfileFieldRules.Server.headCircumference("9"))
        // Both stop at 70.
        assertEquals("Lingkar kepala tidak valid", ProfileFieldRules.SelfService.headCircumference("71"))
        assertEquals("Lingkar kepala harus 10–70 cm", ProfileFieldRules.Server.headCircumference("71"))
    }

    /**
     * Anak ke- and jumlah saudara are the two the self-service editor never validated at all. That
     * is reproduced rather than fixed: the admin form gets the schema range, Edit Profil keeps
     * accepting whatever was typed, exactly as it did before the engine was lifted.
     */
    @Test
    fun `birthOrder and siblingCount are unvalidated for self-service and ranged for the admin form`() {
        listOf("0", "-3", "999", "dua").forEach { typed ->
            assertNull(ProfileFieldRules.SelfService.birthOrder(typed))
            assertNull(ProfileFieldRules.SelfService.siblingCount(typed))
        }

        assertEquals("Anak ke- harus 1–20", ProfileFieldRules.Server.birthOrder("0"))
        assertEquals("Anak ke- harus 1–20", ProfileFieldRules.Server.birthOrder("21"))
        assertNull(ProfileFieldRules.Server.birthOrder("1"))
        assertNull(ProfileFieldRules.Server.birthOrder("20"))

        assertEquals("Jumlah saudara harus 0–99", ProfileFieldRules.Server.siblingCount("-1"))
        assertEquals("Jumlah saudara harus 0–99", ProfileFieldRules.Server.siblingCount("100"))
        assertNull(ProfileFieldRules.Server.siblingCount("0"))
        assertNull(ProfileFieldRules.Server.siblingCount("99"))
    }

    /**
     * RT/RW is the one that goes the other way: self-service asks only for digits, the admin form
     * also caps the length at three.
     */
    @Test
    fun `rtRw is digits-only for self-service and capped at three for the admin form`() {
        assertNull(ProfileFieldRules.SelfService.rtRw("0071"))
        assertEquals("Maksimal 3 angka", ProfileFieldRules.Server.rtRw("0071"))
        assertNull(ProfileFieldRules.SelfService.rtRw("007"))
        assertNull(ProfileFieldRules.Server.rtRw("007"))

        assertEquals("Hanya boleh angka", ProfileFieldRules.SelfService.rtRw("RT 1"))
        assertEquals("Hanya boleh berisi angka", ProfileFieldRules.Server.rtRw("RT 1"))
    }

    @Test
    fun `distance and travelTime are merely non-negative for self-service and bounded for the admin form`() {
        assertNull(ProfileFieldRules.SelfService.distance("999999"))
        assertEquals("Jarak harus 0–100.000", ProfileFieldRules.Server.distance("100001"))
        assertNull(ProfileFieldRules.Server.distance("100000"))
        assertEquals("Jarak tidak valid", ProfileFieldRules.SelfService.distance("-1"))

        assertNull(ProfileFieldRules.SelfService.travelTime("600"))
        assertEquals("Waktu tempuh harus 0–300 menit", ProfileFieldRules.Server.travelTime("301"))
        assertNull(ProfileFieldRules.Server.travelTime("300"))
        assertEquals("Waktu tidak valid", ProfileFieldRules.SelfService.travelTime("-1"))
    }

    // endregion
}
