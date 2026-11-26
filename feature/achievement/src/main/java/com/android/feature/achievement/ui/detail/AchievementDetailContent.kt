package com.android.feature.achievement.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.LoadingAnimation
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.achievement.R
import com.android.feature.achievement.ui.components.AchievementStatus
import com.android.feature.achievement.ui.components.AchievementStatusBadge
import com.android.feature.achievement.ui.components.ButtonCustom

/** What the moderation controls report; defaulted so a preview names only what it shows. */
data class AchievementModerationActions(
    val onApprove: () -> Unit = {},
    val onOpenReject: () -> Unit = {},
    val onRejectNoteChange: (String) -> Unit = {},
    val onDismissReject: () -> Unit = {},
    val onSubmitReject: () -> Unit = {},
    val onRequestDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementDetailContent(
    uiState: AchievementDetailUiState,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit = {},
    onOpenAttachment: (String) -> Unit = {},
    moderation: AchievementModerationActions = AchievementModerationActions(),
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Prestasi",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                actions = {
                    if (uiState.canEdit) {
                        TextButton(onClick = onEdit) {
                            Text(
                                text = "Ubah",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = Primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        bottomBar = {
            if (uiState.canVerify) {
                VerifyBar(
                    isActing = uiState.isActing,
                    onApprove = moderation.onApprove,
                    onReject = moderation.onOpenReject
                )
            }
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingAnimation(modifier = Modifier.size(120.dp))
                    }
                }

                uiState.achievement != null -> {
                    AchievementDetailView(
                        achievement = uiState.achievement,
                        onOpenAttachment = onOpenAttachment,
                        canDelete = uiState.canDelete,
                        isActing = uiState.isActing,
                        onDelete = moderation.onRequestDelete
                    )
                }

                uiState.error != null -> {
                    ErrorView(error = uiState.error, isForbidden = uiState.isForbidden)
                }
            }
        }
    }

    if (uiState.rejectDialog.isVisible) {
        RejectDialog(
            state = uiState.rejectDialog,
            isActing = uiState.isActing,
            onNoteChange = moderation.onRejectNoteChange,
            onDismiss = moderation.onDismissReject,
            onSubmit = moderation.onSubmitReject
        )
    }

    if (uiState.isDeleteConfirmVisible) {
        AlertDialog(
            onDismissRequest = moderation.onDismissDelete,
            title = {
                Text(
                    text = "Hapus Prestasi?",
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily
                )
            },
            text = {
                Text(
                    text = "Prestasi \"${uiState.achievement?.name.orEmpty()}\" akan dihapus permanen " +
                        "beserta foto dan sertifikatnya.",
                    fontSize = 14.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight
                )
            },
            confirmButton = {
                TextButton(onClick = moderation.onConfirmDelete, enabled = !uiState.isActing) {
                    Text(
                        text = "Hapus",
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CustomFontFamily,
                        color = Error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = moderation.onDismissDelete) {
                    Text(text = "Batal", fontFamily = CustomFontFamily, color = TextSecondaryLight)
                }
            }
        )
    }
}

@Composable
private fun VerifyBar(isActing: Boolean, onApprove: () -> Unit, onReject: () -> Unit) {
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onReject,
                enabled = !isActing,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Error.copy(alpha = if (isActing) 0.4f else 1f))
            ) {
                Text(
                    text = "Tolak",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = Error.copy(alpha = if (isActing) 0.4f else 1f)
                )
            }

            ButtonCustom(
                text = "Setujui",
                onClick = onApprove,
                enabled = !isActing,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RejectDialog(
    state: RejectDialogState,
    isActing: Boolean,
    onNoteChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tolak Prestasi",
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    label = { Text("Alasan penolakan", fontFamily = CustomFontFamily) },
                    isError = state.error != null,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                state.error?.let { error ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = error,
                        fontSize = 12.sp,
                        fontFamily = CustomFontFamily,
                        color = Error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = state.canSubmit && !isActing) {
                Text(
                    text = "Tolak",
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = if (state.canSubmit && !isActing) Error else TextSecondaryLight
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isActing) {
                Text(text = "Batal", fontFamily = CustomFontFamily, color = TextSecondaryLight)
            }
        }
    )
}

@Composable
private fun AchievementDetailView(
    achievement: AchievementDetailData,
    onOpenAttachment: (String) -> Unit,
    canDelete: Boolean,
    isActing: Boolean,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AchievementPhoto(photoUrl = achievement.photoUrl, name = achievement.name)

        DetailCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = achievement.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    lineHeight = 24.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                AchievementStatusBadge(status = achievement.status)
            }

            achievement.rankLabel?.let { rankLabel ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = rankLabel,
                    fontSize = 14.sp,
                    fontWeight = if (achievement.isRankNone) FontWeight.Normal else FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = if (achievement.isRankNone) TextSecondaryLight else Primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = DividerLight)
            Spacer(modifier = Modifier.height(14.dp))

            InfoRow(label = "Bidang", value = achievement.type.label)
            InfoRow(label = "Tingkat", value = achievement.level.label)
            InfoRow(label = "Tanggal", value = achievement.date)
            InfoRow(label = "Penyelenggara", value = achievement.organizer)
            InfoRow(label = "Jenis Prestasi", value = achievement.participantType.label, isLast = true)
        }

        if (achievement.showsParticipants) {
            DetailCard {
                SectionTitle(title = "Peserta")
                Spacer(modifier = Modifier.height(12.dp))

                achievement.memberNames.forEachIndexed { index, name ->
                    if (index > 0) Spacer(modifier = Modifier.height(10.dp))
                    ParticipantRow(name = name)
                }
            }
        }

        if (achievement.status == AchievementStatus.REJECTED && achievement.rejectionNote != null) {
            DetailCard {
                SectionTitle(title = "Alasan Ditolak", color = Error)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = achievement.rejectionNote,
                    fontSize = 13.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    lineHeight = 19.sp
                )
            }
        }

        achievement.attachmentUrl?.takeIf { it.isNotBlank() }?.let { attachmentUrl ->
            Spacer(modifier = Modifier.height(4.dp))
            ButtonCustom(
                text = "Lihat Sertifikat",
                onClick = { onOpenAttachment(attachmentUrl) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (canDelete) {
            OutlinedButton(
                onClick = onDelete,
                enabled = !isActing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Error.copy(alpha = if (isActing) 0.4f else 1f))
            ) {
                Text(
                    text = "Hapus",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = Error.copy(alpha = if (isActing) 0.4f else 1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AchievementPhoto(photoUrl: String?, name: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .background(Primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_star_24),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(48.dp)
            )
        }
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BackgroundPaperLight,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SectionTitle(title: String, color: Color = TextPrimaryLight) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = CustomFontFamily,
        color = color
    )
}

@Composable
private fun InfoRow(label: String, value: String, isLast: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
            modifier = Modifier.weight(1f)
        )
    }
    if (!isLast) Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun ParticipantRow(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.trim().take(1).uppercase(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = Primary
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = name,
            fontSize = 13.sp,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight
        )
    }
}

@Composable
private fun ErrorView(error: String, isForbidden: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(
                id = if (isForbidden) R.drawable.ic_warning_24 else R.drawable.ic_error_24
            ),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = if (isForbidden) Warning else Error
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isForbidden) "Tidak dapat dibuka" else "Gagal memuat prestasi",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = error,
            fontSize = 13.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
    }
}
