package com.android.feature.letter.data.mapper

import com.android.feature.letter.domain.model.disposition.CloseDisposition
import com.android.feature.letter.domain.model.disposition.Decision
import com.android.feature.letter.domain.model.disposition.DispositionFile
import com.android.feature.letter.domain.model.disposition.DispositionFileType
import com.android.feature.letter.domain.model.disposition.DispositionRecipient
import com.android.feature.letter.domain.model.disposition.Instruction
import com.android.feature.letter.domain.model.disposition.Nature
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

/** The server validates each close variant strictly, so the keys sent are pinned on the JSON, not the object. */
class DispositionRequestTest {

    private val gson = Gson()

    private fun closeKeys(close: CloseDisposition): Set<String> =
        JsonParser.parseString(gson.toJson(DispositionMapper.toCloseRequest(close))).asJsonObject.keySet()

    @Test
    fun `replied sends result, points, draftByHolder and the decision only when given`() {
        assertEquals(
            setOf("result", "points", "draftByHolder"),
            closeKeys(CloseDisposition.Replied("poin")),
        )
        assertEquals(
            setOf("result", "points", "draftByHolder", "decision"),
            closeKeys(CloseDisposition.Replied("poin", Decision.GRANTED)),
        )
    }

    @Test
    fun `replied never asks to draft by the holder`() {
        val json = JsonParser.parseString(
            gson.toJson(DispositionMapper.toCloseRequest(CloseDisposition.Replied("poin")))
        ).asJsonObject
        assertEquals(false, json["draftByHolder"].asBoolean)
        assertEquals("REPLIED", json["result"].asString)
    }

    @Test
    fun `assigned sends the assignees and no decision`() {
        assertEquals(
            setOf("result", "points", "assigneeIds", "draftByHolder"),
            closeKeys(CloseDisposition.Assigned("poin", listOf("u1", "u2"))),
        )
    }

    @Test
    fun `executed sends the note and proofs only when there are some`() {
        assertEquals(setOf("result", "note"), closeKeys(CloseDisposition.Executed("selesai")))
        val withProof = CloseDisposition.Executed("selesai", listOf(DispositionFile(DispositionFileType.PHOTO, "k1")))
        assertEquals(setOf("result", "note", "proofs"), closeKeys(withProof))
        val proof = JsonParser.parseString(gson.toJson(DispositionMapper.toCloseRequest(withProof)))
            .asJsonObject["proofs"].asJsonArray[0].asJsonObject
        assertEquals("PHOTO", proof["type"].asString)
        assertEquals("k1", proof["key"].asString)
    }

    @Test
    fun `archived sends the note only when it is not blank`() {
        assertEquals(setOf("result"), closeKeys(CloseDisposition.Archived()))
        assertEquals(setOf("result"), closeKeys(CloseDisposition.Archived("  ")))
        assertEquals(setOf("result", "note"), closeKeys(CloseDisposition.Archived("sudah tahu")))
    }

    @Test
    fun `a forward carries no deadline and a position recipient carries no userId`() {
        val json = JsonParser.parseString(
            gson.toJson(
                DispositionMapper.toForwardRequest(DispositionRecipient.Position("pos-1"), Instruction.FOLLOW_UP, null)
            )
        ).asJsonObject
        assertEquals(setOf("recipient", "instruction"), json.keySet())
        assertEquals(setOf("kind", "positionId"), json["recipient"].asJsonObject.keySet())
    }

    @Test
    fun `a direct dispose sends mode DIRECT and the person recipient`() {
        val json = JsonParser.parseString(
            gson.toJson(
                DispositionMapper.toCreateRequest(
                    Nature.URGENT, DispositionRecipient.Person("u1"), Instruction.ATTEND, "catatan", "2026-11-25"
                )
            )
        ).asJsonObject
        assertEquals(setOf("mode", "nature", "recipient", "instruction", "note", "deadline"), json.keySet())
        assertEquals("DIRECT", json["mode"].asString)
        assertEquals(setOf("kind", "userId"), json["recipient"].asJsonObject.keySet())
    }
}
