package com.android.feature.achievement.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `GET /api/achievements/{id}` refuses in two ways that share HTTP 403 and mean different things:
 * the account holds neither achievement permission (`E-100015`), or it does but this row is not one
 * of its participations (`E-120009`). Neither is a 404, and telling a participant "tidak ditemukan"
 * would say their own achievement had been deleted. Recognition follows the registry code, so it
 * survives Core normalising a status later (AND-104).
 */
class AchievementErrorsTest {

    private fun body(code: String, message: String) =
        """{"message":"$message","errors":[{"code":"$code","field":"_root","message":"$message"}]}"""

    @Test
    fun `not a participant reads as out of reach, never as missing`() {
        val message = AchievementErrors.detailError(
            403,
            body("E-120009", "Hanya peserta atau verifikator yang dapat melihat prestasi ini"),
        )

        assertTrue(message.startsWith(AchievementErrors.DETAIL_FORBIDDEN))
        assertTrue(message.contains("E-120009"))
        assertTrue(AchievementErrors.isDetailForbidden(message))
    }

    @Test
    fun `holding neither achievement permission reads the same way`() {
        val message = AchievementErrors.detailError(403, body("E-100015", "Unable to authorize you."))

        assertTrue(AchievementErrors.isDetailForbidden(message))
    }

    @Test
    fun `a missing row is the one case that says not found`() {
        val message = AchievementErrors.detailError(404, body("E-100011", "No record found."))

        assertTrue(message.startsWith(AchievementErrors.DETAIL_NOT_FOUND))
        assertFalse(AchievementErrors.isDetailForbidden(message))
    }

    @Test
    fun `the old CR prefix names the same refusal`() {
        // A build in the field may still be talking to a Core that predates the E- rename (AND-94).
        val message = AchievementErrors.detailError(403, body("CR-120009", "Bukan peserta"))

        assertTrue(AchievementErrors.isDetailForbidden(message))
    }

    @Test
    fun `a body with no errors array falls back to the status`() {
        assertEquals(
            AchievementErrors.DETAIL_FORBIDDEN,
            AchievementErrors.detailError(403, null),
        )
        assertEquals(
            AchievementErrors.DETAIL_NOT_FOUND,
            AchievementErrors.detailError(404, "<html>Not Found</html>"),
        )
    }

    @Test
    fun `an unrelated refusal keeps the server's own copy`() {
        val message = AchievementErrors.detailError(
            400,
            body("E-120008", "Jumlah peserta tidak sesuai dengan jenis prestasi"),
        )

        assertTrue(message.startsWith("Jumlah peserta tidak sesuai"))
        assertFalse(AchievementErrors.isDetailForbidden(message))
    }
}
