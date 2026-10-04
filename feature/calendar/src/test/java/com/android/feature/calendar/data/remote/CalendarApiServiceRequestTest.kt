package com.android.feature.calendar.data.remote

import com.android.feature.calendar.TODAY
import com.android.feature.calendar.data.mapper.CalendarMappers.toCreateRequest
import com.android.feature.calendar.data.mapper.CalendarMappers.toRequest
import com.android.feature.calendar.data.mapper.CalendarMappers.toUpdateRequest
import com.android.feature.calendar.domain.model.EntryChanges
import com.android.feature.calendar.domain.model.EntryKind
import com.android.feature.calendar.domain.model.ImpactAction
import com.android.feature.calendar.draft
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Guards the wire shape against Core's SG-141 schemas (`schema/create.ts`, `update.ts`, `impact.ts`,
 * `query.ts`). Two of them refuse rather than ignore: a `target` on a Kegiatan is `E-420007`, and an
 * unknown action on the preview is a validation error, so what is *absent* from a body matters as
 * much as what is there.
 */
class CalendarApiServiceRequestTest {

    private class CapturingInterceptor(private val status: Int = 200) : Interceptor {
        var request: Request? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            val captured = chain.request()
            request = captured
            return Response.Builder()
                .request(captured)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("OK")
                .body("""{"success":true,"result":null}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private val interceptor = CapturingInterceptor()

    private val api: CalendarApiService = Retrofit.Builder()
        .baseUrl("https://school.example/")
        .client(OkHttpClient.Builder().addInterceptor(interceptor).build())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(CalendarApiService::class.java)

    private fun sentBody(): JSONObject {
        val buffer = Buffer()
        interceptor.request!!.body!!.writeTo(buffer)
        return JSONObject(buffer.readUtf8())
    }

    @Test
    fun `the month is read by from and to, with no page size since the route is unpaged`() = runTest {
        api.getEntries(from = "2026-12-01", to = "2026-12-31")

        val url = interceptor.request!!.url
        assertEquals("/api/calendar/entries", url.encodedPath)
        assertEquals("2026-12-01", url.queryParameter("from"))
        assertEquals("2026-12-31", url.queryParameter("to"))
        assertEquals(setOf("from", "to"), url.queryParameterNames)
    }

    @Test
    fun `a Kegiatan is created with no target key at all`() = runTest {
        api.createEntry(draft(kind = EntryKind.EVENT, title = "Class Meeting").toCreateRequest(confirm = false))

        val body = sentBody()
        assertEquals("EVENT", body.getString("kind"))
        assertEquals(setOf("kind", "title", "startDate", "endDate", "confirm"), body.keys().asSequence().toSet())
        assertEquals(TODAY.toString(), body.getString("startDate"))
    }

    @Test
    fun `a Libur for two groups sends them as groupIds under target`() = runTest {
        api.createEntry(draft(allGroups = false, groupIds = setOf("g-siswa", "g-guru")).toCreateRequest(confirm = true))

        val body = sentBody()
        val target = body.getJSONObject("target")
        assertFalse(target.getBoolean("allGroups"))
        assertEquals(2, target.getJSONArray("groupIds").length())
        assertTrue(body.getBoolean("confirm"))
    }

    @Test
    fun `a title fix PATCHes the title alone`() = runTest {
        api.updateEntry("e-1", EntryChanges(title = "Libur Akhir Semester").toUpdateRequest(confirm = false))

        val body = sentBody()
        assertEquals("PATCH", interceptor.request!!.method)
        assertEquals("/api/calendar/entries/e-1", interceptor.request!!.url.encodedPath)
        assertEquals(setOf("title", "confirm"), body.keys().asSequence().toSet())
    }

    @Test
    fun `a confirmed delete says so in the query`() = runTest {
        api.deleteEntry("e-1", confirm = true)

        assertEquals("DELETE", interceptor.request!!.method)
        assertEquals("true", interceptor.request!!.url.queryParameter("confirm"))
    }

    @Test
    fun `each preview carries the body of the save it names`() = runTest {
        api.previewImpact(ImpactAction.Create(draft()).toRequest())
        val create = sentBody()
        assertEquals("CREATE", create.getString("action"))
        assertTrue(create.getJSONObject("entry").has("target"))
        assertFalse(create.getJSONObject("entry").has("confirm"))

        api.previewImpact(ImpactAction.Update("e-1", EntryChanges(endDate = TODAY)).toRequest())
        val update = sentBody()
        assertEquals("UPDATE", update.getString("action"))
        assertEquals("e-1", update.getString("id"))
        assertEquals(setOf("endDate"), update.getJSONObject("changes").keys().asSequence().toSet())

        api.previewImpact(ImpactAction.Delete("e-1").toRequest())
        val delete = sentBody()
        assertEquals(setOf("action", "id"), delete.keys().asSequence().toSet())
    }
}
