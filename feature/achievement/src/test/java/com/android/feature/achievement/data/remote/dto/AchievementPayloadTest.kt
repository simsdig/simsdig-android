package com.android.feature.achievement.data.remote.dto

import com.android.core.common.user.remote.dto.request.Patchable
import com.android.core.common.user.remote.serializer.PatchableTypeAdapterFactory
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What an achievement write actually puts on the wire.
 *
 * Each file is one value now: CR-745 collapsed `attachmentKey`/`attachmentUrl` and
 * `photoKey`/`photoUrl` into a single stored column per file and derives the url from the key on
 * every read. A url half is stripped rather than refused, so a build that still sends one keeps
 * working — which is exactly why nothing else would notice it travelling. These tests do.
 *
 * The pairing mattered while it lasted: clearing a certificate used to be expressible as
 * `attachmentUrl: null`, which slipped past the verifier-only guard written against `attachmentKey`
 * alone. One field means one guard.
 */
class AchievementPayloadTest {

    // The same shape as the shared instance in :core:network — the factory is what makes an
    // explicit null reach the wire at all, since Gson otherwise drops it.
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapterFactory(PatchableTypeAdapterFactory())
        .create()

    @Test
    fun `a submission sends each file as one key, with no url half`() {
        val json = gson.toJson(
            AchievementRequest(
                name = "Juara 1 OSN",
                photoKey = "staging/foto.jpg",
                attachmentKey = "staging/sertifikat.pdf"
            )
        )

        assertTrue(json.contains("\"photoKey\":\"staging/foto.jpg\""))
        assertTrue(json.contains("\"attachmentKey\":\"staging/sertifikat.pdf\""))
        assertFalse(json.contains("photoUrl"))
        assertFalse(json.contains("attachmentUrl"))
    }

    @Test
    fun `a submission with no certificate leaves the field out rather than nulling it`() {
        val json = gson.toJson(AchievementRequest(name = "Juara 1 OSN", photoKey = "staging/foto.jpg"))

        assertFalse(json.contains("attachmentKey"))
    }

    /**
     * The one write where an explicit null is the point. Only a `verify:achievement` holder may
     * clear a stored certificate — Core answers anyone else with 403 `E-120006` — and this is the
     * single field that says so.
     */
    @Test
    fun `clearing the certificate is attachmentKey null and nothing else`() {
        val json = gson.toJson(AchievementUpdateRequest(attachmentKey = Patchable.Null))

        assertTrue(json.contains("\"attachmentKey\":null"))
        assertFalse(json.contains("attachmentUrl"))
        // The photo is not part of this edit, and it has no "clear" to express either (CR-727).
        assertFalse(json.contains("photoKey"))
        assertFalse(json.contains("photoUrl"))
    }

    @Test
    fun `an edit that does not touch the files names neither of them`() {
        val json = gson.toJson(AchievementUpdateRequest(name = "Juara 2 OSN"))

        assertTrue(json.contains("\"name\":\"Juara 2 OSN\""))
        assertFalse(json.contains("attachmentKey"))
        assertFalse(json.contains("photoKey"))
    }
}
