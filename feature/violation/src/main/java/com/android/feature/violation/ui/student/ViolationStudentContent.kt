package com.android.feature.violation.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExposedDropdownMenuAnchorType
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.SuccessText
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.violation.R
import com.android.feature.violation.domain.model.StudentHistoryEntry
import com.android.feature.violation.domain.model.StudentPointsDetail
import com.android.feature.violation.ui.components.PointBandChip
import com.android.feature.violation.ui.components.PointTotalChip
import com.android.feature.violation.ui.components.ReductionChip
import com.android.feature.violation.ui.components.ViolationFormat
import com.android.feature.violation.ui.components.ViolationStatusChip

class ViolationStudentActions(
    val onNavigateBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenReport: (String) -> Unit = {},
    val onOpenReduction: () -> Unit = {},
    val onPointsChange: (String) -> Unit = {},
    val onReasonChange: (String) -> Unit = {},
    val onAchievementSelected: (String?) -> Unit = {},
    val onRetryAchievements: () -> Unit = {},
    val onDismissReduction: () -> Unit = {},
    val onSubmitReduction: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationStudentContent(
    uiState: ViolationStudentUiState,
    actions: ViolationStudentActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Riwayat Pelanggaran",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onNavigateBack) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_violation_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        val detail = uiState.detail
        val bodyModifier = Modifier.padding(innerPadding)
        when {
            uiState.isLoading -> Box(bodyModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            uiState.unavailableMessage != null -> MessageWithAction(
                message = uiState.unavailableMessage,
                actionLabel = "Kembali",
                onAction = actions.onNavigateBack,
                modifier = bodyModifier
            )
            detail == null -> MessageWithAction(
                message = uiState.error ?: "Gagal mengambil riwayat pelanggaran",
                actionLabel = "Coba lagi",
                onAction = actions.onRetry,
                modifier = bodyModifier
            )
            else -> PullToRefreshBox(
                isRefreshing = false,
                onRefresh = actions.onRefresh,
                modifier = bodyModifier.fillMaxSize()
            ) {
                HistoryList(uiState = uiState, detail = detail, actions = actions)
            }
        }
    }

    val total = uiState.detail?.student?.points
    if (uiState.reduction.isVisible && total != null) {
        ReductionDialog(
            state = uiState.reduction,
            currentTotal = total,
            actions = actions
        )
    }
}

@Composable
private fun HistoryList(uiState: ViolationStudentUiState, detail: StudentPointsDetail, actions: ViolationStudentActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") { StudentHeader(uiState = uiState, detail = detail, actions = actions) }
        if (uiState.timeline.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "Belum ada riwayat pelanggaran",
                    fontSize = 14.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                )
            }
        }
        items(uiState.timeline, key = { it.key }) { entry ->
            when (entry) {
                is StudentHistoryEntry.Report -> ReportRow(entry = entry, onClick = { actions.onOpenReport(entry.report.id) })
                is StudentHistoryEntry.Reduction -> ReductionRow(entry = entry)
            }
        }
    }
}

@Composable
private fun StudentHeader(uiState: ViolationStudentUiState, detail: StudentPointsDetail, actions: ViolationStudentActions) {
    val student = detail.student
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryLight,
                        fontFamily = CustomFontFamily
                    )
                    Text(
                        text = "${student.nisn.ifBlank { "-" }} · ${student.className ?: "Tidak diketahui"}",
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily
                    )
                }
                Spacer(Modifier.width(12.dp))
                PointTotalChip(points = student.points, limit = student.limit)
            }
            PointBandChip(band = student.band)
            Text(
                text = "Hanya laporan berstatus Disetujui yang menambah total poin siswa. " +
                    "Pengurangan poin mengurangi total dan tidak dapat diubah atau dihapus.",
                fontSize = 12.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily,
                lineHeight = 18.sp
            )
            val enabled = uiState.canReduce
            OutlinedButton(
                onClick = actions.onOpenReduction,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Primary.copy(alpha = if (enabled) 1f else 0.3f))
            ) {
                Text(
                    text = "Kurangi Poin",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) Primary else TextSecondaryLight
                )
            }
        }
    }
}

@Composable
private fun ReportRow(entry: StudentHistoryEntry.Report, onClick: () -> Unit) {
    val report = entry.report
    HistoryCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ViolationStatusChip(status = report.status)
            Text(
                text = ViolationFormat.date(entry.day),
                fontSize = 12.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = report.type.name.ifBlank { "-" },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.contribution?.let(ViolationFormat::points) ?: "-",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily
            )
        }
        Spacer(Modifier.height(4.dp))
        Caption("Ditinjau oleh: ${report.reviewerName ?: "-"}")
    }
}

