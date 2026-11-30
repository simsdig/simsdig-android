package com.android.feature.achievement.data.remote

import com.android.feature.achievement.data.remote.dto.AchievementRequest
import com.android.feature.achievement.data.remote.dto.AchievementUpdateRequest
import com.android.feature.achievement.data.remote.dto.AchievementVerifyRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * The wire shape of the five achievement routes, captured before it leaves the device.
 *
 * The page size is the reason this file exists. Core's `PaginationQuerySchema` defaults `limit` to
 * **10** and caps it at 1000, and both list reads here need the whole set: the Prestasi screen
 * filters by type, level and year in memory, so a size that stops travelling does not fail — it
 * quietly shows ten rows behind a filter that claims to be looking at everything, and offers a team
 * picker holding ten of the school's users.
 */
class AchievementApiServiceRequestTest {

    /** Captures the outbound request and short-circuits with an empty envelope — no server needed. */
    private class CapturingInterceptor : Interceptor {
        var request: Request? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            val captured = chain.request()
            request = captured
            return Response.Builder()
                .request(captured)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"success":true}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun serviceWith(capture: CapturingInterceptor): AchievementApiService =
        Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(OkHttpClient.Builder().addInterceptor(capture).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AchievementApiService::class.java)

    private fun capture(block: suspend AchievementApiService.() -> Unit): Request {
        val capture = CapturingInterceptor()
        runBlocking { serviceWith(capture).block() }
        return requireNotNull(capture.request)
    }

    @Test
    fun `the reader's own prestasi are asked for one page wide enough to hold them all`() {
        val request = capture { getMyAchievements() }

        assertEquals("GET", request.method)
        assertEquals(
            "https://example.test/api/achievements/me?page=1&limit=1000",
            request.url.toString()
        )
    }

    /**
     * The one place this path is written down.
     *
     * The team picker is backed by the letters recipients list rather than "Get All Users": a student
     * filing a GROUP achievement holds `submit:letter` and not `manage:user`, so the admin route
     * would 403 for exactly the people who need the picker. AND-113 moves it to
     * `GET api/achievements/participants`, and this assertion is the single line it flips.
     */
    @Test
    fun `the team picker still reads the letters recipients list`() {
        val request = capture { getTeamMemberCandidates() }

        assertEquals("GET", request.method)
        assertEquals("/api/letters/recipients", request.url.encodedPath)
    }

    @Test
    fun `the picker asks for the whole school, not the server's default ten`() {
        val request = capture { getTeamMemberCandidates() }

        assertEquals("1", request.url.queryParameter("page"))
        assertEquals("1000", request.url.queryParameter("limit"))
    }

    /**
     * A `@Query` whose value is null is omitted by Retrofit rather than sent as the four characters
     * `null` — which the server would treat as a name to search for, and match nobody.
     */
    @Test
    fun `a search nobody typed is left off the query entirely`() {
        val request = capture { getTeamMemberCandidates() }

        assertNull(request.url.queryParameter("search"))
    }

    @Test
    fun `a typed search travels as it was typed`() {
        val request = capture { getTeamMemberCandidates(search = "rani") }

        assertEquals("rani", request.url.queryParameter("search"))
    }

    @Test
    fun `one achievement is read by putting its id in the path`() {
        val request = capture { getAchievement("ach-1") }

        assertEquals("GET", request.method)
        assertEquals("/api/achievements/ach-1", request.url.encodedPath)
    }

    @Test
    fun `filing an achievement posts to the collection`() {
        val request = capture { createAchievement(AchievementRequest(name = "Juara 1 OSN")) }

        assertEquals("POST", request.method)
        assertEquals("/api/achievements", request.url.encodedPath)
    }

    /**
     * A PATCH rather than a PUT, and addressed to the record: the body names only what this edit
     * changes, so anything the app sends as a whole-resource write would blank the rest of the row.
     */
    @Test
    fun `an edit patches the record it names`() {
        val request = capture { updateAchievement("ach-1", AchievementUpdateRequest(name = "Juara 2 OSN")) }

        assertEquals("PATCH", request.method)
        assertEquals("/api/achievements/ach-1", request.url.encodedPath)
    }

    // ---- moderation ----

    @Test
    fun `the school-wide list is one wide page with no status unless one is chosen`() {
        val all = capture { getAchievements() }
        val pending = capture { getAchievements(status = "PENDING") }

        assertEquals("GET", all.method)
        assertEquals("https://example.test/api/achievements?page=1&limit=1000", all.url.toString())
        assertEquals("PENDING", pending.url.queryParameter("status"))
    }

    @Test
    fun `an approval posts to the verify route and leaves the note out`() {
        val request = capture { verifyAchievement("ach-1", AchievementVerifyRequest("APPROVED")) }

        assertEquals("POST", request.method)
        assertEquals("/api/achievements/ach-1/verify", request.url.encodedPath)
        assertEquals("""{"status":"APPROVED"}""", request.bodyText())
    }

    @Test
    fun `a rejection carries its note`() {
        val request = capture { verifyAchievement("ach-1", AchievementVerifyRequest("REJECTED", "Foto buram")) }

        assertEquals("""{"status":"REJECTED","note":"Foto buram"}""", request.bodyText())
    }

    @Test
    fun `a deletion is a DELETE on the record`() {
        val request = capture { deleteAchievement("ach-1") }

        assertEquals("DELETE", request.method)
        assertEquals("/api/achievements/ach-1", request.url.encodedPath)
    }

    private fun Request.bodyText(): String {
        val buffer = Buffer()
        requireNotNull(body).writeTo(buffer)
        return buffer.readUtf8()
    }
}
