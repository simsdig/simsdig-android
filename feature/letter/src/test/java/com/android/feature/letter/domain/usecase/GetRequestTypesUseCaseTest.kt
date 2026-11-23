package com.android.feature.letter.domain.usecase

import com.android.core.common.Resource
import com.android.feature.letter.FakeLetterRepository
import com.android.feature.letter.data.mapper.LetterMapper
import com.android.feature.letter.letterTypesResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetRequestTypesUseCaseTest {

    private val repository = FakeLetterRepository()
    private val useCase = GetRequestTypesUseCase(repository)

    @Test
    fun `an inactive type is dropped, a REVIEW one stays and the server order is kept`() = runTest {
        repository.requestTypesAnswer = { Resource.Success(LetterMapper.toRequestTypes(letterTypesResponse())) }

        val result = useCase()

        assertEquals(listOf("ltd-dispensation", "ltd-alumni-legalisir", "ltd-old-review"), result.data!!.map { it.id })
    }

    @Test
    fun `a failure is passed through untouched`() = runTest {
        repository.requestTypesAnswer = { Resource.Error("Masalah koneksi internet", isOffline = true) }

        val result = useCase()

        assertTrue(result is Resource.Error)
        assertTrue((result as Resource.Error).isOffline)
    }
}
