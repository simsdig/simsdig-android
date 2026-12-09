package com.android.core.common.user.location

import com.android.core.common.Resource
import com.android.core.common.user.model.LocationItem
import com.android.core.common.user.remote.dto.response.LocationDto
import com.android.core.common.user.remote.dto.response.LocationListResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The memoisation is the point, and unlike the current-user cache it is **not** session-scoped:
 * `cachedProvinces`, `cachedCountries` and the three per-parent maps are plain fields on a Koin
 * singleton. Wilayah data is public and does not change within a session, so that is deliberate —
 * but it also means a bad answer is kept for the life of the process, which is the behaviour these
 * pin rather than the happy path.
 */
class LocationRepositoryImplTest {

    private val api = mockk<LocationApiService>()
    private val repository = LocationRepositoryImpl(api)

    private fun response(vararg dto: LocationDto) = LocationListResponse(success = true, result = dto.toList())

    // region memoisation

    @Test
    fun `the province list is fetched once and served from memory afterwards`() = runTest {
        coEvery { api.getProvinces() } returns response(
            LocationDto(code = "64", name = "Kalimantan Timur"),
            LocationDto(code = "32", name = "Jawa Barat"),
        )

        val first = repository.getProvinces()
        val second = repository.getProvinces()

        assertEquals(
            listOf(LocationItem("64", "Kalimantan Timur"), LocationItem("32", "Jawa Barat")),
            first.data,
        )
        assertEquals(first.data, second.data)
        coVerify(exactly = 1) { api.getProvinces() }
    }

    @Test
    fun `the country list is memoised the same way`() = runTest {
        coEvery { api.getCountries() } returns response(LocationDto(code = "ID", name = "Indonesia"))

        repository.getCountries()
        val second = repository.getCountries()

        assertEquals(listOf(LocationItem("ID", "Indonesia")), second.data)
        coVerify(exactly = 1) { api.getCountries() }
    }

    /**
     * The three cascading levels are keyed by their parent code, so re-opening the same picker is
     * free while switching parent still fetches — which is what the address cascade does on every
     * change of province.
     */
    @Test
    fun `each cascading level is memoised per parent code, not globally`() = runTest {
        coEvery { api.getRegencies("64") } returns response(LocationDto(code = "6472", name = "Samarinda"))
        coEvery { api.getRegencies("32") } returns response(LocationDto(code = "3204", name = "Bandung"))

        repository.getRegencies("64")
        repository.getRegencies("64")
        val bandung = repository.getRegencies("32")

        assertEquals(listOf(LocationItem("3204", "Bandung")), bandung.data)
        coVerify(exactly = 1) { api.getRegencies("64") }
        coVerify(exactly = 1) { api.getRegencies("32") }
    }

    @Test
    fun `districts and villages memoise per parent code too`() = runTest {
        coEvery { api.getDistricts("6472") } returns response(LocationDto(code = "647201", name = "Palaran"))
        coEvery { api.getVillages("647201") } returns response(LocationDto(code = "6472011001", name = "Rawa Makmur"))

        repository.getDistricts("6472")
        repository.getDistricts("6472")
        repository.getVillages("647201")
        repository.getVillages("647201")

        coVerify(exactly = 1) { api.getDistricts("6472") }
        coVerify(exactly = 1) { api.getVillages("647201") }
    }

    @Test
    fun `the parent code reaches the query it belongs to`() = runTest {
        val provinceCode = slot<String>()
        val regencyCode = slot<String>()
        val districtCode = slot<String>()
        coEvery { api.getRegencies(capture(provinceCode)) } returns response()
        coEvery { api.getDistricts(capture(regencyCode)) } returns response()
        coEvery { api.getVillages(capture(districtCode)) } returns response()

        repository.getRegencies("64")
        repository.getDistricts("6472")
        repository.getVillages("647201")

        assertEquals("64", provinceCode.captured)
        assertEquals("6472", regencyCode.captured)
        assertEquals("647201", districtCode.captured)
    }