@Composable
private fun ReductionRow(entry: StudentHistoryEntry.Reduction) {
    val reduction = entry.reduction
    HistoryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReductionChip()
            Text(
                text = ViolationFormat.date(entry.day),
                fontSize = 12.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Pengurangan Poin",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "-${ViolationFormat.points(reduction.points)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = SuccessText,
                fontFamily = CustomFontFamily
            )
        }
        if (reduction.reason.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = reduction.reason,
                fontSize = 13.sp,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                lineHeight = 19.sp
            )
        }
        reduction.achievementName?.let { name ->
            Spacer(Modifier.height(4.dp))
            Caption("Prestasi: $name")
        }
        Spacer(Modifier.height(4.dp))
        Caption("Pencatat: ${reduction.recorderName ?: "-"}")
    }
}

@Composable
private fun HistoryCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = BackgroundPaperLight,
        shadowElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = TextSecondaryLight,
        fontFamily = CustomFontFamily,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MessageWithAction(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onAction) {
            Text(text = actionLabel, fontFamily = CustomFontFamily, color = Primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReductionDialog(
    state: ReductionDialogState,
    currentTotal: Int,
    actions: ViolationStudentActions
) {
    val saving = state.isSaving
    val editable = state.canEdit
    AlertDialog(
        onDismissRequest = actions.onDismissReduction,
        title = {
            Text(text = "Kurangi Poin Pelanggaran", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Total poin saat ini $currentTotal. Pengurangan tidak boleh melebihi total ini dan " +
                        "tidak dapat diubah atau dihapus setelah disimpan.",
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
                if (state.isLocked) {
                    Text(
                        text = "Belum ada jawaban dari server, jadi pengurangan ini mungkin sudah tercatat. " +
                            "Tekan Kirim ulang untuk memastikan; poin tidak akan dikurangi dua kali.",
                        fontSize = 13.sp,
                        color = Error,
                        fontFamily = CustomFontFamily
                    )
                }
                OutlinedTextField(
                    value = state.form.pointsText,
                    onValueChange = actions.onPointsChange,
                    label = { Text("Poin Pengurangan", fontFamily = CustomFontFamily) },
                    isError = state.pointsError != null,
                    supportingText = state.pointsError?.let { { FieldError(it) } },
                    enabled = editable,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.form.reason,
                    onValueChange = actions.onReasonChange,
                    label = { Text("Alasan", fontFamily = CustomFontFamily) },
                    placeholder = { Text("Alasan pengurangan poin", fontFamily = CustomFontFamily) },
                    isError = state.reasonError != null,
                    supportingText = state.reasonError?.let { { FieldError(it) } },
                    enabled = editable,
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                val loadError = state.achievementsLoadError
                if (loadError != null) {
                    Text(text = loadError, fontSize = 12.sp, color = Error, fontFamily = CustomFontFamily)
                    TextButton(onClick = actions.onRetryAchievements, enabled = editable) {
                        Text(text = "Muat ulang daftar prestasi", fontFamily = CustomFontFamily)
                    }
                }
                if (state.showsAchievementPicker) {
                    AchievementPicker(state = state, enabled = editable, onSelected = actions.onAchievementSelected)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onSubmitReduction, enabled = !saving) {
                Text(
                    text = when {
                        saving -> "Menyimpan..."
                        state.isLocked -> "Kirim ulang"
                        else -> "Simpan"
                    },
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (saving) TextSecondaryLight else Primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissReduction, enabled = !saving) {
                Text(text = "Batal", fontFamily = CustomFontFamily)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AchievementPicker(state: ReductionDialogState, enabled: Boolean, onSelected: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val usable = enabled && !state.achievementsLoading
    ExposedDropdownMenuBox(expanded = expanded && usable, onExpandedChange = { if (usable) expanded = it }) {
        OutlinedTextField(
            value = state.selectedAchievementName ?: "Tidak ada",
            onValueChange = {},
            readOnly = true,
            enabled = usable,
            label = { Text("Prestasi Terkait (opsional)", fontFamily = CustomFontFamily) },
            isError = state.achievementError != null,
            supportingText = {
                val error = state.achievementError
                if (error != null) {
                    FieldError(error)
                } else {
                    Text(
                        text = if (state.achievementsLoading) "Memuat daftar prestasi..." else "Hanya prestasi siswa ini yang sudah disetujui",
                        fontFamily = CustomFontFamily
                    )
                }
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && usable) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, usable)
        )
        ExposedDropdownMenu(expanded = expanded && usable, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Tidak ada", fontFamily = CustomFontFamily) },
                onClick = {
                    expanded = false
                    onSelected(null)
                }
            )
            state.achievements.forEach { option ->
                DropdownMenuItem(
                    text = {
                        val day = option.date?.let { " (${ViolationFormat.date(it)})" }.orEmpty()
                        Text("${option.name}$day", fontFamily = CustomFontFamily)
                    },
                    onClick = {
                        expanded = false
                        onSelected(option.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun FieldError(message: String) {
    Text(text = message, fontFamily = CustomFontFamily)
}
