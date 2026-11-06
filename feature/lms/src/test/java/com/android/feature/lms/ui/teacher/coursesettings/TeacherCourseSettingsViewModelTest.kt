package com.android.feature.lms.ui.teacher.coursesettings

import android.net.Uri
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.lms.record
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeacherCourseSettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val createPresignedUrl = mockk<CreatePresignedUrlUseCase>(relaxed = true)
    private val preview = mockk<Uri>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TeacherCourseSettingsViewModel(
        getCourseDetailUseCase = mockk(relaxed = true),
        updateCourseUseCase = mockk(relaxed = true),
        performCourseActionUseCase = mockk(relaxed = true),
        createPresignedUrlUseCase = createPresignedUrl,
        uploadOkHttpClient = mockk(relaxed = true),
    )

    private fun refusedWith(picked: PickedFile, message: String) = runTest {
        val vm = viewModel()
        val effects = record(vm.effect)

        vm.pickCover(picked, preview)
        advanceUntilIdle()

        assertEquals(listOf(TeacherCourseSettingsEffect.ShowToast(message)), effects)
        verify(exactly = 0) { createPresignedUrl(any()) }
    }

    @Test
    fun `a cover that could not be read says so instead of crashing`() = refusedWith(
        PickedFile.Unreadable("sampul.jpg", "image/jpeg"),
        "Gambar tidak bisa dibaca. Pastikan gambar tersedia di perangkat, lalu coba lagi.",
    )

    @Test
    fun `a cover the reader stopped at the limit is refused on its size`() = refusedWith(
        PickedFile.TooLarge("sampul.jpg", "image/jpeg"),
        "Ukuran gambar melebihi 10MB.",
    )

    @Test
    fun `a cover over the limit is refused before anything is uploaded`() = refusedWith(
        PickedFile.Read("sampul.png", "image/png", ByteArray((MAX_COVER_BYTES + 1).toInt())),
        "Ukuran gambar melebihi 10MB.",
    )

    @Test
    fun `a cover in an unsupported format is refused on its format`() = refusedWith(
        PickedFile.Read("sampul.gif", "image/gif", ByteArray(8)),
        "Format gambar tidak didukung. Gunakan JPG, PNG, atau WEBP.",
    )
}