    // endregion

    // region what the mapper drops, and what the cache then keeps

    /**
     * A half-filled row is dropped whole rather than shown with a missing half — the same rule
     * `CurrentUserMapper.toLocationItem` applies to an address.
     */
    @Test
    fun `a row missing its code or its name is dropped, not half-rendered`() = runTest {
        coEvery { api.getProvinces() } returns response(
            LocationDto(code = "64", name = "Kalimantan Timur"),
            LocationDto(code = null, name = "Tanpa Kode"),
            LocationDto(code = "32", name = null),
        )

        val result = repository.getProvinces()

        assertEquals(listOf(LocationItem("64", "Kalimantan Timur")), result.data)
    }

    /**
     * `result: null` maps to an empty list, and an empty list is a perfectly good thing to memoise —
     * so an endpoint that answers `null` once leaves the picker empty for the life of the process,
     * with no second attempt and nothing on screen saying why. Pinned as the behaviour it is.
     */
    @Test
    fun `an empty answer is cached too, so the picker stays empty for the whole process`() = runTest {
        coEvery { api.getProvinces() } returns LocationListResponse(success = true, result = null)

        val first = repository.getProvinces()
        val second = repository.getProvinces()

        assertTrue(first is Resource.Success)
        assertEquals(emptyList<LocationItem>(), first.data)
        assertEquals(emptyList<LocationItem>(), second.data)
        coVerify(exactly = 1) { api.getProvinces() }
    }

    // endregion

    // region failures

    /** A failure is not cached, so the next time the picker opens it tries again. */
    @Test
    fun `a failed fetch is not memoised and the next attempt succeeds`() = runTest {
        coEvery { api.getProvinces() } throws IllegalStateException("malformed JSON") andThen
            response(LocationDto(code = "64", name = "Kalimantan Timur"))

        val failed = repository.getProvinces()
        val retried = repository.getProvinces()

        assertTrue(failed is Resource.Error)
        assertEquals("malformed JSON", failed.message)
        assertTrue(retried is Resource.Success)
        assertEquals(listOf(LocationItem("64", "Kalimantan Timur")), retried.data)
    }

    /**
     * Three attempts, `IOException` only. Note what the caller then receives: the raw exception
     * message and `isOffline = false`, because there is no `catch (IOException)` here the way there
     * is in `UploadRepositoryImpl` and `AssetUrlResolverImpl`.
     */
    @Test
    fun `a dropped connection is retried three times and then reported raw`() = runTest {
        coEvery { api.getProvinces() } throws IOException("connection reset")

        val result = repository.getProvinces()

        assertTrue(result is Resource.Error)
        assertEquals("connection reset", result.message)
        assertFalse((result as Resource.Error).isOffline)
        coVerify(exactly = 3) { api.getProvinces() }
    }

    @Test
    fun `a connection that comes back on the second attempt is never reported`() = runTest {
        coEvery { api.getRegencies("64") } throws IOException("connection reset") andThen
            response(LocationDto(code = "6472", name = "Samarinda"))

        val result = repository.getRegencies("64")

        assertTrue(result is Resource.Success)
        assertEquals(listOf(LocationItem("6472", "Samarinda")), result.data)
        coVerify(exactly = 2) { api.getRegencies("64") }
    }

    @Test
    fun `anything that is not a connection drop is reported on the first attempt`() = runTest {
        coEvery { api.getCountries() } throws IllegalStateException("malformed JSON")

        val result = repository.getCountries()

        assertTrue(result is Resource.Error)
        assertEquals("malformed JSON", result.message)
        coVerify(exactly = 1) { api.getCountries() }
    }

    @Test
    fun `a failure with no message of its own still says something`() = runTest {
        coEvery { api.getProvinces() } throws IllegalStateException()

        assertEquals("Terjadi kesalahan tidak terduga", repository.getProvinces().message)
    }

    // endregion
}
