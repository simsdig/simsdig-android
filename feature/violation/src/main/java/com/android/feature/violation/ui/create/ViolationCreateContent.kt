package com.android.feature.violation.ui.create

import androidx.compose.ui.res.painterResource
import com.android.feature.violation.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.DropdownField
import com.android.core.designsystem.components.DropdownOption
import com.android.core.designsystem.components.TextInputField
import com.android.feature.violation.ui.create.components.PhotoEvidenceField
import com.android.feature.violation.ui.create.components.StudentPickerField
import com.android.feature.violation.ui.create.components.ViolationDateField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationCreateContent(
    uiState: ViolationCreateUiState,
    actions: ViolationCreateActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Laporkan Pelanggaran") },
                navigationIcon = {
                    IconButton(onClick = actions.onNavigateBack, enabled = !uiState.isSubmitting) {
                        Icon(painterResource(R.drawable.ic_violation_back), contentDescription = "Kembali")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.HEADER_SPACING),
            verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
        ) {
            StudentPickerField(
                label = "Siswa",
                selected = uiState.selectedStudents,
                query = uiState.studentQuery,
                results = uiState.studentResults,
                isSearching = uiState.isSearchingStudents,
                searchError = uiState.studentSearchError,
                canAddMore = uiState.canAddStudent,
                onQueryChange = actions.onStudentQueryChange,
                onToggle = actions.onToggleStudent,
                errorMessage = uiState.errors.students
            )

            TypeSection(uiState = uiState, actions = actions)

            ViolationDateField(
                label = "Tanggal",
                value = uiState.date,
                maxDate = uiState.today,
                onDateSelected = actions.onSelectDate,
                onOpen = actions.onDatePickerOpened,
                errorMessage = uiState.errors.date
            )

            TextInputField(
                value = uiState.description,
                onValueChange = actions.onDescriptionChange,
                label = "Deskripsi",
                placeholder = "Ceritakan kejadiannya (opsional)",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                helperText = uiState.descriptionCounter,
                isError = uiState.errors.description != null,
                errorMessage = uiState.errors.description
            )

            PhotoEvidenceField(
                label = "Foto Bukti",
                photos = uiState.photos,
                canAddPhoto = uiState.canAddPhoto,
                onAdd = actions.onPickPhoto,
                onRetry = actions.onRetryPhoto,
                onRemove = actions.onRemovePhoto,
                errorMessage = uiState.errors.photos
            )

            if (uiState.hasFailedUpload) {
                Text(
                    text = "Ada foto yang gagal diunggah. Coba lagi atau hapus foto itu sebelum menyimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            ButtonCustom(
                text = if (uiState.isSubmitting) "Menyimpan..." else "Simpan",
                onClick = actions.onSubmit,
                enabled = uiState.canSubmit,
                isFullWidth = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TypeSection(uiState: ViolationCreateUiState, actions: ViolationCreateActions) {
    when {
        uiState.typesError != null && uiState.types.isEmpty() -> Column {
            Text(
                text = uiState.typesError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = actions.onReloadTypes) { Text("Muat ulang jenis pelanggaran") }
        }
        uiState.isLoadingTypes && uiState.types.isEmpty() -> CircularProgressIndicator(
            modifier = Modifier.padding(vertical = 8.dp)
        )
        else -> DropdownField(
            label = "Jenis Pelanggaran",
            selectedValue = uiState.selectedTypeId,
            options = uiState.types.map { DropdownOption(it.id, "${it.name} (${it.points} poin)") },
            onValueSelected = actions.onSelectType,
            placeholder = "Pilih jenis pelanggaran",
            isError = uiState.errors.type != null,
            errorMessage = uiState.errors.type
        )
    }
}
