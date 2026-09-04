package com.android.feature.extracurricular.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.domain.model.ExtracurricularMember
import com.android.feature.extracurricular.domain.model.ExtracurricularProgram
import com.android.feature.extracurricular.domain.model.ExtracurricularSchedule
import com.android.feature.extracurricular.ui.components.ButtonCustom
import com.android.feature.extracurricular.ui.components.ProfileAvatar
import com.android.feature.extracurricular.ui.components.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtracurricularManageContent(
    uiState: ExtracurricularManageUiState,
    callbacks: ManageCallbacks,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Kelola Ekstrakurikuler",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = TextPrimaryLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        uiState.club?.title?.let { title ->
                            Text(
                                text = title,
                                fontFamily = CustomFontFamily,
                                fontSize = 12.sp,
                                color = TextSecondaryLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = callbacks.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
        bottomBar = {
            // Not on the members tab: those are written the moment they're acted on, so a save bar
            // over them would be a lie. The other two edit a draft and commit it together.
            if (uiState.tab != ManageTab.MEMBERS && uiState.hasUnsavedChanges) {
                ActivitySaveBar(
                    isSaving = uiState.isSaving,
                    onSave = callbacks.onSave,
                    onDiscard = callbacks.onDiscard,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.club == null ->
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                uiState.showError -> ManageError(
                    message = uiState.error ?: "Terjadi kesalahan",
                    onRetry = callbacks.onRetry,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                )

                uiState.club != null -> Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = uiState.tab.ordinal,
                        containerColor = BackgroundPaperLight,
                        contentColor = Primary,
                    ) {
                        ManageTab.entries.forEach { tab ->
                            Tab(
                                selected = tab == uiState.tab,
                                onClick = { callbacks.onTabChange(tab) },
                                text = {
                                    Text(
                                        text = tab.label,
                                        fontFamily = CustomFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                            )
                        }
                    }
                    when (uiState.tab) {
                        ManageTab.MEMBERS -> MembersTab(uiState = uiState, callbacks = callbacks)
                        ManageTab.ACTIVITIES -> ActivitiesTab(uiState = uiState, callbacks = callbacks)
                        ManageTab.PROFILE -> ProfileTab(uiState = uiState, callbacks = callbacks)
                    }
                }
            }
        }
    }

    ManageDialogHost(uiState = uiState, callbacks = callbacks)
}

@Composable
private fun ManageDialogHost(
    uiState: ExtracurricularManageUiState,
    callbacks: ManageCallbacks,
) {
    when (val dialog = uiState.dialog) {
        null -> Unit

        is ManageDialog.Reject -> RejectMemberSheet(
            dialog = dialog,
            isSubmitting = uiState.isDialogSubmitting,
            onNoteChange = callbacks.onRejectNoteChange,
            onConfirm = callbacks.onConfirmReject,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.RemoveMember -> RemoveMemberDialog(
            dialog = dialog,
            isSubmitting = uiState.isDialogSubmitting,
            onConfirm = callbacks.onConfirmRemoveMember,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.EditRole -> MemberFormSheet(
            title = "Ubah Peran",
            subtitle = dialog.member.name,
            confirmText = "Simpan",
            draft = dialog.draft,
            isSubmitting = uiState.isDialogSubmitting,
            isNameEditable = false,
            onDraftChange = callbacks.onMemberDraftChange,
            onConfirm = callbacks.onConfirmMemberDraft,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.AddMember -> MemberFormSheet(
            title = "Tambah Anggota",
            subtitle = "Untuk orang yang tidak punya akun di aplikasi, misalnya pelatih. " +
                "Siswa bergabung lewat pengajuan mereka sendiri.",
            confirmText = "Tambahkan",
            draft = dialog.draft,
            isSubmitting = uiState.isDialogSubmitting,
            isNameEditable = true,
            onDraftChange = callbacks.onMemberDraftChange,
            onConfirm = callbacks.onConfirmMemberDraft,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.EditSchedule -> ScheduleFormSheet(
            dialog = dialog,
            onDraftChange = callbacks.onScheduleDraftChange,
            onConfirm = callbacks.onConfirmScheduleDraft,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.EditProgram -> ProgramFormSheet(
            dialog = dialog,
            isUploading = uiState.uploading == ImageTarget.PROGRAM,
            onDraftChange = callbacks.onProgramDraftChange,
            onPickImage = { callbacks.onPickImage(ImageTarget.PROGRAM) },
            onRemoveImage = callbacks.onProgramImageRemoved,
            onConfirm = callbacks.onConfirmProgramDraft,
            onDismiss = callbacks.onDismissDialog,
        )

        is ManageDialog.EditFaq -> FaqFormSheet(
            dialog = dialog,
            onDraftChange = callbacks.onFaqDraftChange,
            onConfirm = callbacks.onConfirmFaqDraft,
            onDismiss = callbacks.onDismissDialog,
        )
    }
}

// ---------- Anggota ----------

@Composable
private fun MembersTab(
    uiState: ExtracurricularManageUiState,
    callbacks: ManageCallbacks,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (uiState.pendingMembers.isNotEmpty()) {
            item {
                ManageSectionHeader(
                    title = "Pengajuan",
                    count = uiState.pendingMembers.size,
                    accent = Warning,
                )
            }
            // Keyed by the row id, falling back to the position: two external members can share a
            // name, and a duplicate key is a crash rather than a cosmetic problem.
            itemsIndexed(uiState.pendingMembers, key = { index, it -> it.id ?: "pending-$index" }) { _, member ->
                PendingMemberRow(
                    member = member,
                    isBusy = uiState.busyMemberId == member.id,
                    isAnyBusy = uiState.busyMemberId != null,
                    onApprove = { callbacks.onApprove(member) },
                    onReject = { callbacks.onRejectClick(member) },
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)
                    .contentWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle(text = "Anggota (${uiState.approvedMembers.size})", modifier = Modifier.weight(1f))
                TextButton(onClick = callbacks.onAddMemberClick) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Tambah",
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary,
                    )
                }
            }
        }

        if (uiState.approvedMembers.isEmpty()) {
            item { EmptyRow(text = "Belum ada anggota.") }
        } else {
            itemsIndexed(uiState.approvedMembers, key = { index, it -> it.id ?: "member-$index" }) { _, member ->
                ApprovedMemberRow(
                    member = member,
                    onEditRole = { callbacks.onEditRoleClick(member) },
                    onRemove = { callbacks.onRemoveMemberClick(member) },
                )
            }
        }

        if (uiState.rejectedMembers.isNotEmpty()) {
            item {
                ManageSectionHeader(
                    title = "Pengajuan Ditolak",
                    count = uiState.rejectedMembers.size,
                    accent = Error,
                )
            }
            item {
                Text(
                    text = "Mereka tetap bisa mengajukan diri lagi kapan saja — pengajuan barunya " +
                        "akan muncul kembali di atas. Hapus hanya kalau catatannya tidak perlu disimpan.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .contentWidth(),
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = TextSecondaryLight,
                )
            }
            itemsIndexed(uiState.rejectedMembers, key = { index, it -> it.id ?: "rejected-$index" }) { _, member ->
                RejectedMemberRow(
                    member = member,
                    onRemove = { callbacks.onRemoveMemberClick(member) },
                )
            }
        }
    }
}

@Composable
private fun ManageSectionHeader(
    title: String,
    count: Int,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(text = title)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = count.toString(),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(accent.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            fontFamily = CustomFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}

@Composable
private fun MemberRowFrame(
    member: ExtracurricularMember,
    supportingText: String?,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(
            name = member.name,
            photoUrl = member.photoUrl,
            modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.name,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = TextSecondaryLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun PendingMemberRow(
    member: ExtracurricularMember,
    isBusy: Boolean,
    isAnyBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    MemberRowFrame(member = member, supportingText = "Menunggu persetujuan") {
        if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            // Without a row id there is nothing to address a review to, and the buttons would do
            // nothing at all when tapped. Better to show them as unavailable than as broken.
            val canAct = !isAnyBusy && member.id != null
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction(text = "Tolak", color = Error, enabled = canAct, onClick = onReject)
                SmallAction(text = "Setujui", color = Success, enabled = canAct, onClick = onApprove)
            }
        }
    }
}

@Composable
private fun SmallAction(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) color else color.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun ApprovedMemberRow(
    member: ExtracurricularMember,
    onEditRole: () -> Unit,
    onRemove: () -> Unit,
) {
    MemberRowFrame(member = member, supportingText = member.displayRole) {
        var expanded by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { expanded = true }, enabled = member.id != null) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Aksi untuk ${member.name}",
                    tint = TextSecondaryLight,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(text = "Ubah peran", fontFamily = CustomFontFamily, fontSize = 14.sp) },
                    onClick = {
                        expanded = false
                        onEditRole()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Keluarkan",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            color = Error,
                        )
                    },
                    onClick = {
                        expanded = false
                        onRemove()
                    },
                )
            }
        }
    }
}

