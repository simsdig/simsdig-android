package com.android.feature.violation.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.feature.violation.domain.model.StudentOption
import com.android.feature.violation.domain.model.ViolationType
import com.android.feature.violation.ui.create.PhotoStatus
import com.android.feature.violation.ui.create.ViolationCreateActions
import com.android.feature.violation.ui.create.ViolationCreateContent
import com.android.feature.violation.ui.create.ViolationCreateErrors
import com.android.feature.violation.ui.create.ViolationCreateUiState
import com.android.feature.violation.ui.create.ViolationPhoto
import java.time.LocalDate

private val today = LocalDate.of(2026, 12, 16)

private val students = listOf(
    StudentOption("s1", "Andi Saputra", "0012345678", "X IPA 1"),
    StudentOption("s2", "Budi Santoso", "0012345679", "X IPA 1")
)

private val types = listOf(
    ViolationType("t1", "Terlambat", 5),
    ViolationType("t2", "Tidak memakai seragam", 10)
)

private val noActions = ViolationCreateActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

private fun photo(id: Int, status: PhotoStatus) = ViolationPhoto(
    id = id,
    fileName = "bukti$id.jpg",
    mimeType = "image/jpeg",
    bytes = ByteArray(0),
    status = status,
    key = "staging/$id".takeIf { status == PhotoStatus.UPLOADED }
)

private val empty = ViolationCreateUiState(today = today, date = today, types = types, studentResults = students)

private val filled = empty.copy(
    selectedStudents = students,
    selectedTypeId = "t1",
    description = "Terlambat lebih dari 15 menit tanpa keterangan.",
    photos = listOf(photo(1, PhotoStatus.UPLOADED), photo(2, PhotoStatus.UPLOADING), photo(3, PhotoStatus.FAILED))
)

private val withErrors = empty.copy(
    errors = ViolationCreateErrors(
        students = "Pilih minimal 1 siswa",
        type = "Jenis pelanggaran ini sudah tidak aktif",
        date = "Tanggal tidak boleh di masa depan"
    )
)

@Composable
private fun Themed(dark: Boolean, state: ViolationCreateUiState) {
    CoreAppTheme(darkTheme = dark) { ViolationCreateContent(uiState = state, actions = noActions) }
}

@Preview(name = "Form kosong", showBackground = true)
@Composable
private fun CreateEmptyLight() = Themed(false, empty)

@Preview(name = "Form kosong gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CreateEmptyDark() = Themed(true, empty)

@Preview(name = "Form terisi", showBackground = true)
@Composable
private fun CreateFilledLight() = Themed(false, filled)

@Preview(name = "Form terisi gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CreateFilledDark() = Themed(true, filled)

@Preview(name = "Form galat", showBackground = true)
@Composable
private fun CreateErrorsLight() = Themed(false, withErrors)

@Preview(name = "Form galat gelap", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CreateErrorsDark() = Themed(true, withErrors)
