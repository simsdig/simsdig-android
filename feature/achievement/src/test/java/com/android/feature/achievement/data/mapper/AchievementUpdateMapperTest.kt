package com.android.feature.achievement.data.mapper

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.feature.achievement.domain.model.UpdateAchievement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The edit body's three-state certificate field.
 *
 * Absent and `null` mean opposite things to Core — leave the column alone versus wipe it — and only
 * [Patchable] can carry both, since Gson drops a plain null. Getting this wrong is silent: the
 * request still succeeds, it just fails to do what the form asked (CR-727).
 */
class AchievementUpdateMapperTest {

    private val base = UpdateAchievement(id = "ach-1", name = "Juara 1 OSN")

    @Test
    fun `an untouched certificate is left out of the request entirely`() {
        val request = AchievementMapper.toUpdateRequest(base)

        assertEquals(Patchable.Unset, request.attachmentKey)
    }

    @Test
    fun `clearing the certificate sends an explicit null`() {
        val request = AchievementMapper.toUpdateRequest(
            base.copy(attachmentKey = UpdateAchievement.AttachmentEdit.Clear)
        )

        assertEquals(Patchable.Null, request.attachmentKey)
    }

    @Test
    fun `replacing the certificate sends the new key`() {
        val request = AchievementMapper.toUpdateRequest(
            base.copy(attachmentKey = UpdateAchievement.AttachmentEdit.Set("uploads/new.pdf"))
        )

        assertEquals(Patchable.Value("uploads/new.pdf"), request.attachmentKey)
    }

    @Test
    fun `an untouched photo is absent, which is what keeps a row with no photo editable`() {
        val request = AchievementMapper.toUpdateRequest(base)

        assertNull(request.photoKey)
    }

    @Test
    fun `a replaced photo carries its new key`() {
        val request = AchievementMapper.toUpdateRequest(base.copy(photoKey = "uploads/foto.jpg"))

        assertEquals("uploads/foto.jpg", request.photoKey)
    }

    @Test
    fun `fields the edit does not name stay out of the body`() {
        val request = AchievementMapper.toUpdateRequest(base)

        assertEquals("Juara 1 OSN", request.name)
        assertNull(request.date)
        assertNull(request.organizer)
        assertNull(request.rank)
        assertNull(request.members)
        assertNull(request.participantType)
        assertNull(request.type)
        assertNull(request.level)
    }
}
