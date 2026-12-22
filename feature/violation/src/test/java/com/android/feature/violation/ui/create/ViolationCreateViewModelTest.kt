package com.android.feature.violation.ui.create

import com.android.core.common.FieldError
import com.android.core.common.Resource
import com.android.core.common.files.PickedFile
import com.android.core.common.upload.CreatePresigned
import com.android.core.common.upload.CreatePresignedUrlUseCase
import com.android.feature.violation.NEAR_MIDNIGHT_UTC
import com.android.feature.violation.STUDENT_ANDI
import com.android.feature.violation.STUDENT_BUDI
import com.android.feature.violation.TYPE_LATE
import com.android.feature.violation.TYPE_UNIFORM
import com.android.feature.violation.domain.model.CreateViolationReport
import com.android.feature.violation.domain.model.ViolationReport
import com.android.feature.violation.domain.model.ViolationRules
import com.android.feature.violation.domain.model.ViolationStatus
import com.android.feature.violation.domain.model.ViolationTypeRef
import com.android.feature.violation.domain.usecase.CreateViolationReportUseCase
import com.android.feature.violation.domain.usecase.GetViolationTypesUseCase
import com.android.feature.violation.domain.usecase.SearchViolationStudentsUseCase
import com.android.feature.violation.error
import com.android.feature.violation.jpeg
import com.android.feature.violation.presigned
import com.android.feature.violation.recordEffects
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import com.android.core.common.time.SchoolTimeZone
import com.android.core.common.time.ServerClock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ViolationCreateViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val searchStudents = mockk<SearchViolationStudentsUseCase>()
    private val getTypes = mockk<GetViolationTypesUseCase>()
    private val createReport = mockk<CreateViolationReportUseCase>()
    private val createPresigned = mockk<CreatePresignedUrlUseCase>()
    private val client = mockk<OkHttpClient>()

    private var putCode = 200
    private var hangPuts = false
    private val calls = mutableListOf<Call>()
    private var now: Instant = NEAR_MIDNIGHT_UTC
    private val schoolTimeZone = SchoolTimeZone(school = { "https://sman1.example.sch.id/" })
    private var keyCounter = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { searchStudents(any()) } returns flowOf(Resource.Success(listOf(STUDENT_ANDI, STUDENT_BUDI)))
        every { getTypes() } returns flowOf(Resource.Success(listOf(TYPE_LATE, TYPE_UNIFORM)))
        every { createPresigned(any()) } answers { flowOf(Resource.Success(presigned("staging/k${++keyCounter}"))) }
        every { client.newCall(any()) } answers {
            val request = firstArg<Request>()
            val call = mockk<Call>(relaxed = true)
            every { call.enqueue(any()) } answers {
                calls += call
                if (hangPuts) return@answers
                val response = Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(putCode)
                    .message("")
                    .body("".toResponseBody(null))
                    .build()
                firstArg<Callback>().onResponse(call, response)
            }
            call
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ViolationCreateViewModel(
        searchStudentsUseCase = searchStudents,
        getTypesUseCase = getTypes,
        createReportUseCase = createReport,
        createPresignedUrlUseCase = createPresigned,
        uploadOkHttpClient = client,
        serverClock = ServerClock(elapsedRealtime = { 0L }, wallClock = { now.toEpochMilli() }),
        schoolTimeZone = schoolTimeZone
    )

    private fun created() = ViolationReport(
        id = "vr_1",
        date = LocalDate.of(2026, 12, 16),
        status = ViolationStatus.PENDING,
        description = null,
        photos = emptyList(),
        reviewNote = null,
        reportedById = null,
        reporterName = null,
        reviewerName = null,
        type = ViolationTypeRef("vt_1", "Terlambat", 5),
        students = emptyList()
    )

    private fun ViolationCreateViewModel.fillRequired() {
        onToggleStudent(STUDENT_ANDI)
        onSelectType(TYPE_LATE.id)
    }

    // ---- date ----

    @Test
    fun `the date defaults to today on the school clock, not the phone's UTC day`() = runTest {
        val vm = viewModel()

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.date)
        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 15), NEAR_MIDNIGHT_UTC.atZone(java.time.ZoneOffset.UTC).toLocalDate())
    }

    @Test
    fun `a future day is refused and the date stays where it was`() = runTest {
        val vm = viewModel()

        vm.onSelectDate(LocalDate.of(2026, 12, 17))

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.date)
        assertEquals("Tanggal tidak boleh di masa depan", vm.uiState.value.errors.date)
    }

    @Test
    fun `a past day is taken and clears an earlier date error`() = runTest {
        val vm = viewModel()
        vm.onSelectDate(LocalDate.of(2026, 12, 17))

        vm.onSelectDate(LocalDate.of(2026, 12, 10))

        assertEquals(LocalDate.of(2026, 12, 10), vm.uiState.value.date)
        assertNull(vm.uiState.value.errors.date)
    }

    // ---- canSubmit ----

    @Test
    fun `save needs at least one student and a type`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canSubmit)

        vm.onToggleStudent(STUDENT_ANDI)
        assertFalse(vm.uiState.value.canSubmit)

        vm.onSelectType(TYPE_LATE.id)
        assertTrue(vm.uiState.value.canSubmit)

        vm.onToggleStudent(STUDENT_ANDI)
        assertFalse("removing the only student takes it away again", vm.uiState.value.canSubmit)
    }

    @Test
    fun `save stays off while a photo is still uploading`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()

        vm.onPickPhoto(jpeg())

        assertTrue(vm.uiState.value.isUploading)
        assertFalse(vm.uiState.value.canSubmit)

        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUploading)
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun `a failed upload blocks save until it is retried or removed`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()
        putCode = 500
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()

        val failed = vm.uiState.value.photos.single()
        assertEquals(PhotoStatus.FAILED, failed.status)
        assertFalse(vm.uiState.value.canSubmit)

        putCode = 200
        vm.onRetryPhoto(failed.id)
        assertEquals(PhotoStatus.UPLOADING, vm.uiState.value.photos.single().status)
        advanceUntilIdle()

        assertEquals(PhotoStatus.UPLOADED, vm.uiState.value.photos.single().status)
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun `removing a failed photo unblocks save`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()
        putCode = 500
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()

        vm.onRemovePhoto(vm.uiState.value.photos.single().id)

        assertTrue(vm.uiState.value.photos.isEmpty())
        assertTrue(vm.uiState.value.canSubmit)
    }

    @Test
    fun `a presign that Core refuses marks the photo failed with its message`() = runTest {
        every { createPresigned(any()) } returns flowOf(error("Ukuran file melebihi batas maksimal"))
        val vm = viewModel()
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()

        val photo = vm.uiState.value.photos.single()
        assertEquals(PhotoStatus.FAILED, photo.status)
        assertEquals("Ukuran file melebihi batas maksimal", photo.error)
    }

    @Test
    fun `the presign asks for the VIOLATION upload type with the file's own size and mime`() = runTest {
        val sent = slot<CreatePresigned>()
        every { createPresigned(capture(sent)) } returns flowOf(Resource.Success(presigned()))
        val vm = viewModel()

        vm.onPickPhoto(jpeg(name = "a.jpg", size = 40))
        advanceUntilIdle()

        assertEquals(CreatePresigned("a.jpg", 40L, ViolationRules.UPLOAD_TYPE, "image/jpeg"), sent.captured)
    }

    // ---- photo limits ----

    @Test
    fun `a sixth photo is refused and the add button is gone at five`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        repeat(ViolationRules.MAX_PHOTOS) { vm.onPickPhoto(jpeg("f$it.jpg")) }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canAddPhoto)

        vm.onPickPhoto(jpeg("sixth.jpg"))
        advanceUntilIdle()

        assertEquals(ViolationRules.MAX_PHOTOS, vm.uiState.value.photos.size)
        assertEquals(listOf(ViolationCreateEffect.ShowToast("Maksimal 5 foto bukti", isError = true)), effects)
    }

    @Test
    fun `a file over 10 MB is refused before any upload starts`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.onPickPhoto(PickedFile.TooLarge("besar.jpg", "image/jpeg"))
        vm.onPickPhoto(PickedFile.Read("besar.jpg", "image/jpeg", ByteArray(ViolationRules.MAX_PHOTO_BYTES.toInt() + 1)))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.photos.isEmpty())
        assertEquals(2, effects.size)
        assertEquals(
            ViolationCreateEffect.ShowToast("Ukuran foto terlalu besar. Maksimal 10 MB.", isError = true),
            effects.first()
        )
        verify(exactly = 0) { createPresigned(any()) }
    }

    @Test
    fun `a gif or a pdf is refused by mime type`() = runTest {
        val vm = viewModel()
        val effects = recordEffects(vm.effect)

        vm.onPickPhoto(PickedFile.Read("a.gif", "image/gif", ByteArray(4)))
        vm.onPickPhoto(PickedFile.Read("a.pdf", "application/pdf", ByteArray(4)))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.photos.isEmpty())
        assertEquals(
            List(2) { ViolationCreateEffect.ShowToast("Format foto tidak didukung (JPG, PNG, atau WebP).", true) },
            effects
        )
    }

    @Test
    fun `webp and png are accepted`() = runTest {
        val vm = viewModel()

        vm.onPickPhoto(PickedFile.Read("a.webp", "image/webp", ByteArray(4)))
        vm.onPickPhoto(PickedFile.Read("a.png", "image/png", ByteArray(4)))
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.photos.size)
    }

    // ---- submit ----

    @Test
    fun `submit sends the students, type, date and only the keys of uploaded photos`() = runTest {
        val sent = slot<CreateViolationReport>()
        every { createReport(capture(sent)) } returns flowOf(Resource.Success(created()))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onToggleStudent(STUDENT_ANDI)
        vm.onToggleStudent(STUDENT_BUDI)
        vm.onSelectType(TYPE_UNIFORM.id)
        vm.onSelectDate(LocalDate.of(2026, 12, 14))
        vm.onDescriptionChange("  Tidak memakai dasi  ")
        vm.onPickPhoto(jpeg("a.jpg"))
        advanceUntilIdle()
        val uploadedKey = vm.uiState.value.photos.single().key
        putCode = 500
        vm.onPickPhoto(jpeg("b.jpg"))
        advanceUntilIdle()
        vm.onRemovePhoto(vm.uiState.value.photos.last().id)

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            CreateViolationReport(
                violationTypeId = TYPE_UNIFORM.id,
                studentIds = listOf(STUDENT_ANDI.id, STUDENT_BUDI.id),
                date = LocalDate.of(2026, 12, 14),
                description = "Tidak memakai dasi",
                photoKeys = listOf(uploadedKey!!)
            ),
            sent.captured
        )
    }

    @Test
    fun `a blank description is sent as none`() = runTest {
        val sent = slot<CreateViolationReport>()
        every { createReport(capture(sent)) } returns flowOf(Resource.Success(created()))
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()
        vm.onDescriptionChange("   ")

        vm.onSubmit()
        advanceUntilIdle()

        assertNull(sent.captured.description)
    }

    @Test
    fun `the description is held to 1000 characters`() = runTest {
        val vm = viewModel()

        vm.onDescriptionChange("a".repeat(1200))

        assertEquals(ViolationRules.MAX_DESCRIPTION_LENGTH, vm.uiState.value.description.length)
        assertEquals("1000/1000", vm.uiState.value.descriptionCounter)
    }

    @Test
    fun `submitting with the required fields missing sends nothing and marks the fields`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onSubmit()
        advanceUntilIdle()

        verify(exactly = 0) { createReport(any()) }
        assertEquals("Pilih minimal 1 siswa", vm.uiState.value.errors.students)
        assertEquals("Pilih jenis pelanggaran", vm.uiState.value.errors.type)
    }

    @Test
    fun `success toasts, then asks the screen to go back, and files exactly one report`() = runTest {
        every { createReport(any()) } returns flowOf(Resource.Success(created()))
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ViolationCreateEffect.ShowToast("Laporan pelanggaran berhasil dikirim"),
                ViolationCreateEffect.Submitted
            ),
            effects
        )
        verify(exactly = 1) { createReport(any()) }
    }

    // ---- server errors ----

    @Test
    fun `E-540014 lands under the date field and not in a toast`() = runTest {
        every { createReport(any()) } returns flowOf(
            error(
                "Tanggal tidak boleh di masa depan",
                code = "E-540014",
                fieldErrors = listOf(FieldError("date", "Tanggal tidak boleh di masa depan"))
            )
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals("Tanggal tidak boleh di masa depan", vm.uiState.value.errors.date)
        assertTrue(effects.isEmpty())
        assertFalse(vm.uiState.value.isSubmitting)
        verify(exactly = 1) { createReport(any()) }
    }

    @Test
    fun `E-540004 lands under the type, reloads the types and drops a type that is gone`() = runTest {
        every { createReport(any()) } returns flowOf(
            error(
                "Jenis pelanggaran ini sudah tidak aktif",
                code = "E-540004",
                fieldErrors = listOf(FieldError("violationTypeId", "Jenis pelanggaran ini sudah tidak aktif"))
            )
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        advanceUntilIdle()
        vm.fillRequired()
        every { getTypes() } returns flowOf(Resource.Success(listOf(TYPE_UNIFORM)))

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals("Jenis pelanggaran ini sudah tidak aktif", vm.uiState.value.errors.type)
        assertEquals(listOf(TYPE_UNIFORM), vm.uiState.value.types)
        assertNull(vm.uiState.value.selectedTypeId)
        assertTrue(effects.isEmpty())
        verify(exactly = 2) { getTypes() }
    }

    @Test
    fun `a code without a field error still goes under its field by the code`() = runTest {
        every { createReport(any()) } returns flowOf(error("Sebagian siswa yang dipilih tidak ditemukan", "E-540006"))
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals("Sebagian siswa yang dipilih tidak ditemukan", vm.uiState.value.errors.students)
    }

    @Test
    fun `E-540013 lands under the photos`() = runTest {
        every { createReport(any()) } returns flowOf(
            error("Foto bukti tidak valid", "E-540013", listOf(FieldError("photos", "Foto bukti tidak valid")))
        )
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals("Foto bukti tidak valid", vm.uiState.value.errors.photos)
    }

    @Test
    fun `an unknown failure shows the server's message as a toast and keeps the form`() = runTest {
        every { createReport(any()) } returns flowOf(
            error("Terjadi kesalahan server", "E-999999")
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(
            listOf(
                ViolationCreateEffect.ShowToast("Terjadi kesalahan server", true)
            ),
            effects
        )
        assertEquals(listOf(STUDENT_ANDI), vm.uiState.value.selectedStudents)
        assertTrue(vm.uiState.value.canSubmit)
    }

    // ---- school midnight ----

    @Test
    fun `an untouched date follows school today past midnight when the picker opens`() = runTest {
        val vm = viewModel()
        now = Instant.parse("2026-12-16T17:00:00Z")

        vm.refreshToday()

        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.date)
    }

    @Test
    fun `a date the user picked stays put when today moves on, and later days open up`() = runTest {
        val vm = viewModel()
        vm.onSelectDate(LocalDate.of(2026, 12, 10))
        now = Instant.parse("2026-12-16T17:00:00Z")

        vm.refreshToday()

        assertEquals(LocalDate.of(2026, 12, 10), vm.uiState.value.date)
        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.today)
    }

    @Test
    fun `save reads today again, so a form left open overnight sends the new day`() = runTest {
        val sent = slot<CreateViolationReport>()
        every { createReport(capture(sent)) } returns flowOf(Resource.Success(created()))
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()
        now = Instant.parse("2026-12-16T17:00:00Z")

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(LocalDate.of(2026, 12, 17), sent.captured.date)
    }

    @Test
    fun `a day that was future at open is accepted once the school clock reaches it`() = runTest {
        val vm = viewModel()
        now = Instant.parse("2026-12-16T17:00:00Z")

        vm.onSelectDate(LocalDate.of(2026, 12, 17))

        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.date)
        assertNull(vm.uiState.value.errors.date)
    }

    // ---- the school's own zone (SG-722) ----

    /** 23:30 WIB is already 00:30 the next day in Makassar: on a fixed WITA the form offered a day Core refuses with E-540014. */
    @Test
    fun `a WIB school before its midnight gets today, and tomorrow is refused`() = runTest {
        schoolTimeZone.onSchoolZone("Asia/Jakarta")
        now = Instant.parse("2026-12-16T16:30:00Z")
        val vm = viewModel()

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.date)

        vm.onSelectDate(LocalDate.of(2026, 12, 17))

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.date)
        assertEquals("Tanggal tidak boleh di masa depan", vm.uiState.value.errors.date)
    }

    @Test
    fun `a WIB school before its midnight sends today on save`() = runTest {
        val sent = slot<CreateViolationReport>()
        every { createReport(capture(sent)) } returns flowOf(Resource.Success(created()))
        schoolTimeZone.onSchoolZone("Asia/Jakarta")
        now = Instant.parse("2026-12-16T16:30:00Z")
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(LocalDate.of(2026, 12, 16), sent.captured.date)
    }

    /** 00:30 WIT is still 23:30 the day before in Makassar: on a fixed WITA the school's today could not be picked. */
    @Test
    fun `a WIT school just past its midnight gets the new day and can pick it`() = runTest {
        schoolTimeZone.onSchoolZone("Asia/Jayapura")
        now = Instant.parse("2026-12-16T15:30:00Z")
        val vm = viewModel()

        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.date)

        vm.onSelectDate(LocalDate.of(2026, 12, 16))
        vm.onSelectDate(LocalDate.of(2026, 12, 17))

        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.date)
        assertNull(vm.uiState.value.errors.date)
    }

    @Test
    fun `with no zone received yet Makassar decides, as before`() = runTest {
        now = Instant.parse("2026-12-16T15:30:00Z")

        val vm = viewModel()

        assertEquals(LocalDate.of(2026, 12, 16), vm.uiState.value.today)
    }

    @Test
    fun `a zone that arrives while the form is open is used when the picker opens`() = runTest {
        now = Instant.parse("2026-12-16T15:30:00Z")
        val vm = viewModel()

        schoolTimeZone.onSchoolZone("Asia/Jayapura")
        vm.refreshToday()

        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 17), vm.uiState.value.date)
    }

    // ---- photos Core rejects, cancelled uploads ----

    @Test
    fun `E-540013 turns the uploaded photos back into failed ones so retry re-uploads them`() = runTest {
        every { createReport(any()) } returns flowOf(
            error("Foto bukti tidak valid", "E-540013", listOf(FieldError("photos", "Foto bukti tidak valid")))
        )
        val vm = viewModel()
        advanceUntilIdle()
        vm.fillRequired()
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()

        vm.onSubmit()
        advanceUntilIdle()

        val photo = vm.uiState.value.photos.single()
        assertEquals(PhotoStatus.FAILED, photo.status)
        assertNull(photo.key)
        assertEquals("Foto bukti tidak valid", vm.uiState.value.errors.photos)
        assertFalse(vm.uiState.value.canSubmit)

        vm.onRetryPhoto(photo.id)
        advanceUntilIdle()

        assertEquals(PhotoStatus.UPLOADED, vm.uiState.value.photos.single().status)
        assertTrue(vm.uiState.value.canSubmit)
        verify(exactly = 2) { createPresigned(any()) }
    }

    @Test
    fun `E-100026 does the same and shows Core's message under the photos`() = runTest {
        every { createReport(any()) } returns flowOf(
            error("Isi berkas tidak sesuai dengan jenis berkas yang diunggah", "E-100026")
        )
        val vm = viewModel()
        val effects = recordEffects(vm.effect)
        advanceUntilIdle()
        vm.fillRequired()
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals(PhotoStatus.FAILED, vm.uiState.value.photos.single().status)
        assertEquals(
            "Isi berkas tidak sesuai dengan jenis berkas yang diunggah",
            vm.uiState.value.errors.photos
        )
        assertTrue(effects.isEmpty())
    }

    @Test
    fun `removing a photo mid-upload cancels its transfer`() = runTest {
        hangPuts = true
        val vm = viewModel()
        vm.onPickPhoto(jpeg())
        advanceUntilIdle()
        assertEquals(PhotoStatus.UPLOADING, vm.uiState.value.photos.single().status)

        vm.onRemovePhoto(vm.uiState.value.photos.single().id)
        advanceUntilIdle()

        verify { calls.single().cancel() }
        assertTrue(vm.uiState.value.photos.isEmpty())
    }

    // ---- students ----

    @Test
    fun `a search runs the use case with the trimmed query, and none when blank`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onStudentQueryChange("  and ")
        advanceUntilIdle()

        verify { searchStudents(null) }
        verify { searchStudents("and") }
    }

    @Test
    fun `picking the same student twice removes it`() = runTest {
        val vm = viewModel()

        vm.onToggleStudent(STUDENT_ANDI)
        vm.onToggleStudent(STUDENT_BUDI)
        vm.onToggleStudent(STUDENT_ANDI)

        assertEquals(listOf(STUDENT_BUDI), vm.uiState.value.selectedStudents)
    }
}
