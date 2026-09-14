package com.android.core.common.schools

import com.android.core.common.Resource
import com.android.core.common.schools.remote.SchoolDirectoryApiService
import com.android.core.common.schools.remote.dto.SchoolDirectoryItem
import com.android.core.common.schools.remote.dto.SchoolDirectoryResponse
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * `GET /schools` on the central host is the first request the app makes and the only one that
 * decides which server every later request goes to (SG-4), so the two things that matter here are
 * that a `baseUrl` comes out usable and that one bad row cannot take the list down with it: the
 * list is maintained by hand on a static host.
 */
class SchoolDirectoryRepositoryImplTest {

    private val api = mockk<SchoolDirectoryApiService>()
    private val repository = SchoolDirectoryRepositoryImpl(api)

    private fun answered(vararg items: SchoolDirectoryItem?) {
        coEvery { api.getSchools() } returns SchoolDirectoryResponse(
            success = true,
            message = "",
            result = items.toList(),
        )
    }

    private val listed = SchoolDirectoryItem(
        npsn = "30401066",
        name = "SMAN 1 Samarinda",
        baseUrl = "https://sims.sman1samarinda.sch.id",
        logoUrl = "https://simsdig.janjianaja.net/logos/30401066.png",
    )

    @Test
    fun `a listed school comes back whole`() = runTest {
        answered(listed)

        val result = repository.getSchools()

        assertTrue(result is Resource.Success)
        assertEquals(
            listOf(
                School(
                    npsn = "30401066",
                    name = "SMAN 1 Samarinda",
                    // The host answers without one; every path the app builds on top is relative.
                    baseUrl = "https://sims.sman1samarinda.sch.id/",
                    logoUrl = "https://simsdig.janjianaja.net/logos/30401066.png",
                ),
            ),
            result.data,
        )
    }

    @Test
    fun `a base url that already ends in a slash is left as it is`() = runTest {
        answered(listed.copy(baseUrl = "https://sims.sman1samarinda.sch.id/"))

        val result = repository.getSchools()

        assertEquals("https://sims.sman1samarinda.sch.id/", result.data?.single()?.baseUrl)
    }

    @Test
    fun `surrounding whitespace is not part of a host`() = runTest {
        answered(listed.copy(baseUrl = "  https://sims.sman1samarinda.sch.id  ", name = " SMAN 1 Samarinda "))

        val result = repository.getSchools()

        assertEquals("https://sims.sman1samarinda.sch.id/", result.data?.single()?.baseUrl)
        assertEquals("SMAN 1 Samarinda", result.data?.single()?.name)
    }

    @Test
    fun `a school with no logo is still a school`() = runTest {
        answered(listed.copy(logoUrl = null), listed.copy(npsn = "30401067", logoUrl = "  "))

        val result = repository.getSchools()

        assertEquals(listOf(null, null), result.data?.map { it.logoUrl })
    }

    @Test
    fun `an entry the app could not sign into is dropped, and the rest of the list survives`() = runTest {
        answered(
            listed.copy(npsn = null),
            listed.copy(npsn = "1", name = null),
            listed.copy(npsn = "2", baseUrl = null),
            listed.copy(npsn = "3", baseUrl = ""),
            // Not an address at all: HttpUrl refuses it, and so must the picker.
            listed.copy(npsn = "4", baseUrl = "sims.sman1samarinda.sch.id"),
            null,
            listed,
        )

        val result = repository.getSchools()

        assertEquals(
            "one typo on the central host may cost that school, never the whole list",
            listOf("30401066"),
            result.data?.map { it.npsn },
        )
    }

    @Test
    fun `an envelope that refused says why`() = runTest {
        coEvery { api.getSchools() } returns SchoolDirectoryResponse(
            success = false,
            message = "Daftar sekolah sedang diperbarui",
            result = null,
        )

        val result = repository.getSchools()

        assertTrue(result is Resource.Error)
        assertEquals("Daftar sekolah sedang diperbarui", result.message)
    }

    @Test
    fun `an envelope with no message still names the failure`() = runTest {
        coEvery { api.getSchools() } returns SchoolDirectoryResponse(success = null, message = null, result = null)

        val result = repository.getSchools()

        assertTrue(result is Resource.Error)
        assertEquals("Gagal memuat daftar sekolah", result.message)
    }

    /** The picker shows this message; OkHttp's own words are not for the reader. */
    @Test
    fun `a host that cannot be reached is a connection problem, not a crash`() = runTest {
        coEvery { api.getSchools() } throws IOException("Unable to resolve host")

        val result = repository.getSchools()

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
    }

    @Test
    fun `an answer that cannot be parsed is the generic failure, not the parser's words`() = runTest {
        coEvery { api.getSchools() } throws IllegalStateException("Expected BEGIN_OBJECT but was STRING")

        val result = repository.getSchools()

        assertEquals("Gagal memuat daftar sekolah", result.message)
    }

    @Test
    fun `an empty list is a successful empty list, not a failure`() = runTest {
        answered()

        val result = repository.getSchools()

        assertTrue(result is Resource.Success)
        assertEquals(emptyList<School>(), result.data)
    }
}