@Composable
private fun RejectedMemberRow(
    member: ExtracurricularMember,
    onRemove: () -> Unit,
) {
    MemberRowFrame(
        member = member,
        supportingText = member.rejectionNote?.let { "Alasan: $it" } ?: "Ditolak",
    ) {
        SmallAction(text = "Hapus", color = Error, enabled = member.id != null, onClick = onRemove)
    }
}

// ---------- Kegiatan ----------

@Composable
private fun ActivitiesTab(
    uiState: ExtracurricularManageUiState,
    callbacks: ManageCallbacks,
) {
    // Frozen while the save is in flight: the request carried a snapshot of these lists, and the
    // reload that follows adopts the server's answer — so anything typed in between would vanish
    // moments later under a toast that said it had been saved.
    val enabled = uiState.isEditable

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            ActivitySectionHeader(
                title = "Jadwal Kegiatan",
                enabled = enabled,
                onAdd = callbacks.onAddScheduleClick,
            )
        }
        if (uiState.schedules.isEmpty()) {
            item { EmptyRow(text = "Belum ada jadwal.") }
        } else {
            itemsIndexed(uiState.schedules) { index, schedule ->
                ScheduleEditRow(
                    schedule = schedule,
                    enabled = enabled,
                    onEdit = { callbacks.onEditScheduleClick(index) },
                    onDelete = { callbacks.onDeleteSchedule(index) },
                )
            }
        }

        item {
            ActivitySectionHeader(
                title = "Program Kegiatan",
                enabled = enabled,
                onAdd = callbacks.onAddProgramClick,
            )
        }
        if (uiState.programs.isEmpty()) {
            item { EmptyRow(text = "Belum ada program.") }
        } else {
            itemsIndexed(uiState.programs) { index, program ->
                ProgramEditRow(
                    program = program,
                    enabled = enabled,
                    onEdit = { callbacks.onEditProgramClick(index) },
                    onDelete = { callbacks.onDeleteProgram(index) },
                )
            }
        }
    }
}

