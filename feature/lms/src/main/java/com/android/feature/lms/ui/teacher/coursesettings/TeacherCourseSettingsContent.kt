package com.android.feature.lms.ui.teacher.coursesettings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.ui.components.CourseCoverImage
import com.android.feature.lms.ui.components.LmsErrorState
import com.android.feature.lms.ui.components.LmsRowsShimmer
import com.android.feature.lms.ui.teacher.components.TeacherBackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCourseSettingsContent(
    uiState: TeacherCourseSettingsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPickCover: () -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSave: () -> Unit,
    onRequestArchiveConfirm: () -> Unit,
    onDismissArchiveConfirm: () -> Unit,
    onConfirmArchiveToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Pengaturan Kelas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { TeacherBackButton(onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        when {
            uiState.isLoading && uiState.course == null -> LmsRowsShimmer(
                modifier = Modifier.fillMaxSize().padding(padding),
            )

            uiState.error != null && uiState.course == null -> LmsErrorState(
                message = uiState.error,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize().padding(padding),
            )

            uiState.course != null -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    CoverSection(
                        coverImage = uiState.coverPreview,
                        isUploading = uiState.isUploadingCover,
                        onPickCover = onPickCover,
                    )
                }

                item {
                    // Per item, so the cover photo above stays full-bleed while the form below it
                    // is bounded. These are plain Material fields and buttons, not the design
                    // system's own, so nothing here carries a cap already.
                    DescriptionSection(
                        value = uiState.descriptionInput,
                        onValueChange = onDescriptionChange,
                        modifier = Modifier.padding(horizontal = 16.dp).contentWidth(),
                    )
                }

                item {
                    Button(
                        onClick = onSave,
                        enabled = uiState.hasUnsavedChanges && !uiState.isSaving,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).contentWidth(),
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Simpan Perubahan")
                        }
                    }
                }

                item {
                    ArchiveSection(
                        isArchived = uiState.isArchived,
                        isPerforming = uiState.isPerformingAction,
                        onClick = onRequestArchiveConfirm,
                        modifier = Modifier.padding(horizontal = 16.dp).contentWidth(),
                    )
                }
            }
        }
    }

    if (uiState.showArchiveConfirm) {
        ArchiveConfirmDialog(
            isArchived = uiState.isArchived,
            onConfirm = onConfirmArchiveToggle,
            onDismiss = onDismissArchiveConfirm,
        )
    }
}

private val CoverHeight = 160.dp

@Composable
private fun CoverSection(coverImage: String, isUploading: Boolean, onPickCover: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(CoverHeight)) {
        CourseCoverImage(coverImage = coverImage, modifier = Modifier.fillMaxSize())

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            if (isUploading) {
                CircularProgressIndicator(color = Color.White)
            } else {
                OutlinedButton(
                    onClick = onPickCover,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = BackgroundPaperLight.copy(alpha = 0.9f),
                        contentColor = TextPrimaryLight,
                    ),
                ) {
                    Icon(imageVector = Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ganti Foto Sampul")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DescriptionSection(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = "Deskripsi Kelas",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Ceritakan tentang kelas ini…") },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = DividerLight,
                cursorColor = Primary,
            ),
        )
        Text(
            text = "${value.length}/2000",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondaryLight,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ArchiveSection(isArchived: Boolean, isPerforming: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            text = if (isArchived) "Kelas Diarsipkan" else "Arsipkan Kelas",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isArchived) {
                "Kelas ini sedang diarsipkan dan tidak aktif bagi siswa. Pulihkan untuk mengaktifkannya kembali."
            } else {
                "Kelas yang diarsipkan tidak lagi tampil aktif bagi siswa, tapi seluruh data (materi, tugas, dan nilai) tetap tersimpan."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryLight,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onClick,
            enabled = !isPerforming,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Error),
            border = BorderStroke(1.dp, Error),
        ) {
            if (isPerforming) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Error)
            } else {
                Icon(
                    imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isArchived) "Pulihkan Kelas" else "Arsipkan Kelas")
            }
        }
    }
}

@Composable
private fun ArchiveConfirmDialog(isArchived: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPaperLight,
        title = { Text(if (isArchived) "Pulihkan Kelas?" else "Arsipkan Kelas?") },
        text = {
            Text(
                if (isArchived) {
                    "Kelas akan aktif kembali dan tampil bagi siswa seperti biasa."
                } else {
                    "Siswa tidak akan lagi melihat kelas ini sebagai kelas aktif. Anda bisa memulihkannya kapan saja."
                },
                color = TextSecondaryLight,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = if (isArchived) "Pulihkan" else "Arsipkan",
                    color = if (isArchived) Primary else Error,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
