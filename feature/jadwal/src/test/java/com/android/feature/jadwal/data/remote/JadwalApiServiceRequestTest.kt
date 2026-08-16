package com.android.feature.jadwal.data.remote

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Guards the wire shape of `GET api/schedules` against Core's own filter schema.
 *
 * The route applies no filter of its own: unfiltered it answers with the whole school's timetable
 * across every academic period, so the query string *is* the scoping. A `classId` that stops being
 * attached does not fail — it fills the screen with other people's lessons and looks like a working
 * screen while doing it (AND-87).
 *
 * `ScheduleFilterSchema` (`src/server/features/schedule/schema/index.ts`) accepts exactly four keys:
 * `academicPeriodId`, `classId`, `teacherId`, `dayOfWeek`. There is **no page or limit** — unlike
 * most list routes, this one is not paginated at all; its repository takes a hard `take: 2000` and
 * no `skip`. So the app's usual "always pin an explicit page size" rule (AND-84) does not apply
 * here, and a page size sent anyway would be a parameter the server never reads.
 */
class JadwalApiServiceRequestTest {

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
                .body("""{"success":true,"result":[]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun serviceWith(capture: CapturingInterceptor): JadwalApiService =
        Retrofit.Builder()
            .baseUrl("https://example.test/")
            .client(OkHttpClient.Builder().addInterceptor(capture).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(JadwalApiService::class.java)

    @Test
    fun `a student's read narrows the timetable to their own rombel`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getSchedules(academicPeriodId = "ap-1", classId = "class-1")

        val request = requireNotNull(capture.request)
        assertEquals("GET", request.method)
        assertEquals(
            "https://example.test/api/schedules?academicPeriodId=ap-1&classId=class-1",
            request.url.toString(),
        )
        assertNull("a teacher filter here would narrow it to nobody", request.url.queryParameter("teacherId"))
    }

    @Test
    fun `a teacher's read narrows it to the periods they teach`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getSchedules(academicPeriodId = "ap-1", teacherId = "teacher-1")

        val request = requireNotNull(capture.request)
        assertEquals(
            "https://example.test/api/schedules?academicPeriodId=ap-1&teacherId=teacher-1",
            request.url.toString(),
        )
        assertNull(request.url.queryParameter("classId"))
    }

    /**
     * The route is not paginated, so nothing about a page may travel. This is the assertion that
     * would fail if somebody applied the AND-84 rule here by reflex: `ScheduleFilterSchema` declares
     * neither key, and Core caps the read at 2000 rows server-side instead.
     */
    @Test
    fun `no page or limit is sent, because the route declares neither`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getSchedules(academicPeriodId = "ap-1", classId = "class-1")

        val url = requireNotNull(capture.request).url
        assertNull(url.queryParameter("page"))
        assertNull(url.queryParameter("limit"))
        assertEquals(setOf("academicPeriodId", "classId"), url.queryParameterNames)
    }

    /** Staff and admin have no place in the timetable, so their read stays deliberately wide. */
    @Test
    fun `an unnarrowed read carries no query string at all`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getSchedules()

        assertEquals("https://example.test/api/schedules", requireNotNull(capture.request).url.toString())
    }

    @Test
    fun `a single day can be asked for on its own`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getSchedules(classId = "class-1", dayOfWeek = 0)

        assertEquals(
            "Minggu is 0, and a 0 that gets dropped as a default is Senin's lessons on a Sunday",
            "https://example.test/api/schedules?classId=class-1&dayOfWeek=0",
            requireNotNull(capture.request).url.toString(),
        )
    }

    @Test
    fun `academic periods are read from their own route`() = runTest {
        val capture = CapturingInterceptor()
        serviceWith(capture).getAcademicPeriods()

        val request = requireNotNull(capture.request)
        assertEquals("GET", request.method)
        assertEquals("https://example.test/api/academic-periods", request.url.toString())
    }
}