@Composable
private fun ActivitySectionHeader(
    title: String,
    enabled: Boolean,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(text = title, modifier = Modifier.weight(1f))
        TextButton(onClick = onAdd, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Tambah",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
            )
        }
    }
}

@Composable
private fun ActivityEditRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = TextSecondaryLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onEdit, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Ubah $title",
                tint = TextSecondaryLight,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Hapus $title",
                tint = Error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ScheduleEditRow(
    schedule: ExtracurricularSchedule,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val subtitle = buildList {
        add("${schedule.startTime} - ${schedule.endTime}")
        schedule.location?.let { add(it) }
    }.joinToString(" • ")

    ActivityEditRow(
        icon = Icons.Filled.CalendarMonth,
        title = schedule.dayLabel,
        subtitle = subtitle,
        enabled = enabled,
        onEdit = onEdit,
        onDelete = onDelete,
    )
}

@Composable
private fun ProgramEditRow(
    program: ExtracurricularProgram,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    ActivityEditRow(
        icon = Icons.Outlined.Groups,
        title = program.title,
        subtitle = program.description,
        enabled = enabled,
        onEdit = onEdit,
        onDelete = onDelete,
    )
}

@Composable
private fun ActivitySaveBar(
    isSaving: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
) {
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                // The bar keeps its full-bleed surface; only the controls on it are bounded.
                .contentWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDiscard, enabled = !isSaving) {
                Text(
                    text = "Batalkan",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextSecondaryLight,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            ButtonCustom(
                text = if (isSaving) "Menyimpan..." else "Simpan Perubahan",
                onClick = onSave,
                enabled = !isSaving,
                animatedText = true,
            )
        }
    }
}

@Composable
private fun EmptyRow(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .contentWidth(),
        fontFamily = CustomFontFamily,
        fontSize = 13.sp,
        color = TextSecondaryLight,
    )
}

@Composable
private fun ManageError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .contentWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(text = "Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * The screen's whole surface in one object. Passed as a bundle rather than twenty parameters
 * because every one of them is a plain delegation to the view model.
 */
data class ManageCallbacks(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onTabChange: (ManageTab) -> Unit,
    val onDismissDialog: () -> Unit,

    val onApprove: (ExtracurricularMember) -> Unit,
    val onRejectClick: (ExtracurricularMember) -> Unit,
    val onRejectNoteChange: (String) -> Unit,
    val onConfirmReject: () -> Unit,
    val onEditRoleClick: (ExtracurricularMember) -> Unit,
    val onAddMemberClick: () -> Unit,
    val onMemberDraftChange: (MemberDraft) -> Unit,
    val onConfirmMemberDraft: () -> Unit,
    val onRemoveMemberClick: (ExtracurricularMember) -> Unit,
    val onConfirmRemoveMember: () -> Unit,

    val onAddScheduleClick: () -> Unit,
    val onEditScheduleClick: (Int) -> Unit,
    val onScheduleDraftChange: (ScheduleDraft) -> Unit,
    val onConfirmScheduleDraft: () -> Unit,
    val onDeleteSchedule: (Int) -> Unit,
    val onAddProgramClick: () -> Unit,
    val onEditProgramClick: (Int) -> Unit,
    val onProgramDraftChange: (ProgramDraft) -> Unit,
    val onConfirmProgramDraft: () -> Unit,
    val onDeleteProgram: (Int) -> Unit,

    val onDraftChange: (ExtracurricularDraft) -> Unit,
    val onAddFaqClick: () -> Unit,
    val onEditFaqClick: (Int) -> Unit,
    val onFaqDraftChange: (FaqDraft) -> Unit,
    val onConfirmFaqDraft: () -> Unit,
    val onDeleteFaq: (Int) -> Unit,
    val onPickImage: (ImageTarget) -> Unit,
    val onBannerRemoved: () -> Unit,
    val onProgramImageRemoved: () -> Unit,

    val onSave: () -> Unit,
    val onDiscard: () -> Unit,
)
